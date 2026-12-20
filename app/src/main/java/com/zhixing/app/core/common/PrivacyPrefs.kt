package com.zhixing.app.core.common

import android.content.Context

/**
 * 隐私同意状态（阶段十三 · 国内商店合规）。
 *
 * 仅在用户于首启同意页勾选并点击「同意并继续」后写入；未同意前不进入主界面、
 * 不启动守护/睡眠锁/闹钟，也不读取任何使用记录。政策版本升级后需重新同意。
 * 「撤回同意」会清除版本号，主界面回到同意页。
 */
object PrivacyPrefs {

    /** 与《隐私政策》正文一致的版本号；文案有实质变化时 +1 以重新征得同意 */
    const val POLICY_VERSION = 1

    private const val PREFS = "zhixing_privacy"
    private const val KEY_AGREED_VERSION = "agreed_version"
    private const val KEY_AGREED_AT = "agreed_at"

    fun agreedVersion(context: Context): Int =
        prefs(context).getInt(KEY_AGREED_VERSION, 0)

    fun isAgreed(context: Context): Boolean = agreedVersion(context) >= POLICY_VERSION

    fun agreedAt(context: Context): Long = prefs(context).getLong(KEY_AGREED_AT, 0L)

    fun agree(context: Context) {
        prefs(context).edit()
            .putInt(KEY_AGREED_VERSION, POLICY_VERSION)
            .putLong(KEY_AGREED_AT, System.currentTimeMillis())
            .apply()
    }

    /** 撤回同意：回到未同意状态（服务停止、锁定解除由调用方负责） */
    fun revoke(context: Context) {
        prefs(context).edit()
            .remove(KEY_AGREED_VERSION)
            .remove(KEY_AGREED_AT)
            .apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
