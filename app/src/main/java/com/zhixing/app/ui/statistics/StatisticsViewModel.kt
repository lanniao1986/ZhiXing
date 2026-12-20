package com.zhixing.app.ui.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.app.core.model.AppUsageRank
import com.zhixing.app.core.model.CategoryDuration
import com.zhixing.app.core.model.DayTrend
import com.zhixing.app.core.model.TimeLedger
import com.zhixing.app.data.repository.ZhiXingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StatisticsUiState(
    val days: Int = 7,
    val categories: List<CategoryDuration> = emptyList(),
    val appRank: List<AppUsageRank> = emptyList(),
    val eventCounts: Map<String, Int> = emptyMap(),
    val trend: List<DayTrend> = emptyList(),
    val focusMinutes: Long = 0,
    val studyMinutes: Long = 0,
    val entertainMinutes: Long = 0,
    val sleepMinutes: Long = 0,
    val idleMinutes: Long = 0,
    /** 今日时间账本：今天已过时间 = 睡眠 + 各应用分类 + 专注 + 闲置（不玩手机的时间） */
    val ledger: TimeLedger = TimeLedger(),
    val taskRate: Float = 0f,
    val loading: Boolean = true
)

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val repository: ZhiXingRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState())
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    fun load(days: Int = _uiState.value.days) {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, days = days) }
            val ledger = repository.todayTimeLedger()
            val byCat = ledger.categories.associate { it.category to it.seconds }
            val focusMin = ledger.focusSeconds / 60
            val todayPlan = repository.ensureTodayPlan()
            val rate = repository.taskProgress(todayPlan.id).taskRate
            val appRank = repository.todayAppRank()
            val eventCounts = repository.todayEventCounts()
            val trend = repository.recentTrend(days)

            // 挂起查询全部完成后再原子写入，避免切换 7/14 天时旧结果覆盖新结果
            _uiState.update {
                it.copy(
                    categories = ledger.categories,
                    appRank = appRank,
                    eventCounts = eventCounts,
                    trend = trend,
                    focusMinutes = focusMin,
                    studyMinutes = focusMin + (byCat["学习"] ?: 0L) / 60,
                    entertainMinutes = ((byCat["娱乐"] ?: 0L) + (byCat["游戏"] ?: 0L)) / 60,
                    sleepMinutes = ledger.sleepSeconds / 60,
                    idleMinutes = ledger.idleSeconds / 60,
                    ledger = ledger,
                    taskRate = rate,
                    loading = false
                )
            }
        }
    }
}
