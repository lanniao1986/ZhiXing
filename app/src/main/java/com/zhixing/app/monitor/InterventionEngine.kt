package com.zhixing.app.monitor

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import com.zhixing.app.MainActivity
import com.zhixing.app.R
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.AppMonitorEvent
import com.zhixing.app.core.model.AppMonitorRule
import com.zhixing.app.data.repository.ZhiXingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 主动干预引擎：判断是否提醒、写事件流水、展示悬浮提醒（或降级为通知），并处理用户动作。
 * 幂等与延后状态落库/落盘，服务重启后不重复、不丢失。
 */
@Singleton
class InterventionEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ZhiXingRepository,
    private val guardPrefs: GuardPreferences
) {
    companion object {
        const val CHANNEL_ID = "zhixing_intervention"
        const val NOTIFICATION_ID = 1001

        const val ACTION_POSTPONE = "com.zhixing.app.intervention.POSTPONE"
        const val ACTION_SWITCH_LEARN = "com.zhixing.app.intervention.SWITCH_LEARN"
        const val ACTION_GIVE_UP = "com.zhixing.app.intervention.GIVE_UP"
        const val EXTRA_EVENT_ID = "event_id"
        const val EXTRA_PACKAGE = "pkg"

        private const val PREFS = "zhixing_intervention_prefs"
        private const val TAG = "ZhiXingGuard"
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init { createChannel() }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "行为干预提醒", NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "连续使用娱乐应用时的及时提醒" }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun canPostNotification(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post(block)
    }

    /** 该包当前是否处于延后静默期 */
    fun isPostponed(packageName: String): Boolean =
        System.currentTimeMillis() < (prefs.getLong("postpone_$packageName", 0L))

    /**
     * 会话进行中定时调用：满足阈值且未被延后时触发一次提醒。
     * 连续使用满「首次提醒分钟数」后，在应用上方弹出提醒；未授权悬浮窗时降级为高优先级通知。
     * 仅对「已加入提醒名单且有启用规则」的应用生效（用户可添加任意多个应用，不限分类）。
     */
    suspend fun onSessionTick(packageName: String, label: String, sessionStartMs: Long, now: Long) {
        val (app, rule) = repository.ensureAppAndRule(packageName, label)
        if (app.packageName == context.packageName) return
        if (!app.isMonitored || rule == null || !rule.isEnabled) return

        // 延后静默期内不打扰
        val postponeUntil = prefs.getLong("postpone_$packageName", 0L)
        if (now < postponeUntil) return

        val elapsedSec = (now - sessionStartMs) / 1000.0
        val thresholdSec = rule.firstReminderMinutes * 60.0
        if (elapsedSec < thresholdSec) return

        val reminded = repository.countReminders(sessionStartMs)
        if (maxOf(0, rule.maxReminders) > 0 && reminded >= rule.maxReminders) return

        // 用户点过「再刷 N 分钟」时，延后期满立即重新提醒；否则按「首次 + 重复间隔」计算下一次触发点
        val snoozeUntil = prefs.getLong("snooze_$packageName", 0L)
            .takeIf { it in (sessionStartMs + 1)..now } ?: 0L
        val regularDue = sessionStartMs +
            (rule.firstReminderMinutes + reminded * maxOf(1, rule.repeatIntervalMinutes)) * 60_000L
        val due = if (snoozeUntil > 0L) snoozeUntil else regularDue
        if (now < due) return

        val key = "remind_${packageName}_${sessionStartMs}_$reminded"
        val message = repository.randomMotivation(rule.reminderStyle)
        val event = AppMonitorEvent(
            appId = app.id,
            sessionId = sessionStartMs,
            eventType = "提醒",
            triggerTime = now,
            idempotencyKey = key
        )
        val eventId = repository.insertEventOnce(event) ?: return
        if (snoozeUntil > 0L) prefs.edit().remove("snooze_$packageName").apply()

        val elapsedMinutes = (elapsedSec / 60).toInt().coerceAtLeast(rule.firstReminderMinutes)
        val appLabel = label.ifBlank { app.appName }
        Log.i(TAG, "reminder #$reminded for $packageName after ${elapsedMinutes}m (event=$eventId)")
        showReminder(eventId, packageName, appLabel, message, elapsedMinutes, rule.postponeMinutes)
    }

    /**
     * 展示提醒：已授权悬浮窗时直接在应用上方弹出可交互卡片；
     * 未授权或添加悬浮窗失败时，降级为带「再刷 / 去学习 / 放下手机」按钮的高优先级通知。
     */
    private fun showReminder(
        eventId: Long,
        pkg: String,
        label: String,
        message: String,
        elapsedMinutes: Int,
        postponeMinutes: Int
    ) {
        val elapsedText = if (elapsedMinutes >= 60) DateUtils.formatMinutes(elapsedMinutes.toLong()) else "$elapsedMinutes 分钟"
        // 用户设置了「学习目标应用」时，卡片底部提示会说明将打开的目标应用
        val targetLabel = guardPrefs.learningTargetPackage
            ?.takeIf { it != pkg }
            ?.let { guardPrefs.learningTargetLabel.ifBlank { it } }
        val prompt = InterventionOverlay.Prompt(
            appLabel = label,
            elapsedText = elapsedText,
            message = message,
            postponeMinutes = postponeMinutes,
            learnTargetLabel = targetLabel
        )
        if (Settings.canDrawOverlays(context)) {
            runOnMain {
                val shown = InterventionOverlay.show(
                    context = context,
                    prompt = prompt,
                    onLearn = { scope.launch { handleSwitchToLearning(eventId) } },
                    onPostpone = { scope.launch { handlePostpone(eventId, pkg) } }
                )
                Log.i(TAG, "overlay shown=$shown for $pkg")
                if (!shown) showNotification(eventId, pkg, label, message, elapsedMinutes, postponeMinutes)
            }
        } else {
            showNotification(eventId, pkg, label, message, elapsedMinutes, postponeMinutes)
        }
    }

    private fun actionPendingIntent(action: String, eventId: Long, pkg: String): PendingIntent {
        // 显式 component 指向静态 receiver，确保通知按钮动作可靠送达
        val intent = Intent(context, InterventionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_EVENT_ID, eventId)
            putExtra(EXTRA_PACKAGE, pkg)
        }
        return PendingIntent.getBroadcast(
            context, eventId.toInt() + action.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * 「去学习」的通知动作：
     * - 未设置学习目标应用：直达知行「今日计划」页（Activity PendingIntent，不受后台启动限制）；
     * - 已设置且可启动：先经透明的 SwitchLearningActivity 补记「转学习」，再打开目标学习应用，
     *   目标应用失效时自动回退到今日计划页。
     */
    private fun learnPendingIntent(eventId: Long, pkg: String): PendingIntent {
        val targetPkg = guardPrefs.learningTargetPackage
        val hasTarget = targetPkg != null && targetPkg != pkg && resolveLaunchIntent(targetPkg) != null
        val intent = if (hasTarget) {
            Intent(context, SwitchLearningActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_EVENT_ID, eventId)
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(MainActivity.EXTRA_OPEN_TAB, "plan")
                putExtra(MainActivity.EXTRA_INTERVENTION_EVENT, eventId)
            }
        }
        return PendingIntent.getActivity(
            context, eventId.toInt() + 17, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun showNotification(
        eventId: Long,
        pkg: String,
        label: String,
        message: String,
        elapsedMinutes: Int,
        postponeMinutes: Int
    ) {
        if (!canPostNotification()) return
        Log.i(TAG, "fallback notification for $pkg")
        val openApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = "$label 已经刷了 $elapsedMinutes 分钟啦，$message"
        val notification: Notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("知行 · 该放下啦")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(R.drawable.ic_notification, "再刷${postponeMinutes}分钟", actionPendingIntent(ACTION_POSTPONE, eventId, pkg))
            .addAction(R.drawable.ic_notification, "去学习", learnPendingIntent(eventId, pkg))
            .addAction(R.drawable.ic_notification, "放下手机", actionPendingIntent(ACTION_GIVE_UP, eventId, pkg))
            .setAutoCancel(false)
            .build()
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    /** 会话结束（切到别的应用 / 锁屏 / 服务停止）时收起仍显示的提醒。 */
    fun onSessionEnded() {
        runOnMain { InterventionOverlay.hide() }
        notificationManager.cancel(NOTIFICATION_ID)
    }

    // ---------- 用户动作处理（由悬浮卡片或通知 Receiver 调用） ----------

    /** 再刷 N 分钟：记录「延后」、静默到延时结束，之后若仍在刷会再次提醒。 */
    suspend fun handlePostpone(eventId: Long, pkg: String) {
        val event = findEvent(eventId) ?: return
        val rule = repository.getRule(event.appId) ?: AppMonitorRule(appId = event.appId)
        val until = System.currentTimeMillis() + rule.postponeMinutes * 60_000L
        prefs.edit()
            .putLong("postpone_$pkg", until)
            .putLong("snooze_$pkg", until)
            .apply()
        dismiss()
        Log.i(TAG, "postpone $pkg by ${rule.postponeMinutes}m")
        repository.updateEvent(event.copy(postponeCount = event.postponeCount + 1, postponeUntil = until))
        repository.insertEventOnce(
            AppMonitorEvent(
                appId = event.appId,
                sessionId = event.sessionId,
                eventType = "延后",
                triggerTime = System.currentTimeMillis(),
                postponeCount = event.postponeCount + 1,
                idempotencyKey = "postpone_$eventId"
            )
        )
    }

    /**
     * 关掉娱乐应用去学习：
     * - 用户在设置里选了「学习目标应用」且可启动（且不是当前被提醒的应用）→ 直接打开该学习应用；
     * - 否则回到知行的「今日计划」页（学习任务与专注计时都在这）。
     * 无论哪种都只打开一个明确目标，避免进入系统「应用跳转」选择器。
     */
    suspend fun handleSwitchToLearning(eventId: Long) {
        val event = findEvent(eventId) ?: return
        repository.insertEventOnce(
            AppMonitorEvent(
                appId = event.appId, sessionId = event.sessionId, eventType = "转学习",
                triggerTime = System.currentTimeMillis(), idempotencyKey = "switch_$eventId"
            )
        )
        val monitoredPkg = repository.appById(event.appId)?.packageName
        withContext(Dispatchers.Main) {
            try {
                val targetPkg = guardPrefs.learningTargetPackage?.takeIf { it != monitoredPkg }
                val targetIntent = targetPkg?.let { resolveLaunchIntent(it) }
                val launched = targetIntent?.let { ti ->
                    Log.i(TAG, "switch to learning target=$targetPkg")
                    runCatching { context.startActivity(ti) }.isSuccess
                } ?: false
                if (!launched) launchZhiXingPlan()
            } finally {
                // 关键顺序：先拉起目标页，再收起悬浮卡片。
                // 拉起瞬间悬浮窗仍在屏幕上（可见窗口），系统才允许从后台启动 Activity；先收起会被拦截。
                dismiss()
            }
        }
    }

    /** 放下手机：记录「放下」并回到桌面。 */
    suspend fun handleGiveUp(eventId: Long) {
        val event = findEvent(eventId) ?: return
        repository.insertEventOnce(
            AppMonitorEvent(
                appId = event.appId, sessionId = event.sessionId, eventType = "放下",
                triggerTime = System.currentTimeMillis(), idempotencyKey = "giveup_$eventId"
            )
        )
        withContext(Dispatchers.Main) {
            try {
                val home = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(home) }
            } finally {
                dismiss()
            }
        }
    }

    private fun launchZhiXingPlan() {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_OPEN_TAB, "plan")
        }
        runCatching { context.startActivity(intent) }
    }

    /** 解析学习目标应用的启动 Intent；未安装/被停用/没有入口时返回 null */
    private fun resolveLaunchIntent(packageName: String): Intent? =
        runCatching {
            context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }.getOrNull()

    private suspend fun findEvent(eventId: Long): AppMonitorEvent? =
        repository.findEventById(eventId)

    fun dismiss() {
        runOnMain { InterventionOverlay.hide() }
        notificationManager.cancel(NOTIFICATION_ID)
    }
}
