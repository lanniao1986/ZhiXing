package com.zhixing.app.data.repository

import com.zhixing.app.core.common.AppCategorizer
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.database.dao.MonitorDao
import com.zhixing.app.core.database.dao.PlanDao
import com.zhixing.app.core.database.dao.SleepDao
import com.zhixing.app.core.database.dao.StatsDao
import com.zhixing.app.core.model.Achievement
import com.zhixing.app.core.model.AppInfo
import com.zhixing.app.core.model.AppMonitorEvent
import com.zhixing.app.core.model.AppMonitorRule
import com.zhixing.app.core.model.AppUsageSession
import com.zhixing.app.core.model.DailyPlan
import com.zhixing.app.core.model.DailyReview
import com.zhixing.app.core.model.DailyStatistics
import com.zhixing.app.core.model.DailyTask
import com.zhixing.app.core.model.DatedTask
import com.zhixing.app.core.model.DayTrend
import com.zhixing.app.core.model.Goal
import com.zhixing.app.core.model.RewardRecord
import com.zhixing.app.core.model.SleepAlarmConfig
import com.zhixing.app.core.model.SleepSession
import com.zhixing.app.core.model.TaskTimeLog
import com.zhixing.app.core.model.TimeLedger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 统一数据出口。方案的 AI 扩展要求：未来 AI 通过 StatisticsRepository /
 * UserBehaviorRepository 读取整理好的结构化数据，而不直接操作底层数据库。
 * 这里先聚合为单一 Repository，后续可按职责拆分，接口保持稳定。
 */
