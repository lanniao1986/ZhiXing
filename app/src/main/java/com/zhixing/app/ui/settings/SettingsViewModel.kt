package com.zhixing.app.ui.settings

import android.app.Application
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.app.MainActivity
import com.zhixing.app.alarm.AlarmScheduler
import com.zhixing.app.core.common.AppCategorizer
import com.zhixing.app.core.common.PrivacyPrefs
import com.zhixing.app.core.model.AppInfo
import com.zhixing.app.core.model.AppMonitorEvent
import com.zhixing.app.core.model.AppMonitorRule
import com.zhixing.app.data.repository.ZhiXingRepository
import com.zhixing.app.lock.SleepLockService
import com.zhixing.app.monitor.GuardPreferences
import com.zhixing.app.monitor.MonitorService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import javax.inject.Inject

data class AppRuleItem(val app: AppInfo, val rule: AppMonitorRule)
data class EventItem(val event: AppMonitorEvent, val appName: String, val category: String)
data class InstalledAppItem(val packageName: String, val label: String, val category: String)

data class SettingsUiState(
    val rules: List<AppRuleItem> = emptyList(),
    val events: List<EventItem> = emptyList(),
    /** 可选的学习目标应用；null 表示未设置（默认打开知行今日计划） */
    val learningTargetPackage: String? = null,
    val learningTargetLabel: String = "",
    val installedApps: List<InstalledAppItem> = emptyList(),
    val appsLoading: Boolean = false,
    val appsLoaded: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val app: Application,
    private val repository: ZhiXingRepository,
    private val guardPrefs: GuardPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            repository.seedMotivationsIfNeeded()
            val apps = repository.allApps()
            val byId = apps.associateBy { it.id }
            val items = apps.filter { it.isMonitored }.mapNotNull { app ->
                repository.getRule(app.id)?.let { AppRuleItem(app, it) }
            }
            val events = repository.eventsOfDay().map { event ->
                val a = byId[event.appId]
                EventItem(event, a?.appName ?: "应用#${event.appId}", a?.category ?: "其他")
            }
            _uiState.update {
                it.copy(
                    rules = items,
                    events = events,
                    learningTargetPackage = guardPrefs.learningTargetPackage,
                    learningTargetLabel = guardPrefs.learningTargetLabel
                )
            }
        }
    }

    /** 加载可选择的已安装应用（带启动入口的应用），只加载一次 */
    fun loadInstalledApps() {
        val state = _uiState.value
        if (state.appsLoaded || state.appsLoading) return
        _uiState.update { it.copy(appsLoading = true) }
        viewModelScope.launch {
            val installed = queryLaunchableApps()
            _uiState.update { it.copy(installedApps = installed, appsLoading = false, appsLoaded = true) }
        }
    }

    private suspend fun queryLaunchableApps(): List<InstalledAppItem> = withContext(Dispatchers.IO) {
        val pm = app.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching { pm.queryIntentActivities(launcherIntent, 0) }.getOrDefault(emptyList())
        val selfPkg = app.packageName
        val collator = Collator.getInstance()
        resolved.asSequence()
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == selfPkg) return@mapNotNull null
                val label = runCatching { ri.loadLabel(pm).toString() }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: pkg
                InstalledAppItem(pkg, label, AppCategorizer.categoryOf(pkg))
            }
            .distinctBy { it.packageName }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
            .toList()
    }

    /** 批量加入提醒名单（每个应用各自一条规则，默认 5 / 10 / 5 分钟） */
    fun addMonitoredApps(apps: List<InstalledAppItem>) {
        if (apps.isEmpty()) return
        viewModelScope.launch {
            apps.forEach { runCatching { repository.addMonitoredApp(it.packageName, it.label) } }
            refresh()
        }
    }

    fun saveRule(rule: AppMonitorRule) {
        viewModelScope.launch {
            repository.saveRule(rule)
            refresh()
        }
    }

    fun removeRule(item: AppRuleItem) {
        viewModelScope.launch {
            repository.removeMonitoredApp(item.app.id)
            refresh()
        }
    }

    /** 设置学习目标应用；传 null 表示清空（默认打开知行今日计划） */
    fun setLearningTarget(packageName: String?, label: String) {
        guardPrefs.setLearningTarget(packageName, label)
        _uiState.update {
            it.copy(
                learningTargetPackage = guardPrefs.learningTargetPackage,
                learningTargetLabel = guardPrefs.learningTargetLabel
            )
        }
    }

    fun clearLearningTarget() = setLearningTarget(null, "")

    /**
     * 撤回隐私同意：立即解除睡眠锁、停止行为守护与监控服务、取消作息闹钟，清除同意记录；
     * 进程内同意状态置 false，主界面会立刻切回首次同意页。本机已有数据不删除，重新同意即可继续使用。
     */
    fun revokeConsent() {
        viewModelScope.launch {
            runCatching { repository.setSleepLocked(false) }
            runCatching { AlarmScheduler.cancelAll(app) }
            runCatching {
                app.startService(
                    Intent(app, MonitorService::class.java).apply { action = MonitorService.ACTION_STOP }
                )
            }
            runCatching { SleepLockService.stop(app) }
            PrivacyPrefs.revoke(app)
            MainActivity.consentState.value = false
        }
    }
}
