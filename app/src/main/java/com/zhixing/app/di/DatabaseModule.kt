package com.zhixing.app.di

import android.content.Context
import androidx.room.Room
import com.zhixing.app.core.database.ZhiXingDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ZhiXingDatabase =
        Room.databaseBuilder(
            context,
            ZhiXingDatabase::class.java,
            "zhixing.db"
        )
            .addMigrations(ZhiXingDatabase.MIGRATION_1_2)
            .build()

    @Provides
    fun providePlanDao(db: ZhiXingDatabase) = db.planDao()

    @Provides
    fun provideMonitorDao(db: ZhiXingDatabase) = db.monitorDao()

    @Provides
    fun provideStatsDao(db: ZhiXingDatabase) = db.statsDao()

    @Provides
    fun provideSleepDao(db: ZhiXingDatabase) = db.sleepDao()
}
