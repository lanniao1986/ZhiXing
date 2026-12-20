package com.zhixing.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.zhixing.app.core.model.SleepAlarmConfig
import com.zhixing.app.core.model.SleepSession
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepDao {

    @Query("SELECT * FROM sleep_alarm_config WHERE id = 1")
    fun observeConfig(): Flow<SleepAlarmConfig?>

    @Query("SELECT * FROM sleep_alarm_config WHERE id = 1")
    suspend fun config(): SleepAlarmConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveConfig(config: SleepAlarmConfig)

    @Query("SELECT * FROM sleep_session WHERE sleep_date = :date ORDER BY id DESC LIMIT 1")
    suspend fun sessionOfDate(date: String): SleepSession?

    @Query("SELECT * FROM sleep_session WHERE id = :id")
    suspend fun session(id: Long): SleepSession?

    @Query("SELECT * FROM sleep_session WHERE status = '进行中' ORDER BY id DESC LIMIT 1")
    suspend fun activeSession(): SleepSession?

    /** 与 [from, to] 有交集的睡眠会话（用于把睡眠时间计入统计账本） */
    @Query("""
        SELECT * FROM sleep_session
        WHERE actual_bedtime > 0 AND actual_bedtime < :to
          AND (status = '进行中' OR (status = '已完成' AND actual_wake > :from))
    """)
    suspend fun sessionsOverlapping(from: Long, to: Long): List<SleepSession>

    @Query("SELECT * FROM sleep_session ORDER BY id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SleepSession>>

    @Insert
    suspend fun insertSession(session: SleepSession): Long

    @Update
    suspend fun updateSession(session: SleepSession)
}
