package com.zhixing.app

import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.zhixing.app.core.common.PrivacyPrefs
import com.zhixing.app.data.repository.ZhiXingRepository
import com.zhixing.app.monitor.InterventionEngine
import com.zhixing.app.navigation.ZhiXingNavHost
import com.zhixing.app.ui.privacy.PrivacyGateScreen
import com.zhixing.app.ui.theme.ZhiXingTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var repository: ZhiXingRepository

    /** 干预提醒点「去学习」时带上目标页（如 plan），这里转交给导航层 */
    private val requestedTab = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        consentState.value = PrivacyPrefs.isAgreed(this)
        // 只在首次创建时读取启动参数，避免从最近任务恢复时反复跳回目标页
        if (savedInstanceState == null && consentState.value) {
            requestedTab.value = intent?.getStringExtra(EXTRA_OPEN_TAB)
            handleInterventionIntent(intent)
        }
        setContent {
            ZhiXingTheme {
                val agreed by consentState.collectAsState()
                if (agreed) {
                    val tab by requestedTab.collectAsState()
                    ZhiXingNavHost(
                        requestedTab = tab,
                        onRequestedTabHandled = { requestedTab.value = null }
                    )
                } else {
                    PrivacyGateScreen(
                        onAgree = {
                            PrivacyPrefs.agree(this)
                            consentState.value = true
                            // 同意后再补处理首次启动带来的跳转参数
                            requestedTab.value = intent?.getStringExtra(EXTRA_OPEN_TAB)
                            handleInterventionIntent(intent)
                        },
                        onExit = { finishAffinity() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 从系统设置返回或在设置页「撤回同意」后，同步最新同意状态
        consentState.value = PrivacyPrefs.isAgreed(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!PrivacyPrefs.isAgreed(this)) return
        intent.getStringExtra(EXTRA_OPEN_TAB)?.let { requestedTab.value = it }
        handleInterventionIntent(intent)
    }

    /** 从通知栏「去学习」进入时：收起提醒通知，并补记「转学习」流水。 */
    private fun handleInterventionIntent(intent: Intent?) {
        val eventId = intent?.getLongExtra(EXTRA_INTERVENTION_EVENT, 0L) ?: 0L
        if (eventId <= 0L) return
        intent?.removeExtra(EXTRA_INTERVENTION_EVENT)
        runCatching {
            getSystemService(NotificationManager::class.java)?.cancel(InterventionEngine.NOTIFICATION_ID)
        }
        lifecycleScope.launch {
            runCatching { repository.recordSwitchToLearning(eventId) }
        }
    }

    companion object {
        /** 进程内同意状态：未同意时主界面只展示首启同意页；设置页「撤回同意」会把它置回 false */
        val consentState = MutableStateFlow(false)

        const val EXTRA_OPEN_TAB = "open_tab"
        const val EXTRA_INTERVENTION_EVENT = "intervention_event_id"
    }
}
