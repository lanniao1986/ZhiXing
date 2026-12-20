package com.zhixing.app.ui.monitor

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.AppInfo
import com.zhixing.app.core.model.AppUsageSession
import com.zhixing.app.data.repository.ZhiXingRepository
import com.zhixing.app.monitor.MonitorService
import com.zhixing.app.monitor.UsageProbe
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SystemAppUsage(val label: String, val minutes: Long)

data class MonitorUiState(
    val usagePermission: Boolean = false,
    val notificationPermission: Boolean = true,
    val overlayPermission: Boolean = false,
    val batteryIgnored: Boolean = false,
    val serviceRunning: Boolean = false,
    val sessions: List<AppUsageSession> = emptyList(),
    val apps: Map<Long, AppInfo> = emptyMap(),
    val systemTop: List<SystemAppUsage> = emptyList()
)

@HiltViewModel
class MonitorViewModel @Inject constructor(
    private val app: Application,
    private val repository: ZhiXingRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MonitorUiState())
    val uiState: StateFlow<MonitorUiState> = _uiState.asStateFlow()

    private val probe by lazy { UsageProbe(app) }

    init {
        refresh()
        observeSessions()
    }

    fun refresh() {
        viewModelScope.launch {
            val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
            val usageOk = UsageProbe.hasUsagePermission(app)
            val notifOk = Build.VERSION.SDK_INT < 33 ||
                app.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED

            // 系统侧今日 Top 应用（与数字健康对照），仅授权后可查
            val top = if (usageOk) {
                probe.todayTotals().take(8).map { (pkg, ms) ->
                    SystemAppUsage(probe.appLabel(pkg), ms / 60_000)
                }
            } else emptyList()

            val overlayOk = Settings.canDrawOverlays(app)
            val batteryOk = pm.isIgnoringBatteryOptimizations(app.packageName)
            val running = MonitorService.isRunning(app)
            _uiState.update {
                it.copy(
                    usagePermission = usageOk,
                    notificationPermission = notifOk,
                    overlayPermission = overlayOk,
                    batteryIgnored = batteryOk,
                    serviceRunning = running,
                    systemTop = top
                )
            }
        }
    }

    private fun observeSessions() {
        viewModelScope.launch {
            repository.observeSessions(DateUtils.today()).collect { sessions ->
                val apps = repository.allApps()
                _uiState.update {
                    it.copy(sessions = sessions, apps = apps.associateBy { a -> a.id })
                }
            }
        }
    }

    fun startService() {
        val intent = Intent(app, MonitorService::class.java).apply { action = MonitorService.ACTION_START }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) app.startForegroundService(intent)
            else app.startService(intent)
        }
        // 服务启动是异步的，稍等片刻再刷新运行状态
        viewModelScope.launch {
            delay(700)
            refresh()
        }
    }

    fun stopService() {
        val intent = Intent(app, MonitorService::class.java).apply { action = MonitorService.ACTION_STOP }
        runCatching { app.startService(intent) }
        viewModelScope.launch {
            delay(500)
            refresh()
        }
    }

    fun openUsageSettings(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun openNotificationSettings(): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)

    /**
     * 系统「电池优化」列表页：不申请 REQUEST_IGNORE_BATTERY_OPTIMIZATIONS 权限，
     * 由用户在列表里自行把知行设为「不限制 / 允许后台耗电」。
     */
    fun openBatterySettings(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    /** 悬浮窗（显示在其他应用上层）授权页：用于在抖音等应用上方直接弹出提醒卡片 */
    fun openOverlaySettings(): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            .apply { data = Uri.parse("package:${app.packageName}") }
}
