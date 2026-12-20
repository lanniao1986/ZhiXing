package com.zhixing.app.ui.rhythm

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.app.alarm.AlarmScheduler
import com.zhixing.app.core.common.DateUtils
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

data class RhythmUiState(
    val config: SleepAlarmConfig? = null,
    val sessions: List<SleepSession> = emptyList(),
    val now: Long = System.currentTimeMillis(),
    val message: String = ""
)

@HiltViewModel
class RhythmViewModel @Inject constructor(
    private val repository: ZhiXingRepository,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(RhythmUiState())
    val uiState: StateFlow<RhythmUiState> = _uiState.asStateFlow()

    /** 串行化保存，避免快速连点步进器时多次写入乱序；>0 时忽略数据库回流的旧配置 */
    private val saveMutex = Mutex()
    private var pendingSaves = 0

    init {
        viewModelScope.launch {
            runCatching { repository.ensureSleepConfig() }
            repository.observeSleepConfig().collect { config ->
                if (config != null && pendingSaves == 0) {
                    _uiState.value = _uiState.value.copy(config = config)
                }
            }
        }
        viewModelScope.launch {
            repository.observeRecentSleepSessions(20).collect { sessions ->
                _uiState.value = _uiState.value.copy(sessions = sessions)
            }
        }
        viewModelScope.launch {
            while (isActive) {
                _uiState.value = _uiState.value.copy(now = System.currentTimeMillis())
                delay(1000)
            }
        }
    }

    /** 自动保存：步进器/开关/时间改动后立即落库并重排闹钟。 */
    fun update(transform: (SleepAlarmConfig) -> SleepAlarmConfig) {
        val current = _uiState.value.config ?: return
        save(transform(current), announce = false)
    }

    fun save(config: SleepAlarmConfig, announce: Boolean = true) {
        // 先乐观更新界面，保证连续快速点击时下一按基于最新值计算，不会吃掉增量
        _uiState.value = _uiState.value.copy(config = config)
        pendingSaves++
        viewModelScope.launch {
            try {
                saveMutex.withLock {
                    runCatching {
                        val saved = repository.saveSleepConfig(config)
                        AlarmScheduler.scheduleAll(appContext, saved)
                        // 期间没有更新的改动才回填数据库结果与提示
                        if (_uiState.value.config == config) {
                            _uiState.value = _uiState.value.copy(
                                config = saved,
                                message = if (announce) "已保存，闹钟已重新排程 ✨" else _uiState.value.message
                            )
                        }
                    }.onFailure {
                        _uiState.value = _uiState.value.copy(message = "保存失败：${it.message ?: "未知错误"}")
                    }
                }
            } finally {
                pendingSaves--
            }
        }
    }

    /** 10 秒后响铃，用于真机快速验收。 */
    fun testAlarm(type: String) {
        viewModelScope.launch {
            val at = System.currentTimeMillis() + 10_000L
            runCatching {
                val updated = repository.setEffectiveAlarm(type, at)
                AlarmScheduler.schedule(appContext, type, at)
                updated to at
            }.onSuccess { (updated, target) ->
                _uiState.value = _uiState.value.copy(
                    config = updated,
                    message = "⏰ 测试闹钟已设在 ${DateUtils.timeOf(target)}，10 秒后响铃"
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(message = "测试闹钟设置失败：${it.message ?: "未知错误"}")
            }
        }
    }

    fun testSleepLock() {
        viewModelScope.launch {
            runCatching {
                repository.setSleepLocked(true)
                SleepLockService.start(appContext)
                _uiState.value = _uiState.value.copy(message = "🔒 已进入睡眠锁，长按锁屏底部提示 3 秒可退出")
            }.onFailure {
                _uiState.value = _uiState.value.copy(message = "睡眠锁开启失败：${it.message ?: "未知错误"}")
            }
        }
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = "")
    }
}
