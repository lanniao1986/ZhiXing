package com.zhixing.app.monitor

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
import android.util.Log
import com.zhixing.app.MainActivity
import com.zhixing.app.R
import com.zhixing.app.core.common.PrivacyPrefs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 正式版后台监控服务。
 * 会话识别策略沿用真机验证通过的 PoC：UsageEvents 为主 + 2 秒补偿 + 屏幕校正 + 挂起超时。
 * 与 PoC 的区别：会话结束写入 Room（app_usage_session），供首页/统计与干预规则使用。
 */
@AndroidEntryPoint
class MonitorService : Service() {

    @Inject lateinit var repository: com.zhixing.app.data.repository.ZhiXingRepository
    @Inject lateinit var intervention: InterventionEngine

    companion object {
        const val CHANNEL_ID = "zhixing_monitor"
        const val ACTION_START = "com.zhixing.app.monitor.START"
        const val ACTION_STOP = "com.zhixing.app.monitor.STOP"
        const val ACTION_TICK = "com.zhixing.app.monitor.TICK"
        const val POLL_INTERVAL_MS = 2000L
        private const val MAX_CATCHUP_MS = 24L * 60 * 60 * 1000
        private const val PAUSE_TIMEOUT_MS = 10_000L
        private const val TAG = "ZhiXingMonitor"

        /** 供 UI 查询服务是否运行 */
        @JvmStatic
        fun isRunning(context: Context): Boolean {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            return am.getRunningServices(Int.MAX_VALUE)
                .any { it.service.className == MonitorService::class.java.name }
        }
    }

    private lateinit var probe: UsageProbe
    private lateinit var store: SessionStore
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val seenKeys = LinkedHashSet<String>()
    private var running = false
    private var pollJob: Job? = null
    private var screenReceiver: BroadcastReceiver? = null

    // 应用被 PAUSED 后先挂起，10 秒内若无同应用 RESUME 才真正结束会话
    private var pausedPackage: String? = null
    private var pausedAtMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        probe = UsageProbe(this)
        store = SessionStore(this)
        createChannel()
        registerScreenReceiver()
        serviceScope.launch { runCatching { repository.seedMotivationsIfNeeded() } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        // 未同意《隐私政策》前不启动守护（开机恢复、外部拉起均拦截）
        if (!PrivacyPrefs.isAgreed(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!running) {
            running = true
            updateNotification("监控已启动")
            startPolling()
        }
        return START_STICKY
    }

    /**
     * 轮询放到 IO 线程：包含 UsageStats 查询与 SharedPreferences 落盘，
     * 既避免占用主线程，也避免主线程任何卡顿导致监控停摆。
     */
    private fun startPolling() {
        pollJob?.cancel()
        pollJob = serviceScope.launch {
            while (isActive) {
                runCatching { pollOnce() }.onFailure { Log.w(TAG, "pollOnce failed", it) }
                delay(POLL_INTERVAL_MS)
            }
        }
        Log.i(TAG, "monitor polling started")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        pollJob?.cancel()
        pollJob = null
        if (::intervention.isInitialized) runCatching { intervention.onSessionEnded() }
        screenReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenReceiver = null
        serviceScope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "知行行为监控", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "显示当前识别到的前台应用" }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("知行 · 正在守护你的专注")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(1, buildNotification(text), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(1, buildNotification(text))
            }
        } catch (e: Exception) {
            // 部分 ROM 对 specialUse 类型校验严格，降级为普通前台服务
            runCatching { startForeground(1, buildNotification(text)) }
        }
    }

    private fun registerScreenReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        store.screenOn = false
                        closeSession("SCREEN_OFF")
                    }
                    Intent.ACTION_SCREEN_ON -> store.screenOn = true
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching {
            androidx.core.content.ContextCompat.registerReceiver(
                this, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenReceiver = receiver
        }
    }

    /** 结束当前会话并落库。endTime 传事件时间或当前时间。 */
    private fun closeSession(reason: String, endTime: Long = System.currentTimeMillis()) {
        pausedPackage = null
        val pkg = store.currentPackage ?: return
        val start = store.sessionStartMs
        if (start <= 0L) return
        val end = maxOf(start, endTime)
        val label = probe.appLabel(pkg)
        Log.i(TAG, "close session $pkg ($label) reason=$reason dur=${(end - start) / 1000}s")
        // 会话结束（切走/锁屏/停表）时收起尚未处理的悬浮提醒或通知
        intervention.onSessionEnded()
        serviceScope.launch {
            runCatching { repository.recordSession(pkg, label, start, end) }
        }
        store.currentPackage = null
        store.sessionStartMs = 0L
    }

    private fun pollOnce() {
        val now = System.currentTimeMillis()
        val storedPoll = store.lastPollMs
        val from = maxOf(if (storedPoll <= 0L) now - 60_000L else storedPoll, now - MAX_CATCHUP_MS)
        val to = now + 250L

        // 屏幕状态：广播为主，POLL 补偿广播丢失
        val interactive = (getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        if (!interactive && store.screenOn) {
            store.screenOn = false
            closeSession("POLL_SCREEN_OFF", now)
        } else if (interactive && !store.screenOn) {
            store.screenOn = true
        }

        // 挂起超时
        if (pausedPackage != null && now - pausedAtMs > PAUSE_TIMEOUT_MS) {
            closeSession("PAUSE_TIMEOUT", pausedAtMs)
        }

        // 事件去重 + 会话识别
        val batch = probe.readSwitches(from, to).filter { it.eventTime > store.lastEventTime }
        for (s in batch) {
            val key = "${s.packageName}|${s.eventTime}|${s.kind}"
            if (!seenKeys.add(key)) continue
            if (seenKeys.size > 800) seenKeys.iterator().remove()

            when (s.kind) {
                UsageProbe.Switch.Kind.FOREGROUND -> {
                    val current = store.currentPackage
                    if (current == s.packageName) {
                        pausedPackage = null   // 同应用内换页，不打断
                    } else {
                        pausedPackage = null
                        if (current != null) closeSession("SWITCH_TO_${s.packageName}", s.eventTime)
                        store.currentPackage = s.packageName
                        store.sessionStartMs = s.eventTime
                    }
                }
                UsageProbe.Switch.Kind.BACKGROUND -> {
                    if (store.currentPackage == s.packageName) {
                        pausedPackage = s.packageName
                        pausedAtMs = s.eventTime
                    }
                }
            }
        }
        if (batch.isNotEmpty()) store.lastEventTime = batch.maxOf { it.eventTime }
        store.lastPollMs = now

        val current = store.currentPackage
        val startMs = store.sessionStartMs
        if (current != null && startMs > 0L && store.screenOn) {
            // 主动干预：会话持续期间按规则判断是否提醒（引擎内部做阈值/幂等/延后判断）
            serviceScope.launch {
                runCatching { intervention.onSessionTick(current, probe.appLabel(current), startMs, System.currentTimeMillis()) }
            }
        }
        val elapsed = if (current != null && startMs > 0L) now - startMs else 0L
        updateNotification(current?.let { "${probe.appLabel(it)} · ${elapsed / 1000}s" } ?: "未检测到前台应用")
    }
}
