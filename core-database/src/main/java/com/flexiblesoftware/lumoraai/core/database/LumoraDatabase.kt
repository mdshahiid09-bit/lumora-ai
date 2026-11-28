package com.flexiblesoftware.lumoraai.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [
        ProjectEntity::class,
        AiHistoryEntity::class,
        ExportRecordEntity::class,
        DownloadEntity::class,
        UpdateHistoryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class LumoraDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun aiHistoryDao(): AiHistoryDao
    abstract fun exportRecordDao(): ExportRecordDao
    abstract fun downloadDao(): DownloadDao
    abstract fun updateHistoryDao(): UpdateHistoryDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): LumoraDatabase =
        Room.databaseBuilder(context, LumoraDatabase::class.java, "lumora_ai.db")
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()

    @Provides fun provideProjectDao(db: LumoraDatabase): ProjectDao = db.projectDao()
    @Provides fun provideAiHistoryDao(db: LumoraDatabase): AiHistoryDao = db.aiHistoryDao()
    @Provides fun provideExportDao(db: LumoraDatabase): ExportRecordDao = db.exportRecordDao()
    @Provides fun provideDownloadDao(db: LumoraDatabase): DownloadDao = db.downloadDao()
    @Provides fun provideUpdateHistoryDao(db: LumoraDatabase): UpdateHistoryDao = db.updateHistoryDao()
}
