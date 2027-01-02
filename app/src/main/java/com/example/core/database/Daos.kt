package com.example.core.database

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface McqDao {
    @Query("SELECT * FROM cached_mcqs WHERE moduleId = :moduleId ORDER BY subject, chapter, topic")
    fun observeByModule(moduleId: String): Flow<List<CachedMcqEntity>>

    @Query("SELECT * FROM cached_mcqs WHERE moduleId = :moduleId ORDER BY subject, chapter, topic")
    suspend fun getByModule(moduleId: String): List<CachedMcqEntity>

    @Query("SELECT DISTINCT chapter FROM cached_mcqs WHERE moduleId = :moduleId")
    suspend fun getDistinctChapters(moduleId: String): List<String>

    @Query(
        "SELECT * FROM cached_mcqs WHERE moduleId = :moduleId " +
            "AND (:subject IS NULL OR subject = :subject) " +
            "AND (:chapter IS NULL OR chapter = :chapter) " +
            "AND (:pyqOnly = 0 OR isPyq = 1) " +
            "ORDER BY subject, chapter, id"
    )
    fun pagingMcqs(
        moduleId: String,
        subject: String?,
        chapter: String?,
        pyqOnly: Boolean
    ): PagingSource<Int, CachedMcqEntity>

    @Query("SELECT COUNT(*) FROM cached_mcqs WHERE moduleId = :moduleId")
    suspend fun countByModule(moduleId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedMcqEntity>)

    @Query("DELETE FROM cached_mcqs WHERE moduleId = :moduleId")
    suspend fun deleteByModule(moduleId: String)

    @Transaction
    suspend fun replaceByModule(moduleId: String, items: List<CachedMcqEntity>) {
        deleteByModule(moduleId)
        upsertAll(items)
    }
}

@Dao
interface StudyCardDao {
    @Query("SELECT * FROM cached_study_cards WHERE moduleId = :moduleId ORDER BY subject, chapter, title")
    fun observeByModule(moduleId: String): Flow<List<CachedStudyCardEntity>>

    @Query("SELECT * FROM cached_study_cards ORDER BY subject, chapter, title")
    fun observeAll(): Flow<List<CachedStudyCardEntity>>

    @Query("SELECT * FROM cached_study_cards WHERE compositeId = :compositeId LIMIT 1")
    suspend fun getById(compositeId: String): CachedStudyCardEntity?

    @Query("SELECT * FROM cached_study_cards WHERE id = :id LIMIT 1")
    suspend fun getByCardId(id: String): CachedStudyCardEntity?

    @Query("SELECT * FROM cached_study_cards WHERE moduleId = :moduleId AND lastOpenedAtMillis > 0 ORDER BY lastOpenedAtMillis DESC LIMIT 1")
    suspend fun getLastRead(moduleId: String): CachedStudyCardEntity?

    @Query("SELECT MAX(cachedAtMillis) FROM cached_study_cards WHERE moduleId = :moduleId")
    suspend fun getLatestCachedAt(moduleId: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedStudyCardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CachedStudyCardEntity)

    @Query("UPDATE cached_study_cards SET isCompleted = :completed WHERE compositeId = :compositeId")
    suspend fun updateCompleted(compositeId: String, completed: Boolean)

    @Query("UPDATE cached_study_cards SET personalNote = :note WHERE compositeId = :compositeId")
    suspend fun updateNote(compositeId: String, note: String)

    @Query("UPDATE cached_study_cards SET lastOpenedAtMillis = :timestamp WHERE compositeId = :compositeId")
    suspend fun updateLastOpened(compositeId: String, timestamp: Long)

    @Query("DELETE FROM cached_study_cards WHERE moduleId = :moduleId")
    suspend fun deleteByModule(moduleId: String)
}

@Dao
interface MockExamDao {
    @Query("SELECT * FROM active_mock_exams WHERE userId = :userId AND moduleId = :moduleId ORDER BY lastSavedAtMillis DESC LIMIT 1")
    fun observeActiveExam(userId: String, moduleId: String): Flow<ActiveMockExamEntity?>

    @Query("SELECT * FROM active_mock_exams WHERE userId = :userId AND moduleId = :moduleId ORDER BY lastSavedAtMillis DESC LIMIT 1")
    suspend fun getActiveExam(userId: String, moduleId: String): ActiveMockExamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActiveExam(entity: ActiveMockExamEntity)

    @Query("DELETE FROM active_mock_exams WHERE sessionId = :sessionId")
    suspend fun deleteActiveExam(sessionId: String)

    @Query("SELECT * FROM exam_results WHERE userId = :userId AND moduleId = :moduleId ORDER BY completedAtMillis DESC")
    fun observeResults(userId: String, moduleId: String): Flow<List<ExamResultEntity>>

    @Query("SELECT * FROM exam_results WHERE userId = :userId ORDER BY completedAtMillis DESC")
    fun observeAllResults(userId: String): Flow<List<ExamResultEntity>>

    @Query("SELECT * FROM exam_results WHERE attemptId = :attemptId LIMIT 1")
    suspend fun getResultById(attemptId: String): ExamResultEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM exam_results WHERE userId = :userId AND moduleId = :moduleId AND isDailyPyq = 1 AND dailyDateKey = :dateKey)")
    suspend fun hasCompletedDailyPyq(userId: String, moduleId: String, dateKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResult(result: ExamResultEntity)

    @Query("UPDATE exam_results SET syncedToServer = 1 WHERE attemptId = :attemptId")
    suspend fun markResultSynced(attemptId: String)
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM bookmarks WHERE userId = :userId AND moduleId = :moduleId ORDER BY updatedAtMillis DESC")
    fun observeBookmarks(userId: String, moduleId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE id = :id LIMIT 1")
    suspend fun getBookmark(id: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(entity: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: String)

    @Query("SELECT * FROM wrong_questions WHERE userId = :userId AND moduleId = :moduleId ORDER BY lastAttemptedAtMillis DESC")
    fun observeWrongQuestions(userId: String, moduleId: String): Flow<List<WrongQuestionEntity>>

    @Query("SELECT * FROM wrong_questions WHERE id = :id LIMIT 1")
    suspend fun getWrongQuestion(id: String): WrongQuestionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWrongQuestion(entity: WrongQuestionEntity)

    @Query("DELETE FROM wrong_questions WHERE id = :id")
    suspend fun deleteWrongQuestion(id: String)

    @Query("SELECT * FROM mcq_attempts WHERE userId = :userId AND moduleId = :moduleId ORDER BY attemptedAtMillis DESC")
    fun observeAttempts(userId: String, moduleId: String): Flow<List<McqAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttempt(entity: McqAttemptEntity)

    @Query("SELECT * FROM pending_sync_actions WHERE userId = :userId ORDER BY createdAtMillis ASC")
    suspend fun getPendingSyncActions(userId: String): List<PendingSyncEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSyncAction(entity: PendingSyncEntity)

    @Query("DELETE FROM pending_sync_actions WHERE id = :id")
    suspend fun deleteSyncAction(id: Long)
}
