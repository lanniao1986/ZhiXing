package com.zhixing.app.ui.alarm

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.app.alarm.AlarmScheduler
import com.zhixing.app.core.model.SleepAlarmConfig
import com.zhixing.app.core.model.SleepSession
import com.zhixing.app.data.repository.ZhiXingRepository
import com.zhixing.app.lock.SleepLockService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AlarmUiState(
    val config: SleepAlarmConfig? = null,
    val session: SleepSession? = null,
    val now: Long = System.currentTimeMillis(),
    val warning: String? = null,
    val busy: Boolean = false
)

/** 响铃页与睡眠锁页共用：起床/睡觉/延后动作与警告判定。 */
@HiltViewModel
class AlarmViewModel @Inject constructor(
    private val repository: ZhiXingRepository,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(AlarmUiState())
    val uiState: StateFlow<AlarmUiState> = _uiState.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            runCatching {
                repository.observeSleepConfig().collect { cfg ->
                    if (cfg != null) _uiState.value = _uiState.value.copy(config = cfg)
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                _uiState.value = _uiState.value.copy(now = System.currentTimeMillis())
                delay(1000)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            runCatching {
                _uiState.value = _uiState.value.copy(
                    config = repository.ensureSleepConfig(),
                    session = repository.activeSession()
                )
            }
        }
    }

    fun dismissWarning() {
        _uiState.value = _uiState.value.copy(warning = null)
    }

    /**
     * 睡眠锁页长按 3 秒并确认后的显式退出通道：解除锁定并停止锁定服务。
     * 作息闹钟与本次睡眠会话保持不变，到点仍会正常响铃。
     */
    fun exitSleepLock(onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true)
            runCatching {
                repository.setSleepLocked(false)
                SleepLockService.stop(appContext)
            }
            _uiState.value = _uiState.value.copy(busy = false, warning = null)
            onDone()
        }
    }

    fun confirmWake(onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true)
            runCatching {
                repository.confirmWake(System.currentTimeMillis())
                val config = repository.ensureSleepConfig()
                AlarmScheduler.scheduleAll(appContext, config)
                SleepLockService.stop(appContext)
            }
            _uiState.value = _uiState.value.copy(busy = false, warning = null)
            onDone()
        }
    }

    fun snoozeWake(onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true)
            val config = runCatching { repository.snoozeWake() }.getOrNull()
            if (config != null) {
                AlarmScheduler.schedule(appContext, AlarmScheduler.TYPE_WAKE, config.effectiveWakeAt)
                val warn = if (config.wakeSnoozeCount >= config.maxWakeSnoozes) {
                    "你已经延后起床 ${config.wakeSnoozeCount} 次了。每一次赖床都在偷走今天的目标——现在起来，还来得及。"
                } else null
                _uiState.value = _uiState.value.copy(
                    config = config, busy = false,
                    warning = warn,
                    session = repository.activeSession()
                )
                if (warn == null) onDone()
            } else {
                _uiState.value = _uiState.value.copy(busy = false)
                onDone()
            }
        }
    }

    fun confirmSleep(onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true)
            runCatching {
                val session = repository.confirmSleep(System.currentTimeMillis())
                val config = repository.ensureSleepConfig()
                AlarmScheduler.scheduleAll(appContext, config)
                if (config.lockEnabled) SleepLockService.start(appContext)
                _uiState.value = _uiState.value.copy(session = session)
            }
            _uiState.value = _uiState.value.copy(busy = false, warning = null)
            onDone()
        }
    }

    fun snoozeSleep(onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true)
            val config = runCatching { repository.snoozeSleep() }.getOrNull()
            if (config != null) {
                AlarmScheduler.schedule(appContext, AlarmScheduler.TYPE_SLEEP, config.effectiveSleepAt)
                val warn = if (config.bedSnoozeCount >= config.maxSleepSnoozes) {
                    "已经延后睡觉 ${config.bedSnoozeCount} 次。睡眠不是可以无限透支的额度，放下手机去休息吧。"
                } else null
                _uiState.value = _uiState.value.copy(config = config, busy = false, warning = warn)
                if (warn == null) onDone()
            } else {
                _uiState.value = _uiState.value.copy(busy = false)
                onDone()
            }
        }
    }
}
