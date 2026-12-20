package com.zhixing.app.monitor

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.util.Calendar

/**
 * UsageStatsManager 封装：授权检测、前后台切换事件、当日应用时长（与系统数字健康对照）。
 * 从监控 PoC 迁入正式工程，逻辑保持与真机验证通过的版本一致。
 */
class UsageProbe(private val context: Context) {

    private val usage: UsageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    data class Switch(
        val packageName: String,
        val eventTime: Long,
        val kind: Kind
    ) {
        enum class Kind { FOREGROUND, BACKGROUND }
    }

    companion object {
        fun hasUsagePermission(context: Context): Boolean {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            return try {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(),
                        context.packageName
                    )
                } else {
                    @Suppress("DEPRECATION")
                    appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(),
                        context.packageName
                    )
                }
                mode == AppOpsManager.MODE_ALLOWED
            } catch (e: Exception) {
                false
            }
        }
    }

    /** 读取 [from, to] 区间内的应用切换事件，按时间排序。 */
    fun readSwitches(from: Long, to: Long): List<Switch> {
        val result = mutableListOf<Switch>()
        val events = usage.queryEvents(from, to) ?: return result
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val kind = when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> Switch.Kind.FOREGROUND
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> Switch.Kind.BACKGROUND
                else -> {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                        when (event.eventType) {
                            UsageEvents.Event.MOVE_TO_FOREGROUND -> Switch.Kind.FOREGROUND
                            @Suppress("DEPRECATION")
                            UsageEvents.Event.MOVE_TO_BACKGROUND -> Switch.Kind.BACKGROUND
                            else -> continue
                        }
                    } else {
                        continue
                    }
                }
            }
            val pkg = event.packageName
            if (pkg.isNullOrEmpty()) continue
            result += Switch(pkg, event.timeStamp, kind)
        }
        return result.sortedBy { it.eventTime }
    }

    /** 当日各应用前台时长（毫秒），降序。用于与系统「数字健康」对照。 */
    fun todayTotals(): List<Pair<String, Long>> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val stats = usage.queryUsageStats(
            UsageStatsManager.INTERVAL_BEST,
            cal.timeInMillis,
            System.currentTimeMillis()
        ) ?: return emptyList()
        return stats
            .filter { it.totalTimeInForeground > 0 }
            .groupBy { it.packageName }
            .map { (pkg, list) -> pkg to list.sumOf { it.totalTimeInForeground } }
            .sortedByDescending { it.second }
    }

    fun appLabel(packageName: String): String = try {
        val pm = context.packageManager
        val info = pm.getApplicationInfo(packageName, 0)
        pm.getApplicationLabel(info).toString()
    } catch (e: Exception) {
        packageName
    }
}
