package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedMcqEntity::class,
        CachedStudyCardEntity::class,
        ActiveMockExamEntity::class,
        ExamResultEntity::class,
        BookmarkEntity::class,
        WrongQuestionEntity::class,
        McqAttemptEntity::class,
        PendingSyncEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mcqDao(): McqDao
    abstract fun studyCardDao(): StudyCardDao
    abstract fun mockExamDao(): MockExamDao
    abstract fun progressDao(): ProgressDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cee_medico_nepal.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
