package com.zhixing.app.lock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.zhixing.app.R
import com.zhixing.app.core.common.PrivacyPrefs
import com.zhixing.app.data.repository.ZhiXingRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 睡眠锁前台服务：持续保持锁屏界面在最上层。
 *
 * 说明：非 Device Owner 应用无法改写系统锁屏，这里采用「前台服务 + 全屏 Activity +
 * 屏幕点亮/返回 HOME 看门狗」实现应用级锁屏。来电时暂停拦截，挂断后自动恢复。
 */
@AndroidEntryPoint
class SleepLockService : Service() {

    @Inject lateinit var repository: ZhiXingRepository

    companion object {
        const val CHANNEL_ID = "zhixing_sleep_lock"
        const val ACTION_START = "com.zhixing.app.lock.START"
        const val ACTION_STOP = "com.zhixing.app.lock.STOP"
        private const val TICK_MS = 2000L
        private const val NOTIFICATION_ID = 9301

        fun start(context: Context) {
            val intent = Intent(context, SleepLockService::class.java).apply { action = ACTION_START }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, SleepLockService::class.java).apply { action = ACTION_STOP })
            }
        }

        /** 来电结束后由 Receiver 调用，立即尝试恢复锁定界面。 */
        fun poke(context: Context) {
            start(context)
        }

        @JvmStatic
        fun isRunning(context: Context): Boolean {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            return am.getRunningServices(Int.MAX_VALUE)
                .any { it.service.className == SleepLockService::class.java.name }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var screenReceiver: BroadcastReceiver? = null
    private var running = false

    private val watchdog = object : Runnable {
        override fun run() {
            if (!running) return
            checkLock()
            handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        registerScreenReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!PrivacyPrefs.isAgreed(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!running) {
            running = true
            showForeground()
            handler.post(watchdog)
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(watchdog)
        screenReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenReceiver = null
        scope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "睡眠锁定", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "就寝期间保持手机锁定，仅允许来电" }
        )
    }

    private fun buildNotification(): Notification {
        val pi = PendingIntent.getActivity(
            this, 9401, Intent(this, SleepLockActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("睡眠模式 · 手机已锁定")
            .setContentText("来电可正常接听，起床时间到达后可解锁")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .build()
    }

    private fun showForeground() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
        } catch (e: Exception) {
            runCatching { startForeground(NOTIFICATION_ID, buildNotification()) }
        }
    }

    private fun registerScreenReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_SCREEN_ON) checkLock()
            }
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
        runCatching {
            ContextCompat.registerReceiver(
                this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenReceiver = receiver
        }
    }

    /**
     * 是否正在来电响铃/通话：读取系统音频模式即可判断，无需 READ_PHONE_STATE 权限。
     * 响铃（MODE_RINGTONE）与通话中（MODE_IN_CALL / MODE_IN_COMMUNICATION）都让出锁定界面。
     */
    private fun isCallActive(): Boolean {
        val mode = runCatching {
            (getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager).mode
        }.getOrDefault(android.media.AudioManager.MODE_NORMAL)
        return mode == android.media.AudioManager.MODE_RINGTONE ||
            mode == android.media.AudioManager.MODE_IN_CALL ||
            mode == android.media.AudioManager.MODE_IN_COMMUNICATION
    }

    private fun checkLock() {
        scope.launch {
            val config = runCatching { repository.ensureSleepConfig() }.getOrNull() ?: return@launch
            if (!config.locked) {
                SleepLockActivity.callInProgress = false
                handler.post { stopSelf() }
                return@launch
            }
            // 来电/通话期间让出屏幕给系统通话界面；音频模式恢复后（挂断）看门狗会自动拉回锁定界面
            if (isCallActive()) {
                if (!SleepLockActivity.callInProgress) handler.post { SleepLockActivity.hideForCall() }
                return@launch
            }
            SleepLockActivity.callInProgress = false
            val interactive = (getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
            if (!interactive) return@launch
            if (SleepLockActivity.lockUiVisible) return@launch
            handler.post { SleepLockActivity.bringToFront(this@SleepLockService) }
        }
    }
}
