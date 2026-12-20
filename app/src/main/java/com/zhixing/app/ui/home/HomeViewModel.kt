package com.zhixing.app.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.DailyTask
import com.zhixing.app.core.model.Goal
import com.zhixing.app.data.repository.TaskProgress
import com.zhixing.app.data.repository.ZhiXingRepository
import com.zhixing.app.monitor.MonitorService
import com.zhixing.app.monitor.UsageProbe
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

data class HomeUiState(
    val date: String = DateUtils.today(),
    val greeting: String = greetingNow(),
    val progress: TaskProgress = TaskProgress(0f, 0f, 0, 0),
    val studyMinutes: Long = 0,
    val entertainmentMinutes: Long = 0,
    val points: Int = 0,
    val streak: Int = 0,
    val tasks: List<DailyTask> = emptyList(),
    /** 新建任务弹层里可选的关联目标（与计划页一致） */
    val goals: List<Goal> = emptyList(),
    val monitorActive: Boolean = false
)

private fun greetingNow(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..10 -> "早上好呀"
    in 11..13 -> "中午好呀"
    in 14..17 -> "下午好呀"
    in 18..22 -> "晚上好呀"
    else -> "夜深了，早点休息"
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: ZhiXingRepository,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var currentPlanId: Long = 0
    private var collectJob: Job? = null

    init {
        viewModelScope.launch {
            val plan = repository.ensureTodayPlan()
            currentPlanId = plan.id
            bind(plan.id)
        }
    }

    /** 任务、监控会话或目标任一变化，都重算首页数据（学习/娱乐时长来自真实会话）。 */
    private fun bind(planId: Long) {
        collectJob?.cancel()
        collectJob = viewModelScope.launch {
            combine(
                repository.observeTasks(planId),
                repository.observeSessions(DateUtils.today()),
                repository.observeGoals()
            ) { tasks, _, goals -> tasks to goals }.collect { (tasks, goals) -> refresh(tasks, goals) }
        }
    }

    /** 回到首页时刷新：处理跨天切换计划，并同步监控/睡眠锁等系统状态。 */
    fun onResume() {
        viewModelScope.launch {
            val plan = repository.ensureTodayPlan()
            if (plan.id != currentPlanId) {
                currentPlanId = plan.id
                bind(plan.id)
            }
            refresh()
        }
    }

    private suspend fun refresh(tasks: List<DailyTask>? = null, goals: List<Goal>? = null) {
        // 所有挂起查询先算完，再用 update 原子写入，避免并发刷新互相覆盖字段
        val progress = repository.taskProgress(currentPlanId)
        val categorySec = repository.todayCategorySeconds()
        val monitorActive = runCatching {
            UsageProbe.hasUsagePermission(appContext) && MonitorService.isRunning(appContext)
        }.getOrDefault(false)
        val points = repository.totalPoints()
        val streak = repository.currentStreak()
        val greeting = greetingNow()
        val today = DateUtils.today()
        _uiState.update { cur ->
            cur.copy(
                date = today,
                greeting = greeting,
                progress = progress,
                tasks = tasks ?: cur.tasks,
                goals = goals ?: cur.goals,
                studyMinutes = (categorySec["学习"] ?: 0L) / 60,
                entertainmentMinutes = (categorySec["娱乐"] ?: 0L) / 60,
                points = points,
                streak = streak,
                monitorActive = monitorActive
            )
        }
    }

    /**
     * 与计划页共用 TaskCreateForm：日期、开始时间、时长都由用户在表单里明确选择，
     * 不再自己取「当前时间」当任务时间。date 可以是今天，也可以是之后某天。
     */
    fun addTask(
        title: String,
        category: String,
        priority: Int,
        date: String,
        start: Long,
        end: Long,
        goalId: Long
    ) {
        viewModelScope.launch {
            // 结束时间不超过当天末尾，时长与实际区间保持一致
            val safeEnd = end.coerceAtMost(DateUtils.dayEnd(date))
            if (safeEnd - start < 60_000L) return@launch
            val plan = repository.ensurePlan(date)
            if (date == DateUtils.today() && plan.id != currentPlanId) {
                // 跨天后首次新建：跟紧今天的 plan，首页列表才会立即刷新
                currentPlanId = plan.id
                bind(plan.id)
            }
            repository.addTask(
                DailyTask(
                    planId = plan.id,
                    goalId = goalId,
                    title = title.trim(),
                    category = category,
                    priority = priority,
                    plannedStart = start,
                    plannedEnd = safeEnd,
                    estimatedMinutes = ((safeEnd - start) / 60_000L).toInt().coerceAtLeast(1)
                )
            )
            refresh()
        }
    }

    /** 统一走 Repository：闭合计时记录、写实际耗时、幂等计积分。 */
    fun completeTask(task: DailyTask) {
        viewModelScope.launch {
            repository.completeTask(task.id)
            refresh()
        }
    }
}
