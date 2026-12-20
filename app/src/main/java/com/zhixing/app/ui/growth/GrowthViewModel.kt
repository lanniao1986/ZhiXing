package com.zhixing.app.ui.growth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.DailyReview
import com.zhixing.app.core.model.RewardRecord
import com.zhixing.app.data.repository.GrowthSnapshot
import com.zhixing.app.data.repository.ZhiXingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GrowthUiState(
    val snapshot: GrowthSnapshot = GrowthSnapshot(0, 0, 0, 0, emptyList()),
    val rewards: List<RewardRecord> = emptyList(),
    val reviews: List<DailyReview> = emptyList(),
    val todayReview: DailyReview? = null,
    val justSaved: Boolean = false
)

@HiltViewModel
class GrowthViewModel @Inject constructor(
    private val repository: ZhiXingRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(GrowthUiState())
    val uiState: StateFlow<GrowthUiState> = _uiState.asStateFlow()

    init {
        refresh()
        observeRewards()
        observeReviews()
        loadTodayReview()
    }

    fun refresh() {
        viewModelScope.launch {
            val snapshot = repository.growthSnapshot()
            _uiState.update { it.copy(snapshot = snapshot) }
        }
    }

    private fun observeRewards() {
        viewModelScope.launch {
            repository.observeRecentRewards(20).collect { rewards ->
                // 积分流水变化通常伴随成就解锁，顺带刷新快照；
                // 先取完挂起数据再原子更新，避免覆盖其它协程刚写入的字段
                val snapshot = repository.growthSnapshot()
                _uiState.update { it.copy(rewards = rewards, snapshot = snapshot) }
            }
        }
    }

    private fun observeReviews() {
        viewModelScope.launch {
            repository.observeRecentReviews(30).collect { reviews ->
                _uiState.update { it.copy(reviews = reviews) }
            }
        }
    }

    private fun loadTodayReview() {
        viewModelScope.launch {
            val today = repository.reviewOf(DateUtils.today())
            _uiState.update { it.copy(todayReview = today) }
        }
    }

    fun saveReview(review: DailyReview) {
        viewModelScope.launch {
            runCatching {
                val id = repository.saveReview(review)
                // 首次复盘给予积分（幂等，同一天只领一次，用复盘记录 ID 作为来源）
                repository.awardReward("每日复盘", id, 5, "完成今日复盘")
            }
            val saved = repository.reviewOf(DateUtils.today())
            val snapshot = repository.growthSnapshot()
            _uiState.update {
                it.copy(todayReview = saved, snapshot = snapshot, justSaved = true)
            }
            // 让「已保存」提示停留一会儿再收起，避免闪现一帧
            delay(2600)
            _uiState.update { it.copy(justSaved = false) }
        }
    }
}
