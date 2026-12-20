package com.zhixing.app.core.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 知行 V1.0 数据模型 —— 对应方案第三部分「12 张核心业务表」+ 每日统计缓存。
 * 列名统一采用方案文档的蛇形命名（@ColumnInfo），保证 Entity / Index / ForeignKey / DAO SQL 一致。
 * 设计要点：
 *  - 计划时间与真实执行时间分离（daily_task.planned_* vs task_time_log）
 *  - 提醒事件采用流水式追加（app_monitor_event），每次操作新增一行，不覆盖
 *  - 成长积分采用流水（reward_record），不直接修改历史累计值
 *  - 关键查询字段建立索引，保证统计与监控场景的查询效率
 */

/** 表1：应用信息 */
@Entity(
    tableName = "app_info",
    indices = [Index(value = ["package_name"], unique = true)]
)
data class AppInfo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "app_name") val appName: String,
    val category: String = "其他",           // 娱乐/社交/学习/工作/其他
    @ColumnInfo(name = "icon_data") val iconData: ByteArray? = null,
    @ColumnInfo(name = "is_monitored") val isMonitored: Boolean = false,
    @ColumnInfo(name = "is_learning") val isLearning: Boolean = false,
    @ColumnInfo(name = "is_enabled") val isEnabled: Boolean = true
)

/** 表2：应用监控规则（每个应用独立） */
@Entity(
    tableName = "app_monitor_rule",
    indices = [Index(value = ["app_id"], unique = true)],
    foreignKeys = [ForeignKey(
        entity = AppInfo::class,
        parentColumns = ["id"],
        childColumns = ["app_id"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class AppMonitorRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "app_id") val appId: Long,
    @ColumnInfo(name = "first_reminder_minutes") val firstReminderMinutes: Int = 5,
    @ColumnInfo(name = "repeat_interval_minutes") val repeatIntervalMinutes: Int = 10,
    @ColumnInfo(name = "postpone_minutes") val postponeMinutes: Int = 5,
    @ColumnInfo(name = "daily_limit_minutes") val dailyLimitMinutes: Int = 0,
    @ColumnInfo(name = "max_reminders") val maxReminders: Int = 0,
    @ColumnInfo(name = "is_enabled") val isEnabled: Boolean = true,
    @ColumnInfo(name = "reminder_style") val reminderStyle: String = "温和鼓励"
)

/** 表3：应用使用会话（每次前台使用一行） */
@Entity(
    tableName = "app_usage_session",
    indices = [
        Index(value = ["start_time"]),
        Index(value = ["app_id", "session_date"])
    ]
)
data class AppUsageSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "app_id") val appId: Long,
    @ColumnInfo(name = "start_time") val startTime: Long,
    @ColumnInfo(name = "end_time") val endTime: Long = 0,
    @ColumnInfo(name = "duration_seconds") val durationSeconds: Long = 0,
    @ColumnInfo(name = "session_date") val sessionDate: String,
    val source: String = "SERVICE",
    @ColumnInfo(name = "is_valid") val isValid: Boolean = true
)

/** 表4：行为提醒事件（产品最重要的流水表） */
@Entity(
    tableName = "app_monitor_event",
    indices = [
        Index(value = ["trigger_time"]),
        Index(value = ["session_id"])
    ]
)
data class AppMonitorEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "app_id") val appId: Long,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "event_type") val eventType: String,
    @ColumnInfo(name = "trigger_time") val triggerTime: Long,
    @ColumnInfo(name = "postpone_count") val postponeCount: Int = 0,
    @ColumnInfo(name = "postpone_until") val postponeUntil: Long = 0,
    @ColumnInfo(name = "motivation_id") val motivationId: Long = 0,
    @ColumnInfo(name = "action_result") val actionResult: String = "",
    @ColumnInfo(name = "response_time") val responseTime: Long = 0,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String = ""
)

/** 表5：目标（长期/阶段） */
@Entity(tableName = "goal")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: String = "学习",
    @ColumnInfo(name = "start_date") val startDate: String = "",
    @ColumnInfo(name = "end_date") val endDate: String = "",
    @ColumnInfo(name = "target_value") val targetValue: Double = 0.0,
    val unit: String = "分钟",
    val status: String = "进行中"
)

/** 表6：每日计划 */
@Entity(
    tableName = "daily_plan",
    indices = [Index(value = ["plan_date"], unique = true)]
)
data class DailyPlan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "plan_date") val planDate: String,
    val title: String = "",
    @ColumnInfo(name = "daily_target_minutes") val dailyTargetMinutes: Int = 0,
    val status: String = "进行中",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

