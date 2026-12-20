package com.zhixing.app.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.DailyTask
import com.zhixing.app.core.model.DatedTask
import com.zhixing.app.core.model.Goal
import com.zhixing.app.core.model.TaskTimeLog
import com.zhixing.app.data.repository.TaskProgress
import com.zhixing.app.data.repository.ZhiXingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/** 周视图里的一天：日期 + 当天全部任务（已按开始时间排序） */
data class PlanDay(
    val date: String,
    val tasks: List<DailyTask> = emptyList()
) {
    /** 有效任务（不含已取消） */
    val validTasks: List<DailyTask> get() = tasks.filter { it.completionStatus != "取消" }
    val doneCount: Int get() = tasks.count { it.completionStatus == "完成" }
    val plannedMinutes: Int get() = validTasks.sumOf { it.estimatedMinutes }
}

data class PlanUiState(
    val date: String = DateUtils.today(),
    val planId: Long = 0,
    val tasks: List<DailyTask> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val progress: TaskProgress = TaskProgress(0f, 0f, 0, 0),
    /** 计划页视图：false=日视图（时间轴），true=周视图（一周安排总览） */
    val weekMode: Boolean = false,
    /** 当前日期所在周的周一 */
    val weekStart: String = DateUtils.weekDatesOf(DateUtils.today()).first(),
    /** 当前日期所在周的 7 天（周一到周日）及其任务 */
    val weekDays: List<PlanDay> = emptyList(),
    /** 一次性轻提示（自动清除） */
    val message: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlanViewModel @Inject constructor(
    private val repository: ZhiXingRepository
) : ViewModel() {

    private val _date = MutableStateFlow(DateUtils.today())
    private val _uiState = MutableStateFlow(PlanUiState())
    val uiState: StateFlow<PlanUiState> = _uiState.asStateFlow()

    private val _logs = MutableStateFlow<List<TaskTimeLog>>(emptyList())
    val logs: StateFlow<List<TaskTimeLog>> = _logs.asStateFlow()

    private var logsJob: Job? = null

    private data class Loaded(
        val date: String,
        val planId: Long,
        val tasks: List<DailyTask>,
        val goals: List<Goal>,
        val weekDates: List<String>,
        val weekDatedTasks: List<DatedTask>
    )

    init {
        viewModelScope.launch {
            _date.flatMapLatest { date ->
                val plan = repository.ensurePlan(date)
                val weekDates = DateUtils.weekDatesOf(date)
                // 日任务 + 目标 + 本周（周一至周日）全部任务：新增/修改/删除/沿用上周都会自动刷新
                combine(
                    repository.observeTasks(plan.id),
                    repository.observeGoals(),
                    repository.observeWeekTasks(weekDates.first(), weekDates.last())
                ) { tasks, goals, weekTasks ->
                    Loaded(date, plan.id, tasks, goals, weekDates, weekTasks)
                }
            }.collect { loaded ->
                val progress = repository.taskProgress(loaded.planId)
                val grouped = loaded.weekDatedTasks.groupBy { it.planDate }
                val days = loaded.weekDates.map { d ->
                    PlanDay(d, grouped[d].orEmpty().map { it.task })
                }
                _uiState.update {
                    it.copy(
                        date = loaded.date,
                        planId = loaded.planId,
                        tasks = loaded.tasks,
                        goals = loaded.goals,
                        progress = progress,
                        weekStart = loaded.weekDates.first(),
                        weekDays = days
                    )
                }
            }
        }
    }

    fun selectDate(date: String) {
        if (date != _date.value) _date.value = date
    }

    fun changeDate(deltaDays: Int) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = DateUtils.dayStart(_date.value)
            add(Calendar.DAY_OF_MONTH, deltaDays)
        }
        selectDate(DateUtils.dateOf(cal.timeInMillis))
    }

    fun backToToday() = selectDate(DateUtils.today())

    fun setWeekMode(enabled: Boolean) {
        _uiState.update { it.copy(weekMode = enabled) }
    }

    /**
     * 在指定日期创建任务（start/end 为该日毫秒时间戳）。
     * date 可不同于当前查看的日期——周视图里给某一天「＋ 添加」时直接落到那一天。
     */
    fun addTask(
        title: String,
        category: String,
        priority: Int,
        start: Long,
        end: Long,
        goalId: Long,
        date: String = _date.value
    ) {
        viewModelScope.launch {
            // 结束时间不超过当天末尾，时长与实际区间保持一致
            val safeEnd = end.coerceAtMost(DateUtils.dayEnd(date))
            if (safeEnd - start < 60_000L) return@launch
            val plan = repository.ensurePlan(date)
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
            // 在表单里把日期改到了别的天：日视图看不到新任务，轻提示一下去处
            if (date != _date.value) {
                _uiState.update { it.copy(message = "已安排到 ${DateUtils.dayLabel(date)}") }
            }
        }
    }

    fun updateTask(task: DailyTask) {
        viewModelScope.launch {
            repository.updateTask(task)
            refreshProgress()
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
            refreshProgress()
        }
    }

    /** 拖动任务：整体平移，保持时长不变，限制在当天范围内 */
    fun reschedule(task: DailyTask, deltaMinutes: Int) {
        if (deltaMinutes == 0) return
        viewModelScope.launch {
            val dayStart = DateUtils.dayStart(_date.value)
            val dayEnd = DateUtils.dayEnd(_date.value)
            val duration = task.plannedEnd - task.plannedStart
            var newStart = task.plannedStart + deltaMinutes * 60_000L
            if (newStart < dayStart) newStart = dayStart
            if (newStart + duration > dayEnd) newStart = dayEnd - duration
            // 对齐到 5 分钟刻度，时间轴看起来更整齐
            val step = 5 * 60_000L
            newStart = (newStart + step / 2) / step * step
            if (newStart < dayStart) newStart = dayStart
            if (newStart + duration > dayEnd) newStart = dayEnd - duration
            repository.rescheduleTask(task.id, newStart, newStart + duration)
        }
    }

    fun startTask(taskId: Long) {
        viewModelScope.launch { repository.startTask(taskId) }
    }

    fun completeTask(taskId: Long, note: String = "") {
        viewModelScope.launch {
            repository.completeTask(taskId, note)
            refreshProgress()
        }
    }

    /** 顺延到明天 */
    fun postponeToTomorrow(taskId: Long) {
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                timeInMillis = DateUtils.dayStart(_date.value)
                add(Calendar.DAY_OF_MONTH, 1)
            }
            repository.postponeTask(taskId, DateUtils.dateOf(cal.timeInMillis))
            refreshProgress()
        }
    }

    /** 沿用上周：把上周同一天的任务复制到本周还空着的日子 */
    fun copyLastWeek() {
        viewModelScope.launch {
            val copied = repository.copyPreviousWeekIntoTargets(DateUtils.weekDatesOf(_date.value).first())
            val msg = if (copied > 0) {
                "已从上周沿用 $copied 项任务～"
            } else {
                "上周没有可沿用的任务，或这周已经排好啦"
            }
            _uiState.update { it.copy(message = msg) }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = "") }
    }

    /** 只保留一个日志收集任务，切换任务时自动取消旧的，避免泄漏与串数据。 */
    fun observeTaskLogs(taskId: Long) {
        logsJob?.cancel()
        logsJob = viewModelScope.launch {
            repository.observeTimeLogs(taskId).collect { _logs.value = it }
        }
    }

    fun clearLogs() {
        logsJob?.cancel()
        logsJob = null
        _logs.value = emptyList()
    }

    suspend fun actualMinutes(taskId: Long): Int = repository.actualMinutes(taskId)

    fun addGoal(title: String, category: String, targetMinutes: Int) {
        viewModelScope.launch {
            repository.addGoal(Goal(title = title.trim(), category = category, targetValue = targetMinutes.toDouble(), unit = "分钟"))
        }
    }

    fun deleteGoal(goalId: Long) {
        viewModelScope.launch { repository.deleteGoal(goalId) }
    }

    private suspend fun refreshProgress() {
        // 先取数再原子更新：否则 copy 会基于旧的 tasks 快照覆盖掉 Room Flow 刚推来的新列表
        val progress = repository.taskProgress(_uiState.value.planId)
        _uiState.update { it.copy(progress = progress) }
    }
}
