package com.zhixing.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * 全局入口。Hilt 在此生成依赖图，Repository / Database 由此注入。
 */
@HiltAndroidApp
class ZhiXingApplication : Application()