/** 表7：每日任务 */
@Entity(
    tableName = "daily_task",
    indices = [
        Index(value = ["plan_id"]),
        Index(value = ["plan_id", "planned_start"])
    ],
    foreignKeys = [ForeignKey(
        entity = DailyPlan::class,
        parentColumns = ["id"],
        childColumns = ["plan_id"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class DailyTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "plan_id") val planId: Long,
    @ColumnInfo(name = "goal_id") val goalId: Long = 0,
    val title: String,
    val category: String = "学习",
    val priority: Int = 1,
    @ColumnInfo(name = "planned_start") val plannedStart: Long = 0,
    @ColumnInfo(name = "planned_end") val plannedEnd: Long = 0,
    @ColumnInfo(name = "estimated_minutes") val estimatedMinutes: Int = 0,
    @ColumnInfo(name = "actual_minutes") val actualMinutes: Int = 0,
    @ColumnInfo(name = "completion_status") val completionStatus: String = "待开始",
    @ColumnInfo(name = "completion_note") val completionNote: String = "",
    @ColumnInfo(name = "completed_at") val completedAt: Long = 0
)

/** 表8：任务时间记录（同一任务可多条） */
@Entity(
    tableName = "task_time_log",
    indices = [Index(value = ["task_id"])]
)
data class TaskTimeLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "task_id") val taskId: Long,
    @ColumnInfo(name = "start_time") val startTime: Long,
    @ColumnInfo(name = "end_time") val endTime: Long = 0,
    @ColumnInfo(name = "duration_seconds") val durationSeconds: Long = 0,
    @ColumnInfo(name = "interruption_count") val interruptionCount: Int = 0
)

/** 表9：专注记录 */
@Entity(
    tableName = "focus_session",
    indices = [Index(value = ["task_id"])]
)
data class FocusSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "task_id") val taskId: Long = 0,
    @ColumnInfo(name = "start_time") val startTime: Long,
    @ColumnInfo(name = "end_time") val endTime: Long = 0,
    @ColumnInfo(name = "target_minutes") val targetMinutes: Int = 25,
    @ColumnInfo(name = "actual_minutes") val actualMinutes: Int = 0,
    @ColumnInfo(name = "interruption_count") val interruptionCount: Int = 0,
    val status: String = "进行中"
)

/** 表10：激励文字 */
@Entity(tableName = "motivation_text")
data class MotivationText(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val category: String = "温和鼓励",
    val intensity: Int = 1,
    @ColumnInfo(name = "is_custom") val isCustom: Boolean = false,
    @ColumnInfo(name = "is_enabled") val isEnabled: Boolean = true,
    @ColumnInfo(name = "last_used_at") val lastUsedAt: Long = 0
)

/** 表11：每日复盘 */
@Entity(
    tableName = "daily_review",
    indices = [Index(value = ["plan_date"], unique = true)]
)
data class DailyReview(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "plan_date") val planDate: String,
    val achievement: String = "",
    @ColumnInfo(name = "time_waste") val timeWaste: String = "",
    val improvement: String = "",
    @ColumnInfo(name = "tomorrow_priority") val tomorrowPriority: String = "",
    @ColumnInfo(name = "overall_rating") val overallRating: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

/** 表12：成长奖励流水 */
@Entity(tableName = "reward_record")
data class RewardRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "reward_type") val rewardType: String,
    @ColumnInfo(name = "source_id") val sourceId: Long = 0,
    val points: Int,
    val title: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

/** 补充：每日统计缓存（可重算，原始记录为准） */
@Entity(
    tableName = "daily_statistics",
    indices = [Index(value = ["stat_date"], unique = true)]
)
data class DailyStatistics(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "stat_date") val statDate: String,
    @ColumnInfo(name = "entertainment_seconds") val entertainmentSeconds: Long = 0,
    @ColumnInfo(name = "study_seconds") val studySeconds: Long = 0,
    @ColumnInfo(name = "work_seconds") val workSeconds: Long = 0,
    @ColumnInfo(name = "social_seconds") val socialSeconds: Long = 0,
    @ColumnInfo(name = "reminder_count") val reminderCount: Int = 0,
    @ColumnInfo(name = "postpone_count") val postponeCount: Int = 0,
    @ColumnInfo(name = "exit_count") val exitCount: Int = 0,
    @ColumnInfo(name = "switch_learning_count") val switchLearningCount: Int = 0,
    @ColumnInfo(name = "task_completion_rate") val taskCompletionRate: Float = 0f,
    @ColumnInfo(name = "time_completion_rate") val timeCompletionRate: Float = 0f,
    @ColumnInfo(name = "total_points") val totalPoints: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
