package com.zhixing.app.monitor

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 行为守护的可选偏好设置：
 * 学习目标应用（默认不设置，点「去学习」时回到知行的今日计划页）。
 */
@Singleton
class GuardPreferences @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 用户选定的学习目标应用包名；未设置返回 null */
    val learningTargetPackage: String?
        get() = prefs.getString(KEY_LEARNING_PACKAGE, null)?.takeIf { it.isNotBlank() }

    /** 学习目标应用名称（展示用）；未设置返回空串 */
    val learningTargetLabel: String
        get() = prefs.getString(KEY_LEARNING_LABEL, "") ?: ""

    fun setLearningTarget(packageName: String?, label: String) {
        prefs.edit().apply {
            if (packageName.isNullOrBlank()) {
                remove(KEY_LEARNING_PACKAGE)
                remove(KEY_LEARNING_LABEL)
            } else {
                putString(KEY_LEARNING_PACKAGE, packageName)
                putString(KEY_LEARNING_LABEL, label)
            }
        }.apply()
    }

    companion object {
        private const val PREFS = "zhixing_guard_prefs"
        private const val KEY_LEARNING_PACKAGE = "learning_target_package"
        private const val KEY_LEARNING_LABEL = "learning_target_label"
    }
}
