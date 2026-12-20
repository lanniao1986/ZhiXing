package com.zhixing.app.core.database.dao

import androidx.room.Dao
import androidx.room.MapColumn
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.zhixing.app.core.model.AppInfo
import com.zhixing.app.core.model.AppMonitorEvent
import com.zhixing.app.core.model.AppMonitorRule
import com.zhixing.app.core.model.AppUsageSession
import kotlinx.coroutines.flow.Flow

@Dao
interface MonitorDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApp(app: AppInfo): Long

    @Query("SELECT * FROM app_info ORDER BY app_name ASC")
    fun observeApps(): Flow<List<AppInfo>>

    @Query("SELECT * FROM app_info WHERE is_monitored = 1 AND is_enabled = 1")
    suspend fun getMonitoredApps(): List<AppInfo>

    @Query("SELECT * FROM app_info WHERE package_name = :pkg LIMIT 1")
    suspend fun getAppByPackage(pkg: String): AppInfo?

    @Query("SELECT * FROM app_info WHERE id = :appId LIMIT 1")
    suspend fun getAppById(appId: Long): AppInfo?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppMonitorRule): Long

    @Query("SELECT * FROM app_monitor_rule WHERE app_id = :appId LIMIT 1")
    suspend fun getRule(appId: Long): AppMonitorRule?

    /** 移除某应用的干预规则（用户取消提醒时调用） */
    @Query("DELETE FROM app_monitor_rule WHERE app_id = :appId")
    suspend fun deleteRule(appId: Long)

    @Insert
    suspend fun insertSession(session: AppUsageSession): Long

    @Update
    suspend fun updateSession(session: AppUsageSession)

    @Query("SELECT * FROM app_usage_session WHERE session_date = :date ORDER BY start_time DESC")
    fun observeSessions(date: String): Flow<List<AppUsageSession>>

    /** 当日某应用累计使用秒数 */
    @Query("SELECT COALESCE(SUM(duration_seconds),0) FROM app_usage_session WHERE app_id = :appId AND session_date = :date AND is_valid = 1")
    suspend fun sumDuration(appId: Long, date: String): Long

    /** 当日按分类汇总使用秒数（join app_info.category），供首页/统计使用 */
    @Query("""
        SELECT a.category AS category, COALESCE(SUM(s.duration_seconds),0) AS total
        FROM app_usage_session s JOIN app_info a ON s.app_id = a.id
        WHERE s.session_date = :date AND s.is_valid = 1
        GROUP BY a.category
    """)
    suspend fun categorySeconds(date: String): Map<
        @MapColumn(columnName = "category") String,
        @MapColumn(columnName = "total") Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvent(event: AppMonitorEvent): Long

    @Update
    suspend fun updateEvent(event: AppMonitorEvent)

    /** 按 ID 查事件 */
    @Query("SELECT * FROM app_monitor_event WHERE id = :eventId LIMIT 1")
    suspend fun getEventById(eventId: Long): AppMonitorEvent?

    /** 查某会话最新一条提醒事件（用于延后/响应关联） */
    @Query("SELECT * FROM app_monitor_event WHERE session_id = :sessionId AND event_type = '提醒' ORDER BY trigger_time DESC LIMIT 1")
    suspend fun getLatestReminder(sessionId: Long): AppMonitorEvent?

    /** 某会话已触发的提醒次数（session_id 使用会话起始时间戳作为逻辑标识） */
    @Query("SELECT COUNT(*) FROM app_monitor_event WHERE session_id = :sessionId AND event_type = '提醒'")
    suspend fun countReminders(sessionId: Long): Int

    /** 当日某类事件的次数（每日上限用） */
    @Query("SELECT COUNT(*) FROM app_monitor_event WHERE event_type = :type AND trigger_time >= :from AND trigger_time <= :to")
    suspend fun countEventsOfType(type: String, from: Long, to: Long): Int

    /** 学习类应用（作为「去学习」跳转目标） */
    @Query("SELECT * FROM app_info WHERE category = '学习' AND is_enabled = 1 ORDER BY id ASC")
    suspend fun getLearningApps(): List<AppInfo>

    /** 幂等查询：服务重启后避免重复触发同一提醒 */
    @Query("SELECT COUNT(*) FROM app_monitor_event WHERE idempotency_key = :key")
    suspend fun countEventByKey(key: String): Int

    @Query("SELECT * FROM app_monitor_event WHERE trigger_time >= :from AND trigger_time <= :to ORDER BY trigger_time DESC")
    fun observeEvents(from: Long, to: Long): Flow<List<AppMonitorEvent>>

    @Query("SELECT * FROM app_monitor_event WHERE trigger_time >= :from AND trigger_time <= :to ORDER BY trigger_time DESC")
    suspend fun eventsBetween(from: Long, to: Long): List<AppMonitorEvent>

    @Query("SELECT event_type, COUNT(*) AS cnt FROM app_monitor_event WHERE trigger_time >= :from AND trigger_time <= :to GROUP BY event_type")
    suspend fun countEventsByType(
        from: Long, to: Long
    ): Map<@MapColumn(columnName = "event_type") String, @MapColumn(columnName = "cnt") Int>

    /** 某日应用使用排行（时长降序） */
    @Query("""
        SELECT a.id AS appId, a.app_name AS appName, a.category AS category,
               SUM(s.duration_seconds) AS seconds, COUNT(*) AS sessions
        FROM app_usage_session s JOIN app_info a ON s.app_id = a.id
        WHERE s.session_date = :date AND s.is_valid = 1
        GROUP BY a.id ORDER BY seconds DESC
    """)
    suspend fun appUsageRank(date: String): List<com.zhixing.app.core.model.AppUsageRank>

    /** 某日各分类时长（含所有类别，供统计分布图） */
    @Query("""
        SELECT a.category AS category, SUM(s.duration_seconds) AS seconds
        FROM app_usage_session s JOIN app_info a ON s.app_id = a.id
        WHERE s.session_date = :date AND s.is_valid = 1
        GROUP BY a.category
    """)
    suspend fun categoryDuration(date: String): List<com.zhixing.app.core.model.CategoryDuration>

    /** 全时段主动「放下」次数（成就用） */
    @Query("SELECT COUNT(*) FROM app_monitor_event WHERE event_type = '放下'")
    suspend fun totalGiveUps(): Int

    /** 全时段「转学习」次数（成就用） */
    @Query("SELECT COUNT(*) FROM app_monitor_event WHERE event_type = '转学习'")
    suspend fun totalSwitchLearning(): Int
}
