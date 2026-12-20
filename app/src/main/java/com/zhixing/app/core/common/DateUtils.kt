package com.zhixing.app.core.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** 统一日期工具：跨午夜统计以 session_date / plan_date（本地 yyyy-MM-dd）为准 */
object DateUtils {
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    fun today(): String = dateFmt.format(System.currentTimeMillis())

    fun dateOf(timestamp: Long): String = dateFmt.format(timestamp)

    fun timeOf(timestamp: Long): String = timeFmt.format(timestamp)

    fun dayStart(date: String): Long = dateFmt.parse(date)?.time ?: 0L

    fun dayEnd(date: String): Long = dayStart(date) + 24L * 60 * 60 * 1000 - 1

    fun formatMinutes(minutes: Long): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) "${h}小时${m}分" else "${m}分钟"
    }

    fun formatSeconds(seconds: Long): String = formatMinutes(seconds / 60)

    /** 返回今天往前 offset 天的日期（offset=0 为今天） */
    fun daysAgo(offset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        return dateFmt.format(cal.time)
    }

    /** 日期平移 days 天（负数为往前） */
    fun shiftDate(date: String, days: Int): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dayStart(date)
            add(Calendar.DAY_OF_MONTH, days)
        }
        return dateOf(cal.timeInMillis)
    }

    /** date 所在周（周一开始）的 7 个日期 */
    fun weekDatesOf(date: String): List<String> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dayStart(date)
            firstDayOfWeek = Calendar.MONDAY
        }
        val diff = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        cal.add(Calendar.DAY_OF_MONTH, -diff)
        return (0..6).map { i ->
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_MONTH, i)
            dateOf(c.timeInMillis)
        }
    }

    /** 星期几的单字中文：一 / 二 / … / 日 */
    fun weekdayShort(dayOfWeek: Int): String = when (dayOfWeek) {
        Calendar.MONDAY -> "一"
        Calendar.TUESDAY -> "二"
        Calendar.WEDNESDAY -> "三"
        Calendar.THURSDAY -> "四"
        Calendar.FRIDAY -> "五"
        Calendar.SATURDAY -> "六"
        else -> "日"
    }

    /** 例如「12月21日 周一」 */
    fun dayLabel(date: String): String {
        val cal = Calendar.getInstance().apply { timeInMillis = dayStart(date) }
        return "${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日 周${weekdayShort(cal.get(Calendar.DAY_OF_WEEK))}"
    }
}
