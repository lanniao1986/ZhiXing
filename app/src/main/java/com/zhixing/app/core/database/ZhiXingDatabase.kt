package com.zhixing.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zhixing.app.core.database.dao.MonitorDao
import com.zhixing.app.core.database.dao.PlanDao
import com.zhixing.app.core.database.dao.SleepDao
import com.zhixing.app.core.database.dao.StatsDao
import com.zhixing.app.core.model.AppInfo
import com.zhixing.app.core.model.AppMonitorEvent
import com.zhixing.app.core.model.AppMonitorRule
import com.zhixing.app.core.model.AppUsageSession
import com.zhixing.app.core.model.DailyPlan
import com.zhixing.app.core.model.DailyReview
import com.zhixing.app.core.model.DailyStatistics
import com.zhixing.app.core.model.DailyTask
import com.zhixing.app.core.model.FocusSession
import com.zhixing.app.core.model.Goal
import com.zhixing.app.core.model.MotivationText
import com.zhixing.app.core.model.RewardRecord
import com.zhixing.app.core.model.SleepAlarmConfig
import com.zhixing.app.core.model.SleepSession
import com.zhixing.app.core.model.TaskTimeLog

/**
 * 本地优先数据库。v1：13 张表；v2：新增作息闹钟配置与睡眠会话。
 * 新增表通过 Migration 处理，不改动/不丢失既有用户数据。
 */
@Database(
    entities = [
        AppInfo::class,
        AppMonitorRule::class,
        AppUsageSession::class,
        AppMonitorEvent::class,
        Goal::class,
        DailyPlan::class,
        DailyTask::class,
        TaskTimeLog::class,
        FocusSession::class,
        MotivationText::class,
        DailyReview::class,
        RewardRecord::class,
        DailyStatistics::class,
        SleepAlarmConfig::class,
        SleepSession::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ZhiXingDatabase : RoomDatabase() {
    abstract fun planDao(): PlanDao
    abstract fun monitorDao(): MonitorDao
    abstract fun statsDao(): StatsDao
    abstract fun sleepDao(): SleepDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sleep_alarm_config` (
                        `id` INTEGER NOT NULL,
                        `wake_hour` INTEGER NOT NULL,
                        `wake_minute` INTEGER NOT NULL,
                        `sleep_hour` INTEGER NOT NULL,
                        `sleep_minute` INTEGER NOT NULL,
                        `snooze_minutes` INTEGER NOT NULL,
                        `max_wake_snoozes` INTEGER NOT NULL,
                        `max_sleep_snoozes` INTEGER NOT NULL,
                        `alarms_enabled` INTEGER NOT NULL,
                        `lock_enabled` INTEGER NOT NULL,
                        `effective_wake_at` INTEGER NOT NULL,
                        `effective_sleep_at` INTEGER NOT NULL,
                        `locked` INTEGER NOT NULL,
                        `active_session_id` INTEGER NOT NULL,
                        `wake_snooze_count` INTEGER NOT NULL,
                        `bed_snooze_count` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sleep_session` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sleep_date` TEXT NOT NULL,
                        `scheduled_bedtime` INTEGER NOT NULL,
                        `actual_bedtime` INTEGER NOT NULL,
                        `bed_snooze_count` INTEGER NOT NULL,
                        `scheduled_wake` INTEGER NOT NULL,
                        `actual_wake` INTEGER NOT NULL,
                        `wake_snooze_count` INTEGER NOT NULL,
                        `warning_issued` INTEGER NOT NULL,
                        `status` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sleep_session_sleep_date` ON `sleep_session` (`sleep_date`)"
                )
            }
        }
    }
}
