package com.zhixing.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.zhixing.app.core.model.DailyPlan
import com.zhixing.app.core.model.DailyTask
import com.zhixing.app.core.model.DatedTask
import com.zhixing.app.core.model.TaskTimeLog
import com.zhixing.app.core.model.Goal
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: DailyPlan): Long

    @Query("SELECT * FROM daily_plan WHERE plan_date = :date LIMIT 1")
    fun observePlan(date: String): Flow<DailyPlan?>

    @Query("SELECT * FROM daily_plan WHERE plan_date = :date LIMIT 1")
    suspend fun getPlan(date: String): DailyPlan?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: DailyTask): Long

    @Update
    suspend fun updateTask(task: DailyTask)

    @Query("SELECT * FROM daily_task WHERE plan_id = :planId ORDER BY planned_start ASC")
    fun observeTasks(planId: Long): Flow<List<DailyTask>>

    /** 某段日期区间内所有计划的任务（带计划日期），供周视图与「沿用上周」使用（不创建空计划） */
    @Query("""
        SELECT t.*, p.plan_date AS plan_date FROM daily_task t
        JOIN daily_plan p ON t.plan_id = p.id
        WHERE p.plan_date BETWEEN :from AND :to
        ORDER BY p.plan_date ASC, t.planned_start ASC
    """)
    fun observeTasksInRange(from: String, to: String): Flow<List<DatedTask>>

    @Query("""
        SELECT t.*, p.plan_date AS plan_date FROM daily_task t
        JOIN daily_plan p ON t.plan_id = p.id
        WHERE p.plan_date BETWEEN :from AND :to
        ORDER BY p.plan_date ASC, t.planned_start ASC
    """)
    suspend fun tasksInRange(from: String, to: String): List<DatedTask>

    @Query("SELECT * FROM daily_task WHERE id = :taskId")
    suspend fun getTask(taskId: Long): DailyTask?

    @Query("DELETE FROM daily_task WHERE id = :taskId")
    suspend fun deleteTask(taskId: Long)

    @Insert
    suspend fun insertTimeLog(log: TaskTimeLog): Long

    @Query("SELECT * FROM task_time_log WHERE task_id = :taskId ORDER BY start_time ASC")
    fun observeTimeLogs(taskId: Long): Flow<List<TaskTimeLog>>

    /** 未结束的时间记录（end_time = 0），用于「开始任务」与「完成任务」配对 */
    @Query("SELECT * FROM task_time_log WHERE task_id = :taskId AND end_time = 0 ORDER BY start_time DESC LIMIT 1")
    suspend fun getOpenTimeLog(taskId: Long): TaskTimeLog?

    @Query("UPDATE task_time_log SET end_time = :endTime, duration_seconds = :duration WHERE id = :logId")
    suspend fun closeTimeLog(logId: Long, endTime: Long, duration: Long)

    @Query("UPDATE task_time_log SET interruption_count = interruption_count + 1 WHERE id = :logId")
    suspend fun addInterruption(logId: Long)

    /** 实际耗时（秒），来自真实执行的 time log，与预计时长分离 */
    @Query("SELECT COALESCE(SUM(duration_seconds),0) FROM task_time_log WHERE task_id = :taskId")
    suspend fun sumActualSeconds(taskId: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: Goal): Long

    @Query("SELECT * FROM goal WHERE status = '进行中' ORDER BY id DESC")
    fun observeActiveGoals(): Flow<List<Goal>>

    @Query("SELECT * FROM goal ORDER BY id DESC")
    fun observeAllGoals(): Flow<List<Goal>>

    @Query("DELETE FROM goal WHERE id = :goalId")
    suspend fun deleteGoal(goalId: Long)

    /** 任务完成率 = 完成任务数 / 有效计划任务数 */
    @Query("SELECT COUNT(*) FROM daily_task WHERE plan_id = :planId AND completion_status NOT IN ('取消')")
    suspend fun countValidTasks(planId: Long): Int

    @Query("SELECT COUNT(*) FROM daily_task WHERE plan_id = :planId AND completion_status = '完成'")
    suspend fun countCompletedTasks(planId: Long): Int

    /** 时间完成率 = 实际完成任务的预计时长 / 计划总时长 */
    @Query("SELECT COALESCE(SUM(estimated_minutes),0) FROM daily_task WHERE plan_id = :planId AND completion_status NOT IN ('取消')")
    suspend fun sumPlannedMinutes(planId: Long): Int

    @Query("SELECT COALESCE(SUM(estimated_minutes),0) FROM daily_task WHERE plan_id = :planId AND completion_status = '完成'")
    suspend fun sumCompletedPlannedMinutes(planId: Long): Int
}
