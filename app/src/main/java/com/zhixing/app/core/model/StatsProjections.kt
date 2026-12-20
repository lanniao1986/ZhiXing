package com.zhixing.app.core.model

import androidx.room.ColumnInfo
import androidx.room.Embedded

/** 统计聚合投影：跨表查询的只读结果，不落库。 */

/** 任务 + 所属计划日期（周视图 / 沿用上周用） */
data class DatedTask(
    @ColumnInfo(name = "plan_date") val planDate: String,
    @Embedded val task: DailyTask
)

/**
 * 今日时间账本（单位：秒）：把「不玩手机的时间」与「睡眠」也算进来，
 * 让统计不再只围绕手机使用，而是覆盖今天已经过去的整段时间。
 * 合计（睡眠 + 应用 + 专注 + 闲置）= 今日 00:00 到现在的已过时间。
 */
data class TimeLedger(
    val elapsedSeconds: Long = 0L,
    val sleepSeconds: Long = 0L,
    val focusSeconds: Long = 0L,
    val appSeconds: Long = 0L,
    val idleSeconds: Long = 0L,
    val categories: List<CategoryDuration> = emptyList()
)

/** 某日某应用使用排行（app_info JOIN app_usage_session） */
data class AppUsageRank(
    val appId: Long,
    val appName: String,
    val category: String,
    val seconds: Long,
    val sessions: Int
)

/** 某日某分类时长 */
data class CategoryDuration(val category: String, val seconds: Long)

/** 单日汇总趋势点（用于近 N 日折线/柱状） */
data class DayTrend(
    val date: String,
    val studyMinutes: Long,
    val entertainmentMinutes: Long,
    val taskRate: Float
)

/** 成就定义与达成状态（动态计算，不落库） */
data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val icon: String,
    val unlocked: Boolean,
    val progress: String
)