@Singleton
class ZhiXingRepository @Inject constructor(
    private val planDao: PlanDao,
    private val monitorDao: MonitorDao,
    private val statsDao: StatsDao,
    private val sleepDao: SleepDao
) {

    // ---------- 计划 ----------

    suspend fun ensureTodayPlan(): DailyPlan {
        val today = DateUtils.today()
        return planDao.getPlan(today) ?: run {
            val id = planDao.upsertPlan(DailyPlan(planDate = today, title = "今日计划"))
            DailyPlan(id = id, planDate = today, title = "今日计划")
        }
    }

    fun observeTodayPlan(): Flow<DailyPlan?> = planDao.observePlan(DateUtils.today())

    fun observeTasks(planId: Long): Flow<List<DailyTask>> = planDao.observeTasks(planId)

    suspend fun ensurePlan(date: String): DailyPlan {
        return planDao.getPlan(date) ?: run {
            val id = planDao.upsertPlan(DailyPlan(planDate = date, title = "今日计划"))
            DailyPlan(id = id, planDate = date, title = "今日计划")
        }
    }

    fun observePlan(date: String): Flow<DailyPlan?> = planDao.observePlan(date)

    suspend fun addTask(task: DailyTask): Long = planDao.upsertTask(task)

    suspend fun updateTask(task: DailyTask) = planDao.updateTask(task)

    suspend fun deleteTask(taskId: Long) = planDao.deleteTask(taskId)

    /** 拖动任务块改时：仅修改计划时间，不触碰实际执行记录 */
    suspend fun rescheduleTask(taskId: Long, newStart: Long, newEnd: Long) {
        planDao.getTask(taskId)?.let {
            planDao.updateTask(it.copy(plannedStart = newStart, plannedEnd = newEnd))
        }
    }

    /** 开始任务：写入一条未结束的真实时间记录 */
    suspend fun startTask(taskId: Long) {
        if (planDao.getOpenTimeLog(taskId) != null) return
        planDao.insertTimeLog(TaskTimeLog(taskId = taskId, startTime = System.currentTimeMillis()))
        planDao.getTask(taskId)?.let {
            planDao.updateTask(it.copy(completionStatus = "进行中"))
        }
    }

    /** 完成任务：闭合时间记录，写入实际耗时与完成说明，并计积分（同一任务只领一次） */
    suspend fun completeTask(taskId: Long, note: String = "") {
        // 已完成的任务再次点击不重复闭合计时、不覆盖完成说明（幂等）
        if (planDao.getTask(taskId)?.completionStatus == "完成") return
        val now = System.currentTimeMillis()
        val open = planDao.getOpenTimeLog(taskId)
        if (open != null) {
            // duration_seconds 字段以秒为单位，这里把毫秒差换算成秒
            planDao.closeTimeLog(open.id, now, maxOf(0L, now - open.startTime) / 1000)
        }
        planDao.getTask(taskId)?.let {
            val actualSec = planDao.sumActualSeconds(taskId)
            planDao.updateTask(
                it.copy(
                    completionStatus = "完成",
                    actualMinutes = (actualSec / 60).toInt(),
                    completionNote = note,
                    completedAt = now
                )
            )
            awardReward("完成普通任务", taskId, 10, "完成任务：${it.title}")
        }
    }

    /** 顺延未完成任务到指定日期（作为新任务写入新计划，保留原任务的历史记录） */
    suspend fun postponeTask(taskId: Long, targetDate: String): Long? {
        val task = planDao.getTask(taskId) ?: return null
        val newPlan = ensurePlan(targetDate)
        val offset = DateUtils.dayStart(targetDate) - DateUtils.dayStart(DateUtils.dateOf(task.plannedStart))
        return planDao.upsertTask(
            task.copy(
                id = 0,
                planId = newPlan.id,
                plannedStart = task.plannedStart + offset,
                plannedEnd = task.plannedEnd + offset,
                completionStatus = "待开始",
                completedAt = 0
            )
        )
    }

    suspend fun actualMinutes(taskId: Long): Int = (planDao.sumActualSeconds(taskId) / 60).toInt()

    // ---------- 周计划 ----------

    /** 观察某段日期（含首尾）内每天的任务，带计划日期；不存在的日期不会建空计划 */
    fun observeWeekTasks(from: String, to: String): Flow<List<DatedTask>> = planDao.observeTasksInRange(from, to)

    /**
     * 沿用上周：把上周同一天的任务复制到本周「还完全空着」的日子（同时间、重置为待开始），
     * 本周已经排了任务的日子跳过，避免重复堆叠。返回复制出的任务数。
     */
    suspend fun copyPreviousWeekIntoTargets(weekStart: String): Int {
        val weekDates = DateUtils.weekDatesOf(weekStart)
        val prevStart = DateUtils.shiftDate(weekDates.first(), -7)
        val all = planDao.tasksInRange(prevStart, weekDates.last())
        val byDate = all.groupBy { it.planDate }
        var copied = 0
        for (date in weekDates) {
            if (byDate[date].orEmpty().isNotEmpty()) continue
            val srcDate = DateUtils.shiftDate(date, -7)
            val src = byDate[srcDate].orEmpty().filter { it.task.completionStatus != "取消" }
            if (src.isEmpty()) continue
            val targetPlan = ensurePlan(date)
            val offset = DateUtils.dayStart(date) - DateUtils.dayStart(srcDate)
            src.forEach { dated ->
                val t = dated.task
                planDao.upsertTask(
                    t.copy(
                        id = 0,
                        planId = targetPlan.id,
                        plannedStart = t.plannedStart + offset,
                        plannedEnd = t.plannedEnd + offset,
                        actualMinutes = 0,
                        completionStatus = "待开始",
                        completionNote = "",
                        completedAt = 0
                    )
                )
                copied++
            }
        }
        return copied
    }

    fun observeTimeLogs(taskId: Long): Flow<List<TaskTimeLog>> = planDao.observeTimeLogs(taskId)

    // ---------- 目标 ----------

    fun observeGoals(): Flow<List<Goal>> = planDao.observeAllGoals()

    suspend fun addGoal(goal: Goal): Long = planDao.upsertGoal(goal)

    suspend fun deleteGoal(goalId: Long) = planDao.deleteGoal(goalId)

    suspend fun taskProgress(planId: Long): TaskProgress {
        val total = planDao.countValidTasks(planId)
        val done = planDao.countCompletedTasks(planId)
        val plannedMin = planDao.sumPlannedMinutes(planId)
        val doneMin = planDao.sumCompletedPlannedMinutes(planId)
        return TaskProgress(
            taskRate = if (total > 0) done.toFloat() / total else 0f,
            timeRate = if (plannedMin > 0) doneMin.toFloat() / plannedMin else 0f,
            doneTasks = done,
            totalTasks = total
        )
    }

    // ---------- 应用监控 ----------

    fun observeApps(): Flow<List<AppInfo>> = monitorDao.observeApps()

    /** 一次性读取已建档应用（供监控页把 session.appId 映射为名称） */
    suspend fun allApps(): List<AppInfo> = observeApps().first()

    suspend fun addOrUpdateApp(app: AppInfo): Long = monitorDao.upsertApp(app)

    fun observeSessions(date: String): Flow<List<AppUsageSession>> = monitorDao.observeSessions(date)

    /**
     * 记录一段前台使用会话。自动为未知应用建档并按包名推断分类。
     * durationSeconds 单位为秒（调用方传入毫秒差，此处统一换算）。
     */
    suspend fun recordSession(packageName: String, appLabel: String, startTime: Long, endTime: Long) {
        var app = monitorDao.getAppByPackage(packageName)
        if (app == null) {
            val category = AppCategorizer.categoryOf(packageName)
            val id = monitorDao.upsertApp(
                AppInfo(
                    packageName = packageName,
                    appName = appLabel.ifBlank { packageName },
                    category = category,
                    isMonitored = AppCategorizer.isInterventionCategory(category),
                    isLearning = category == "学习"
                )
            )
            app = monitorDao.getAppByPackage(packageName)
                ?: AppInfo(id = id, packageName = packageName, appName = appLabel, category = AppCategorizer.categoryOf(packageName))
        }
        val durationSec = maxOf(0L, (endTime - startTime) / 1000)
        if (durationSec <= 0L) return
        monitorDao.insertSession(
            AppUsageSession(
                appId = app.id,
                startTime = startTime,
                endTime = endTime,
                durationSeconds = durationSec,
                sessionDate = DateUtils.dateOf(startTime)
            )
        )
    }

    // ---------- 主动干预 ----------

    /**
     * 确保应用已建档并返回其规则（没有规则时返回 null）。
     * 只有仍在守护名单里的「娱乐/游戏」应用才会自动补一条默认规则；
     * 用户手动移除提醒、或用户自行添加的非娱乐应用，不会在这里被意外复活/误加规则。
     */
    suspend fun ensureAppAndRule(packageName: String, appLabel: String): Pair<AppInfo, AppMonitorRule?> {
        var app = monitorDao.getAppByPackage(packageName)
        if (app == null) {
            val category = AppCategorizer.categoryOf(packageName)
            val monitored = AppCategorizer.isInterventionCategory(category)
            val id = monitorDao.upsertApp(
                AppInfo(
                    packageName = packageName,
                    appName = appLabel.ifBlank { packageName },
                    category = category,
                    isMonitored = monitored,
                    isLearning = category == "学习"
                )
            )
            app = AppInfo(
                id = id,
                packageName = packageName,
                appName = appLabel.ifBlank { packageName },
                category = category,
                isMonitored = monitored,
                isLearning = category == "学习"
            )
        }
        // 无论新建还是已有，干预类应用缺规则时都补一条默认规则并落库
        // （避免 recordSession 建档路径绕过规则初始化）
        var rule = monitorDao.getRule(app.id)
        if (rule == null && app.isMonitored && AppCategorizer.isInterventionCategory(app.category)) {
            val id = monitorDao.upsertRule(
                AppMonitorRule(
                    appId = app.id,
                    firstReminderMinutes = 5,
                    repeatIntervalMinutes = 10,
                    postponeMinutes = 5
                )
            )
            rule = AppMonitorRule(
                id = id, appId = app.id, firstReminderMinutes = 5,
                repeatIntervalMinutes = 10, postponeMinutes = 5
            )
        }
        return app to rule
    }

    suspend fun getRule(appId: Long): AppMonitorRule? = monitorDao.getRule(appId)
    suspend fun saveRule(rule: AppMonitorRule) = monitorDao.upsertRule(rule)
    suspend fun appById(appId: Long): AppInfo? = monitorDao.getAppById(appId)

    /**
     * 把用户选中的应用加入提醒名单（可多选逐个调用）：
     * 建档时保留已有分类；缺规则时补一条默认规则（连续 5 分钟提醒 / 每 10 分钟重复 / 延后 5 分钟）。
     */
    suspend fun addMonitoredApp(packageName: String, label: String): AppInfo {
        val existing = monitorDao.getAppByPackage(packageName)
        val app = if (existing == null) {
            val category = AppCategorizer.categoryOf(packageName)
            val name = label.ifBlank { packageName }
            val id = monitorDao.upsertApp(
                AppInfo(
                    packageName = packageName,
                    appName = name,
                    category = category,
                    isMonitored = true,
                    isLearning = category == "学习"
                )
            )
            AppInfo(
                id = id,
                packageName = packageName,
                appName = name,
                category = category,
                isMonitored = true,
                isLearning = category == "学习"
            )
        } else {
            val name = label.ifBlank { existing.appName }
            if (!existing.isMonitored || name != existing.appName) {
                monitorDao.upsertApp(existing.copy(isMonitored = true, appName = name))
            }
            existing.copy(isMonitored = true, appName = name)
        }
        if (monitorDao.getRule(app.id) == null) {
            monitorDao.upsertRule(
                AppMonitorRule(
                    appId = app.id,
                    firstReminderMinutes = 5,
                    repeatIntervalMinutes = 10,
                    postponeMinutes = 5
                )
            )
        }
        return app
    }

    /** 从提醒名单移除某应用：规则删除、标记取消守护；历史会话与流水保留 */
    suspend fun removeMonitoredApp(appId: Long) {
        monitorDao.getAppById(appId)?.let { monitorDao.upsertApp(it.copy(isMonitored = false)) }
        monitorDao.deleteRule(appId)
    }

    /** 幂等写入干预事件：成功返回新事件 ID，key 已存在返回 null */
    suspend fun insertEventOnce(event: AppMonitorEvent): Long? {
        if (monitorDao.countEventByKey(event.idempotencyKey) > 0) return null
        return monitorDao.insertEvent(event)
    }

    suspend fun updateEvent(event: AppMonitorEvent) = monitorDao.updateEvent(event)
    suspend fun findEventById(eventId: Long): AppMonitorEvent? = monitorDao.getEventById(eventId)

    /** 通知栏「去学习」直达计划页时补记一条「转学习」事件（与悬浮卡片的幂等键一致，不会重复计数）。 */
    suspend fun recordSwitchToLearning(eventId: Long): Boolean {
        val event = monitorDao.getEventById(eventId) ?: return false
        return insertEventOnce(
            AppMonitorEvent(
                appId = event.appId,
                sessionId = event.sessionId,
                eventType = "转学习",
                triggerTime = System.currentTimeMillis(),
                idempotencyKey = "switch_$eventId"
            )
        ) != null
    }
    suspend fun latestReminder(sessionId: Long): AppMonitorEvent? = monitorDao.getLatestReminder(sessionId)
    suspend fun countReminders(sessionId: Long): Int = monitorDao.countReminders(sessionId)
    suspend fun countEventsOfType(type: String, from: Long, to: Long): Int =
        monitorDao.countEventsOfType(type, from, to)

    fun observeEvents(from: Long, to: Long): Flow<List<AppMonitorEvent>> = monitorDao.observeEvents(from, to)
    suspend fun eventsOfDay(): List<AppMonitorEvent> =
        monitorDao.eventsBetween(DateUtils.dayStart(DateUtils.today()), DateUtils.dayEnd(DateUtils.today()))

    suspend fun learningApps(): List<AppInfo> = monitorDao.getLearningApps()

    /** 取一条启用的激励文案（按类别优先，随机） */
    suspend fun randomMotivation(category: String = "温和鼓励"): String {
        val all = statsDao.getEnabledMotivations()
        if (all.isEmpty()) return "已经看得够久了，起来活动一下吧。"
        val preferred = all.filter { it.category == category }.ifEmpty { all }
        return preferred.random().content
    }

    /** 首次启动预置激励文案 */
    suspend fun seedMotivationsIfNeeded() {
        if (statsDao.getEnabledMotivations().isNotEmpty()) return
        listOf(
            "已经看得够久了，起来活动一下吧。",
            "每一次放下，都是对注意力的一次投票。",
            "清醒地度过今天，从现在这一刻开始。",
            "你的目标还在等你，先回到正轨吧。",
            "休息一下眼睛，深呼吸三次。"
        ).forEach { statsDao.upsertMotivation(
            com.zhixing.app.core.model.MotivationText(content = it, category = "温和鼓励")
        ) }
    }

    // ---------- 统计 ----------

    fun observeTodayStats(): Flow<DailyStatistics?> = statsDao.observeStats(DateUtils.today())

    fun observeStatsRange(from: String, to: String): Flow<List<DailyStatistics>> =
        statsDao.observeStatsRange(from, to)

    suspend fun writeTodayStats(stats: DailyStatistics) = statsDao.upsertStats(stats)

    suspend fun saveReview(review: DailyReview): Long = statsDao.upsertReview(review)

    fun observeRecentReviews(limit: Int = 30): Flow<List<DailyReview>> =
        statsDao.observeRecentReviews(limit)

    suspend fun reviewOf(date: String): DailyReview? = statsDao.getReview(date)

    fun observeRecentRewards(limit: Int = 30): Flow<List<RewardRecord>> =
        statsDao.observeRecentRewards(limit)

    suspend fun totalPoints(): Int = statsDao.totalPoints()

    suspend fun awardReward(type: String, sourceId: Long, points: Int, title: String): Boolean {
        if (statsDao.countReward(type, sourceId) > 0) return false
        statsDao.insertReward(RewardRecord(rewardType = type, sourceId = sourceId, points = points, title = title))
        return true
    }

    /** 今日专注分钟（来自任务计时记录，不含应用监控会话） */
    suspend fun todayFocusMinutes(): Long {
        val from = DateUtils.dayStart(DateUtils.today())
        val to = DateUtils.dayEnd(DateUtils.today())
        return statsDao.sumFocusMinutes(from, to).toLong()
    }

    /**
     * 连续打卡天数：当天有完成任务或写过复盘即算打卡；
     * 今天还没行动时不断掉昨天以前的连续记录（从昨天往前数）。
     */
    suspend fun currentStreak(): Int {
        var streak = 0
        for (offset in 0..365) {
            val date = DateUtils.daysAgo(offset)
            val plan = planDao.getPlan(date)
            val doneTasks = if (plan != null) planDao.countCompletedTasks(plan.id) else 0
            val reviewed = statsDao.getReview(date) != null
            val active = doneTasks > 0 || reviewed
            if (active) {
                streak++
            } else if (offset > 0) {
                break
            }
        }
        return streak
    }

    /** 供首页展示：学习 = 主动专注 + 学习类应用会话；娱乐 = 娱乐/游戏类应用会话。
     * 数据来自真实监控落库的 app_usage_session（单位秒）。
     */
    suspend fun todayCategorySeconds(): Map<String, Long> {
        val from = DateUtils.dayStart(DateUtils.today())
        val to = DateUtils.dayEnd(DateUtils.today())
        val focusSec = statsDao.sumFocusMinutes(from, to) * 60L
        val byCategory = monitorDao.categorySeconds(DateUtils.today())
        val studySec = focusSec + (byCategory["学习"] ?: 0L)
        val entertainSec = (byCategory["娱乐"] ?: 0L) + (byCategory["游戏"] ?: 0L)
        return mapOf("学习" to studySec, "娱乐" to entertainSec)
    }

    // ---------- 统计 / 成长聚合 ----------

    /** 今日应用使用排行（真实会话聚合） */
    suspend fun todayAppRank() = monitorDao.appUsageRank(DateUtils.today())

    /** 今日各分类时长（真实会话聚合，秒） */
    suspend fun todayCategoryDurations() = monitorDao.categoryDuration(DateUtils.today())

    /** 今日干预行为统计：提醒/延后/放下/转学习次数 */
    suspend fun todayEventCounts(): Map<String, Int> =
        monitorDao.countEventsByType(DateUtils.dayStart(DateUtils.today()), DateUtils.dayEnd(DateUtils.today()))

    /**
     * 今日时间账本：不再只统计手机应用，而是把「今天已经过去的时间」完整拆开——
     * 睡眠（作息页的睡觉/起床记录，含昨晚跨到今天凌晨的部分）
     * + 各分类应用使用 + 专注计时 + 闲置（清醒但没在用手机的线下时间）。
     * 合计 = 今天 00:00 到现在，闲置为扣除各项后的剩余（不会为负）。
     */
    suspend fun todayTimeLedger(now: Long = System.currentTimeMillis()): TimeLedger {
        val date = DateUtils.today()
        val from = DateUtils.dayStart(date)
        val dayEnd = DateUtils.dayEnd(date)
        val elapsed = ((now - from) / 1000L).coerceIn(0L, 86_400L)
        val categories = monitorDao.categoryDuration(date)
        val appSeconds = categories.sumOf { it.seconds }
        val focusSeconds = statsDao.sumFocusMinutes(from, dayEnd) * 60L
        val nowEnd = now.coerceAtMost(dayEnd)
        val sleepSeconds = sleepDao.sessionsOverlapping(from, nowEnd).sumOf { s ->
            val end = when {
                s.status == "已完成" && s.actualWake > 0L -> s.actualWake
                s.status == "进行中" -> now
                else -> 0L
            }
            if (end <= s.actualBedtime) 0L
            else ((minOf(end, dayEnd) - maxOf(s.actualBedtime, from)) / 1000L).coerceAtLeast(0L)
        }
        val idleSeconds = (elapsed - appSeconds - focusSeconds - sleepSeconds).coerceAtLeast(0L)
        return TimeLedger(
            elapsedSeconds = elapsed,
            sleepSeconds = sleepSeconds,
            focusSeconds = focusSeconds,
            appSeconds = appSeconds,
            idleSeconds = idleSeconds,
            categories = categories
        )
    }

    /** 近 N 日学习/娱乐时长与任务完成率趋势（按日期升序） */
    suspend fun recentTrend(days: Int): List<DayTrend> {
        val result = mutableListOf<DayTrend>()
        for (offset in days - 1 downTo 0) {
            val date = DateUtils.daysAgo(offset)
            val cat = monitorDao.categoryDuration(date).associate { it.category to it.seconds }
            val focusSec = statsDao.sumFocusMinutes(DateUtils.dayStart(date), DateUtils.dayEnd(date)) * 60L
            val studyMin = (focusSec + (cat["学习"] ?: 0L)) / 60
            val entertainMin = ((cat["娱乐"] ?: 0L) + (cat["游戏"] ?: 0L)) / 60
            val plan = planDao.getPlan(date)
            val rate = if (plan != null && planDao.countValidTasks(plan.id) > 0) {
                planDao.countCompletedTasks(plan.id).toFloat() / planDao.countValidTasks(plan.id)
            } else 0f
            result.add(DayTrend(date, studyMin, entertainMin, rate))
        }
        return result
    }

    /** 动态成就：基于真实累计数据计算，达成状态随行为更新 */
    suspend fun achievements(): List<Achievement> {
        val completed = statsDao.totalCompletedTasks()
        val focusMin = statsDao.totalFocusMinutes()
        val reviews = statsDao.totalReviews()
        val points = statsDao.totalPoints()
        val giveUps = monitorDao.totalGiveUps()
        val switches = monitorDao.totalSwitchLearning()
        return listOf(
            // 进度数字封顶到目标值，避免出现「2 / 1 个任务」这种看起来像出错的文案
            Achievement("first_task", "启程", "完成第一个任务", "🌱", completed >= 1, "${completed.coerceAtMost(1)} / 1 个任务"),
            Achievement("task_10", "行动派", "累计完成 10 个任务", "⚡", completed >= 10, "${completed.coerceAtMost(10)} / 10 个任务"),
            Achievement("focus_60", "专注者", "累计专注 60 分钟", "🎯", focusMin >= 60, "${focusMin.coerceAtMost(60)} / 60 分钟"),
            Achievement("review_3", "反思者", "累计复盘 3 天", "📝", reviews >= 3, "${reviews.coerceAtMost(3)} / 3 天"),
            Achievement("points_100", "积累者", "累计获得 100 积分", "⭐", points >= 100, "${points.coerceAtMost(100)} / 100 积分"),
            Achievement("giveup_5", "清醒者", "主动放下手机 5 次", "💪", giveUps >= 5, "${giveUps.coerceAtMost(5)} / 5 次"),
            Achievement("switch_3", "转向者", "从娱乐转向学习 3 次", "📚", switches >= 3, "${switches.coerceAtMost(3)} / 3 次")
        )
    }

    /** 成长总览：积分、流水、复盘、成就一把取齐 */
    suspend fun growthSnapshot(): GrowthSnapshot = GrowthSnapshot(
        points = statsDao.totalPoints(),
        completedTasks = statsDao.totalCompletedTasks(),
        focusMinutes = statsDao.totalFocusMinutes(),
        reviewCount = statsDao.totalReviews(),
        achievements = achievements()
    )

    // ---------- 作息闹钟与睡眠锁（阶段六） ----------

    fun observeSleepConfig(): Flow<SleepAlarmConfig?> = sleepDao.observeConfig()

    fun observeRecentSleepSessions(limit: Int = 20): Flow<List<SleepSession>> =
        sleepDao.observeRecent(limit)

    suspend fun activeSession(): SleepSession? = sleepDao.activeSession()

    /** 读取配置；首次使用时落一条默认行。 */
    suspend fun ensureSleepConfig(): SleepAlarmConfig {
        val existing = sleepDao.config()
        if (existing != null) return existing
        val now = System.currentTimeMillis()
        val fresh = SleepAlarmConfig(
            effectiveWakeAt = nextOccurrence(7, 0, now),
            effectiveSleepAt = nextOccurrence(23, 0, now),
            updatedAt = now
        )
        sleepDao.saveConfig(fresh)
        return fresh
    }

    suspend fun saveSleepConfig(config: SleepAlarmConfig): SleepAlarmConfig {
        val now = System.currentTimeMillis()
        val normalized = config.copy(
            wakeHour = config.wakeHour.coerceIn(0, 23),
            wakeMinute = config.wakeMinute.coerceIn(0, 59),
            sleepHour = config.sleepHour.coerceIn(0, 23),
            sleepMinute = config.sleepMinute.coerceIn(0, 59),
            snoozeMinutes = config.snoozeMinutes.coerceIn(1, 120),
            maxWakeSnoozes = config.maxWakeSnoozes.coerceIn(1, 10),
            maxSleepSnoozes = config.maxSleepSnoozes.coerceIn(1, 10),
            // 改时间后重新排程；延后计数与锁定状态保留
            effectiveWakeAt = nextOccurrence(config.wakeHour.coerceIn(0, 23), config.wakeMinute.coerceIn(0, 59), now),
            effectiveSleepAt = nextOccurrence(config.sleepHour.coerceIn(0, 23), config.sleepMinute.coerceIn(0, 59), now),
            wakeSnoozeCount = 0,
            bedSnoozeCount = 0,
            updatedAt = now
        )
        sleepDao.saveConfig(normalized)
        return normalized
    }

    /** 下一次 hour:minute 的时刻；若今天已过则顺延到明天。 */
    fun nextOccurrence(hour: Int, minute: Int, from: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = from
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= from) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    /** 延后起床闹钟：顺延生效时间并累计次数，超过阈值由调用方弹警告。 */
    suspend fun snoozeWake(now: Long = System.currentTimeMillis()): SleepAlarmConfig {
        val c = ensureSleepConfig()
        val updated = c.copy(
            effectiveWakeAt = maxOf(now + 60_000L, c.effectiveWakeAt + c.snoozeMinutes * 60_000L),
            wakeSnoozeCount = c.wakeSnoozeCount + 1,
            updatedAt = now
        )
        sleepDao.saveConfig(updated)
        sleepDao.activeSession()?.let {
            sleepDao.updateSession(it.copy(wakeSnoozeCount = updated.wakeSnoozeCount, warningIssued = true))
        }
        return updated
    }

    /** 延后睡觉闹钟：顺延生效时间并累计次数。 */
    suspend fun snoozeSleep(now: Long = System.currentTimeMillis()): SleepAlarmConfig {
        val c = ensureSleepConfig()
        val updated = c.copy(
            effectiveSleepAt = maxOf(now + 60_000L, c.effectiveSleepAt + c.snoozeMinutes * 60_000L),
            bedSnoozeCount = c.bedSnoozeCount + 1,
            updatedAt = now
        )
        sleepDao.saveConfig(updated)
        sleepDao.activeSession()?.let {
            sleepDao.updateSession(it.copy(bedSnoozeCount = updated.bedSnoozeCount, warningIssued = true))
        }
        return updated
    }

    /** 确认入睡：开启新的一夜会话并按配置决定是否进入睡眠锁。 */
    suspend fun confirmSleep(now: Long = System.currentTimeMillis()): SleepSession {
        val c = ensureSleepConfig()
        sleepDao.activeSession()?.let {
            sleepDao.updateSession(it.copy(status = "未完成"))
        }
        val wakeAt = if (c.effectiveWakeAt > now) c.effectiveWakeAt else nextOccurrence(c.wakeHour, c.wakeMinute, now)
        val session = SleepSession(
            sleepDate = DateUtils.dateOf(wakeAt),
            scheduledBedtime = c.effectiveSleepAt,
            actualBedtime = now,
            bedSnoozeCount = c.bedSnoozeCount,
            scheduledWake = wakeAt,
            status = "进行中"
        )
        val id = sleepDao.insertSession(session)
        sleepDao.saveConfig(c.copy(
            activeSessionId = id,
            effectiveWakeAt = wakeAt,
            locked = c.lockEnabled,
            updatedAt = now
        ))
        return session.copy(id = id)
    }

    /** 确认起床：闭合会话、解除锁定、重置闹钟到下一轮。 */
    suspend fun confirmWake(now: Long = System.currentTimeMillis()): SleepSession? {
        val c = ensureSleepConfig()
        val session = sleepDao.session(c.activeSessionId) ?: sleepDao.activeSession()
        val finished = session?.copy(
            actualWake = now,
            wakeSnoozeCount = c.wakeSnoozeCount,
            warningIssued = c.wakeSnoozeCount >= c.maxWakeSnoozes || c.bedSnoozeCount >= c.maxSleepSnoozes,
            status = "已完成"
        )
        if (finished != null) sleepDao.updateSession(finished)
        sleepDao.saveConfig(c.copy(
            locked = false,
            activeSessionId = 0L,
            effectiveWakeAt = nextOccurrence(c.wakeHour, c.wakeMinute, now + 1),
            effectiveSleepAt = nextOccurrence(c.sleepHour, c.sleepMinute, now + 1),
            wakeSnoozeCount = 0,
            bedSnoozeCount = 0,
            updatedAt = now
        ))
        // 规律作息同样给予成长积分（每夜一次，按会话 ID 幂等）
        if (finished != null) awardReward("规律作息", finished.id, 5, "按闹钟起床，完成作息闭环")
        return finished
    }

    suspend fun setSleepLocked(locked: Boolean) {
        val c = ensureSleepConfig()
        sleepDao.saveConfig(c.copy(locked = locked, updatedAt = System.currentTimeMillis()))
    }

    /** 测试闹钟：把生效时间改为指定时刻，保证接收端不会把它判为过期闹钟。 */
    suspend fun setEffectiveAlarm(type: String, atMillis: Long): SleepAlarmConfig {
        val c = ensureSleepConfig()
        // 保留延后次数，便于连续触发验证「延后 N 次后警告」的完整链路
        val updated = if (type == "WAKE") {
            c.copy(effectiveWakeAt = atMillis)
        } else {
            c.copy(effectiveSleepAt = atMillis)
        }
        sleepDao.saveConfig(updated.copy(updatedAt = System.currentTimeMillis()))
        return updated
    }
}

data class GrowthSnapshot(
    val points: Int,
    val completedTasks: Int,
    val focusMinutes: Int,
    val reviewCount: Int,
    val achievements: List<Achievement>
)

data class TaskProgress(
    val taskRate: Float,
    val timeRate: Float,
    val doneTasks: Int,
    val totalTasks: Int
)
