package com.zhixing.app.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.zhixing.app.alarm.AlarmScheduler
import com.zhixing.app.core.common.PrivacyPrefs
import com.zhixing.app.di.SleepEntryPoint
import com.zhixing.app.lock.SleepLockService
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 开机后恢复监控、作息闹钟与睡眠锁。国产 ROM 通常还需用户手动允许「自启动」。 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val receivedAction = intent.action ?: return
        if (receivedAction != Intent.ACTION_BOOT_COMPLETED && receivedAction != "android.intent.action.QUICKBOOT_POWERON") return
        // 未同意隐私政策时不恢复任何服务与闹钟
        if (!PrivacyPrefs.isAgreed(context)) return
        val appContext = context.applicationContext

        // 闹钟与睡眠锁不依赖 usage 权限，独立恢复
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = EntryPointAccessors.fromApplication(
                    appContext, SleepEntryPoint::class.java
                ).repository()
                val config = repository.ensureSleepConfig()
                AlarmScheduler.scheduleAll(appContext, config)
                if (config.locked) SleepLockService.start(appContext)
            } catch (t: Throwable) {
                // 不影响后续监控恢复
            } finally {
                pending.finish()
            }
        }

        if (!UsageProbe.hasUsagePermission(context)) return

        val start = Intent(context, MonitorService::class.java).apply { action = MonitorService.ACTION_START }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(start)
            } else {
                context.startService(start)
            }
        } catch (e: Exception) {
            // Android 12+ 后台启动前台服务有限制；BOOT_COMPLETED 属豁免场景，部分 ROM 仍可能失败
        }
    }
}
