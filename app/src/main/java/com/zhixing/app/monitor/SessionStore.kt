package com.zhixing.app.monitor

import android.content.Context

/**
 * 监控游标状态落盘：服务被杀、设备重启后仍能恢复上次处理位置与当前会话。
 * 会话本身写入 Room 的 app_usage_session；这里只存「进度游标」类状态。
 */
class SessionStore(context: Context) {
    private val sp = context.getSharedPreferences("zhixing_monitor_prefs", Context.MODE_PRIVATE)

    var lastPollMs: Long
        get() = sp.getLong("last_poll_ms", 0L)
        set(value) { sp.edit().putLong("last_poll_ms", value).commit() }

    var lastEventTime: Long
        get() = sp.getLong("last_event_time", 0L)
        set(value) { sp.edit().putLong("last_event_time", value).commit() }

    var currentPackage: String?
        get() = sp.getString("current_package", null)
        set(value) { sp.edit().putString("current_package", value).commit() }

    var sessionStartMs: Long
        get() = sp.getLong("session_start_ms", 0L)
        set(value) { sp.edit().putLong("session_start_ms", value).commit() }

    var screenOn: Boolean
        get() = sp.getBoolean("screen_on", true)
        set(value) { sp.edit().putBoolean("screen_on", value).commit() }
}
