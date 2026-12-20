package com.zhixing.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.zhixing.app.R
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.common.PrivacyPrefs
import com.zhixing.app.data.repository.ZhiXingRepository
import com.zhixing.app.di.SleepEntryPoint
import com.zhixing.app.ui.alarm.AlarmRingActivity
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 闹钟到点：用全屏意图通知拉起响铃页（后台启动 Activity 的稳定方式）。 */
class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "zhixing_alarm"
        private const val NOTIFY_WAKE = 9201
        private const val NOTIFY_SLEEP = 9202

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID, "知行作息闹钟", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "起床与睡觉闹钟，全屏提醒"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 300, 400)
                runCatching {
                    setSound(Settings.System.DEFAULT_ALARM_ALERT_URI, Notification.AUDIO_ATTRIBUTES_DEFAULT)
                }
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_RING) return
        // 撤回/未同意隐私政策后，遗留闹钟不再响铃
        if (!PrivacyPrefs.isAgreed(context)) return
        val type = intent.getStringExtra(AlarmScheduler.EXTRA_TYPE) ?: return
        val appContext = context.applicationContext
        AlarmScheduler.log(appContext, "receiver fired: $type")
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = EntryPointAccessors.fromApplication(
                    appContext, SleepEntryPoint::class.java
                ).repository()
                val config = repository.ensureSleepConfig()
                AlarmScheduler.log(appContext, "receiver config expected=${if (type == AlarmScheduler.TYPE_WAKE) config.effectiveWakeAt else config.effectiveSleepAt} enabled=${config.alarmsEnabled}")
                if (!config.alarmsEnabled) return@launch
                // 延后/改时后旧闹钟可能仍在队列里，过较早的触发直接忽略
                val expected = if (type == AlarmScheduler.TYPE_WAKE) config.effectiveWakeAt else config.effectiveSleepAt
                val now = System.currentTimeMillis()
                if (expected <= 0L || now < expected - 120_000L) {
                    AlarmScheduler.log(appContext, "receiver skipped stale alarm: now=$now expected=$expected")
                    return@launch
                }

                AlarmScheduler.log(appContext, "receiver showing alarm: $type")
                createChannel(appContext)
                showAlarm(appContext, type, expected)
            } catch (t: Throwable) {
                // 闹钟不能因为通知失败而静默：尽力直接拉起响铃页
                runCatching { launchDirectly(appContext, type) }
            } finally {
                pending.finish()
            }
        }
    }

    private fun showAlarm(context: Context, type: String, atMillis: Long) {
        val requestCode = if (type == AlarmScheduler.TYPE_WAKE) 9311 else 9312
        val ringIntent = Intent(context, AlarmRingActivity::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_TYPE, type)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context, requestCode, ringIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (type == AlarmScheduler.TYPE_WAKE) "起床时间到了" else "该睡觉了"
        val text = "闹钟设定 ${DateUtils.timeOf(atMillis)} · 点击处理"
        val notification: Notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 400, 300, 400))
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java).notify(
            if (type == AlarmScheduler.TYPE_WAKE) NOTIFY_WAKE else NOTIFY_SLEEP, notification
        ) }
        // 前台或 ROM 允许时直接拉起，响应更快
        runCatching { launchDirectly(context, type) }
    }

    private fun launchDirectly(context: Context, type: String) {
        val intent = Intent(context, AlarmRingActivity::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_TYPE, type)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.startActivity(intent)
    }
}
