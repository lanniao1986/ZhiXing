package com.zhixing.app.core.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 作息模块（阶段六）：起床/睡觉闹钟配置 + 每晚睡眠会话。
 *
 * 配置表是单例行（id=1），除用户设定外还承载运行态：
 *  - effective_wake_at / effective_sleep_at：实际生效的下一次响铃时间（延后会顺延）
 *  - locked：睡眠锁是否生效；active_session_id：当前进行中的睡眠会话
 *  - wake_snooze_count / bed_snooze_count：本次闹钟的延后次数，用于警告阈值
 *
 * 会话表每次入睡写一行，起床时闭合，保留历史用于作息复盘。
 */

@Entity(
    tableName = "sleep_alarm_config",
    indices = [Index(value = ["id"], unique = true)]
)
data class SleepAlarmConfig(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "wake_hour") val wakeHour: Int = 7,
    @ColumnInfo(name = "wake_minute") val wakeMinute: Int = 0,
    @ColumnInfo(name = "sleep_hour") val sleepHour: Int = 23,
    @ColumnInfo(name = "sleep_minute") val sleepMinute: Int = 0,
    @ColumnInfo(name = "snooze_minutes") val snoozeMinutes: Int = 5,
    @ColumnInfo(name = "max_wake_snoozes") val maxWakeSnoozes: Int = 3,
    @ColumnInfo(name = "max_sleep_snoozes") val maxSleepSnoozes: Int = 2,
    @ColumnInfo(name = "alarms_enabled") val alarmsEnabled: Boolean = true,
    @ColumnInfo(name = "lock_enabled") val lockEnabled: Boolean = true,
    @ColumnInfo(name = "effective_wake_at") val effectiveWakeAt: Long = 0L,
    @ColumnInfo(name = "effective_sleep_at") val effectiveSleepAt: Long = 0L,
    @ColumnInfo(name = "locked") val locked: Boolean = false,
    @ColumnInfo(name = "active_session_id") val activeSessionId: Long = 0L,
    @ColumnInfo(name = "wake_snooze_count") val wakeSnoozeCount: Int = 0,
    @ColumnInfo(name = "bed_snooze_count") val bedSnoozeCount: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0L
)

@Entity(
    tableName = "sleep_session",
    indices = [Index(value = ["sleep_date"])]
)
data class SleepSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 以起床日期作为这一夜的键，例如 12/20 23:50 入睡、12/21 07:00 起床 => 2026-12-21 */
    @ColumnInfo(name = "sleep_date") val sleepDate: String,
    @ColumnInfo(name = "scheduled_bedtime") val scheduledBedtime: Long = 0L,
    @ColumnInfo(name = "actual_bedtime") val actualBedtime: Long = 0L,
    @ColumnInfo(name = "bed_snooze_count") val bedSnoozeCount: Int = 0,
    @ColumnInfo(name = "scheduled_wake") val scheduledWake: Long = 0L,
    @ColumnInfo(name = "actual_wake") val actualWake: Long = 0L,
    @ColumnInfo(name = "wake_snooze_count") val wakeSnoozeCount: Int = 0,
    @ColumnInfo(name = "warning_issued") val warningIssued: Boolean = false,
    val status: String = "进行中"   // 进行中 / 已完成 / 未完成
)
