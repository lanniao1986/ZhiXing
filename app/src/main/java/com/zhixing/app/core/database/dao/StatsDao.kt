package com.zhixing.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zhixing.app.core.model.DailyReview
import com.zhixing.app.core.model.DailyStatistics
import com.zhixing.app.core.model.FocusSession
import com.zhixing.app.core.model.MotivationText
import com.zhixing.app.core.model.RewardRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface StatsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStats(stats: DailyStatistics)

    @Query("SELECT * FROM daily_statistics WHERE stat_date = :date LIMIT 1")
    fun observeStats(date: String): Flow<DailyStatistics?>

    @Query("SELECT * FROM daily_statistics WHERE stat_date BETWEEN :from AND :to ORDER BY stat_date ASC")
    fun observeStatsRange(from: String, to: String): Flow<List<DailyStatistics>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReview(review: DailyReview): Long

    @Query("SELECT * FROM daily_review WHERE plan_date = :date LIMIT 1")
    suspend fun getReview(date: String): DailyReview?

    @Query("SELECT * FROM daily_review ORDER BY plan_date DESC LIMIT :limit")
    fun observeRecentReviews(limit: Int): Flow<List<DailyReview>>

    @Insert
    suspend fun insertFocus(session: FocusSession): Long

    @Query("SELECT * FROM focus_session WHERE start_time >= :from AND start_time <= :to ORDER BY start_time DESC")
    fun observeFocusSessions(from: Long, to: Long): Flow<List<FocusSession>>

    /** 有效学习：主动专注完成时长（分钟） */
    @Query("SELECT COALESCE(SUM(actual_minutes),0) FROM focus_session WHERE status = '完成' AND start_time >= :from AND start_time <= :to")
    suspend fun sumFocusMinutes(from: Long, to: Long): Int

    @Insert
    suspend fun insertReward(reward: RewardRecord): Long

    /** 同一来源不重复领取积分 */
    @Query("SELECT COUNT(*) FROM reward_record WHERE reward_type = :type AND source_id = :sourceId")
    suspend fun countReward(type: String, sourceId: Long): Int

    @Query("SELECT COALESCE(SUM(points),0) FROM reward_record")
    suspend fun totalPoints(): Int

    @Query("SELECT * FROM reward_record ORDER BY created_at DESC LIMIT :limit")
    fun observeRecentRewards(limit: Int): Flow<List<RewardRecord>>

    @Query("SELECT * FROM motivation_text WHERE is_enabled = 1")
    suspend fun getEnabledMotivations(): List<MotivationText>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMotivation(text: MotivationText): Long

    /** 全时段累计完成任务数（成就用） */
    @Query("SELECT COUNT(*) FROM daily_task WHERE completion_status = '完成'")
    suspend fun totalCompletedTasks(): Int

    /** 全时段累计专注分钟（成就用） */
    @Query("SELECT COALESCE(SUM(actual_minutes),0) FROM focus_session WHERE status = '完成'")
    suspend fun totalFocusMinutes(): Int

    /** 累计复盘天数（成就用） */
    @Query("SELECT COUNT(*) FROM daily_review")
    suspend fun totalReviews(): Int

    @Query("SELECT * FROM daily_statistics WHERE stat_date BETWEEN :from AND :to ORDER BY stat_date ASC")
    suspend fun statsRange(from: String, to: String): List<DailyStatistics>
}
