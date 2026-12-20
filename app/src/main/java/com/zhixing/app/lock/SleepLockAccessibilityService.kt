package com.zhixing.app.lock

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import com.zhixing.app.alarm.AlarmScheduler
import com.zhixing.app.data.repository.ZhiXingRepository
import com.zhixing.app.di.SleepEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

/**
 * 睡眠锁按键拦截：锁定期间消费 HOME / 最近任务 / 返回键，
 * 这是非 Device Owner 应用阻止逃逸到桌面的可靠方式。来电按键与电源键不拦截。
 */
class SleepLockAccessibilityService : AccessibilityService() {

    @Volatile
    private var locked = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var homeReceiver: BroadcastReceiver? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
        AlarmScheduler.log(this, "accessibility connected")
        val repository: ZhiXingRepository = EntryPointAccessors.fromApplication(
            applicationContext, SleepEntryPoint::class.java
        ).repository()
        scope.launch {
            runCatching { repository.observeSleepConfig().collect { locked = it?.locked == true } }
        }
        registerHomeReceiver()
    }

    /** 部分 ROM 不把 HOME 键分发给无障碍服务，改由系统广播捕获并重新锁屏。 */
    private fun registerHomeReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (!locked) return
                val reason = intent.getStringExtra("reason") ?: return
                if (!reason.contains("home", true) && !reason.contains("recent", true)) return
                AlarmScheduler.log(context, "home broadcast: $reason")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) }
                }
                SleepLockActivity.bringToFront(applicationContext)
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                this, receiver, IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            homeReceiver = receiver
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!locked) return super.onKeyEvent(event)
        val consumed = when (event.keyCode) {
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_APP_SWITCH,
            KeyEvent.KEYCODE_BACK -> true
            else -> false
        }
        if (consumed) AlarmScheduler.log(this, "key consumed: ${event.keyCode}")
        return consumed || super.onKeyEvent(event)
    }

    override fun onDestroy() {
        homeReceiver?.let { runCatching { unregisterReceiver(it) } }
        homeReceiver = null
        scope.cancel()
        super.onDestroy()
    }
}
