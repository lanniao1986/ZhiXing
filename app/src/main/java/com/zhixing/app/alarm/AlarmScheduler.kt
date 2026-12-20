package com.zhixing.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.zhixing.app.MainActivity
import com.zhixing.app.core.model.SleepAlarmConfig

/**
 * 精确闹钟调度。使用 setAlarmClock：Doze/待机下仍准时，且不受 Android 12+
 * SCHEDULE_EXACT_ALARM 特殊权限限制（系统会在状态栏显示闹钟图标，符合产品语义）。
 */
object AlarmScheduler {

    const val TYPE_WAKE = "WAKE"
    const val TYPE_SLEEP = "SLEEP"
    const val ACTION_RING = "com.zhixing.app.alarm.RING"
    const val EXTRA_TYPE = "alarm_type"

    private const val REQ_WAKE = 9101
    private const val REQ_SLEEP = 9102
    private const val REQ_SHOW = 9100

    fun schedule(context: Context, type: String, atMillis: Long) {
        if (atMillis <= System.currentTimeMillis()) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val showIntent = PendingIntent.getActivity(
            context, REQ_SHOW, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pi = pendingIntent(context, type)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, showIntent), pi)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, atMillis, pi)
            }
        } catch (e: Exception) {
            // 部分国产 ROM 对 setAlarmClock 校验严格，逐级降级并写诊断文件
            log(context, "setAlarmClock failed: ${e.javaClass.simpleName}: ${e.message}")
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            } catch (e2: Exception) {
                log(context, "setExactAndAllowWhileIdle failed: ${e2.javaClass.simpleName}: ${e2.message}")
                runCatching { am.set(AlarmManager.RTC_WAKEUP, atMillis, pi) }
            }
        }
        log(context, "schedule $type at=$atMillis")
    }

    fun cancel(context: Context, type: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(context, type))
    }

    /** 按当前配置重新排程两个闹钟；关闭开关时撤销。 */
    fun scheduleAll(context: Context, config: SleepAlarmConfig) {
        if (!config.alarmsEnabled) {
            cancel(context, TYPE_WAKE)
            cancel(context, TYPE_SLEEP)
            return
        }
        schedule(context, TYPE_WAKE, config.effectiveWakeAt)
        schedule(context, TYPE_SLEEP, config.effectiveSleepAt)
    }

    fun cancelAll(context: Context) {
        cancel(context, TYPE_WAKE)
        cancel(context, TYPE_SLEEP)
    }

    /** vivo 等 ROM 会过滤 logcat，写文件便于真机排查排程失败原因。 */
    fun log(context: Context, line: String) {
        runCatching {
            java.io.File(context.applicationContext.filesDir, "alarm_diag.txt")
                .appendText("${System.currentTimeMillis()} $line\n")
        }
    }

    private fun pendingIntent(context: Context, type: String): PendingIntent {
        val requestCode = if (type == TYPE_WAKE) REQ_WAKE else REQ_SLEEP
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_RING
            putExtra(EXTRA_TYPE, type)
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
