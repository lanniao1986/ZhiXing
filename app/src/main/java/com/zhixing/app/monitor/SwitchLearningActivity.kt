package com.zhixing.app.monitor

import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.zhixing.app.MainActivity
import com.zhixing.app.data.repository.ZhiXingRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 通知栏「去学习」的透明中转页（无界面）：
 * 1. 收起干预通知并幂等补记「转学习」流水；
 * 2. 若用户设置了可启动的「学习目标应用」则直接打开它；
 * 3. 否则（未设置 / 目标应用已失效 / 目标就是当前被提醒的应用）回退到知行「今日计划」页。
 * 用 Activity 而不是广播中转，是为了从通知栏启动时拥有系统允许的前台启动资格。
 */
@AndroidEntryPoint
class SwitchLearningActivity : ComponentActivity() {

    @Inject lateinit var repository: ZhiXingRepository
    @Inject lateinit var guardPrefs: GuardPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val eventId = intent?.getLongExtra(InterventionEngine.EXTRA_EVENT_ID, 0L) ?: 0L
        runCatching {
            getSystemService(NotificationManager::class.java)?.cancel(InterventionEngine.NOTIFICATION_ID)
        }
        lifecycleScope.launch {
            if (eventId > 0L) {
                runCatching { repository.recordSwitchToLearning(eventId) }
            }
            val monitoredPkg = if (eventId > 0L) {
                runCatching {
                    val appId = repository.findEventById(eventId)?.appId ?: 0L
                    repository.appById(appId)?.packageName
                }.getOrNull()
            } else null

            val targetPkg = guardPrefs.learningTargetPackage?.takeIf { it != monitoredPkg }
            val launched = targetPkg?.let { pkg ->
                runCatching {
                    packageManager.getLaunchIntentForPackage(pkg)?.let { ti ->
                        startActivity(ti.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        true
                    } ?: false
                }.getOrDefault(false)
            } ?: false

            if (!launched) {
                runCatching {
                    startActivity(
                        Intent(this@SwitchLearningActivity, MainActivity::class.java).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                            )
                            putExtra(MainActivity.EXTRA_OPEN_TAB, "plan")
                        }
                    )
                }
            }
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}
