package com.zhixing.app.core.common

/**
 * 应用分类规则：把包名映射到产品口径的分类。
 * 用于「娱乐时间」「学习时间」统计与后续行为干预规则。
 * 规则可用 Repository 写入 app_info 覆盖；这里提供默认值与关键词兜底。
 */
object AppCategorizer {

    // 常见应用精确匹配（中国用户高频场景）
    private val EXACT = mapOf(
        // 娱乐 / 短视频
        "com.ss.android.ugc.aweme" to "娱乐",
        "com.ss.android.ugc.aweme.lite" to "娱乐",
        "com.smile.gifmaker" to "娱乐",
        "com.kuaishou.nebula" to "娱乐",
        "tv.danmaku.bili" to "娱乐",
        "com.tencent.qqlive" to "娱乐",
        "com.youku.phone" to "娱乐",
        "com.google.android.youtube" to "娱乐",
        "com.qiyi.video" to "娱乐",
        "com.sohu.sohuvideo" to "娱乐",
        "com.baidu.video" to "娱乐",
        // 游戏
        "com.tencent.tmgp.sgame" to "游戏",
        "com.tencent.tmgp.pubgmhd" to "游戏",
        "com.miHoYo.Yuanshen" to "游戏",
        "com.netease.ma36u" to "游戏",
        // 社交
        "com.tencent.mm" to "社交",
        "com.tencent.mobileqq" to "社交",
        "com.sina.weibo" to "社交",
        // 学习 / 工具
        "com.zhihu.android" to "学习",
        "com.duolingo" to "学习",
        "com.ankidroid" to "学习",
        "com.microsoft.office.outlook" to "工作"
    )

    // 关键词兜底：包名含这些片段时归类
    private val KEYWORDS = listOf(
        "douyin" to "娱乐", "aweme" to "娱乐", "gifmaker" to "娱乐", "kuaishou" to "娱乐",
        "bili" to "娱乐", "qqlive" to "娱乐", "video" to "娱乐", "live" to "娱乐",
        "youtube" to "娱乐",
        "tmgp" to "游戏", "game" to "游戏", "mihoyo" to "游戏",
        "weixin" to "社交", "wechat" to "社交", "mobileqq" to "社交", "weibo" to "社交",
        "reader" to "学习", "book" to "学习", "dict" to "学习", "learn" to "学习",
        "office" to "工作", "wps" to "工作", "mail" to "工作"
    )

    /** 返回应用分类，未命中则为「其他」 */
    fun categoryOf(packageName: String): String {
        EXACT[packageName]?.let { return it }
        val lower = packageName.lowercase()
        KEYWORDS.firstOrNull { (kw, _) -> lower.contains(kw) }?.let { return it.second }
        return "其他"
    }

    /** 是否属于需要主动干预的「娱乐/游戏」类 */
    fun isInterventionCategory(category: String): Boolean =
        category == "娱乐" || category == "游戏"
}
