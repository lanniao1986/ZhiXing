package com.zhixing.app.di

import com.zhixing.app.data.repository.ZhiXingRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 供 BroadcastReceiver（无 Hilt AndroidEntryPoint 支持场景）获取 Repository。 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SleepEntryPoint {
    fun repository(): ZhiXingRepository
}
