package com.example.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_mcqs",
    indices = [
        Index(value = ["moduleId", "subject", "chapter"]),
        Index(value = ["moduleId", "isPyq"])
    ]
)
data class CachedMcqEntity(
    @PrimaryKey val compositeId: String,
    val id: String,
    val moduleId: String,
    val subject: String,
    val chapter: String,
    val topic: String,
    val question: String,
    val optionsJson: String,
    val correctIndex: Int,
    val explanation: String,
    val source: String,
    val year: String,
    val isPyq: Boolean,
    val imageUrl: String,
    val cachedAtMillis: Long
)

@Entity(
    tableName = "cached_study_cards",
    indices = [Index(value = ["moduleId", "subject", "chapter"])]
)
data class CachedStudyCardEntity(
    @PrimaryKey val compositeId: String,
    val id: String,
    val moduleId: String,
    val subject: String,
    val chapter: String,
    val topic: String,
    val title: String,
    val payloadJson: String,
    val isCompleted: Boolean = false,
    val personalNote: String = "",
    val lastOpenedAtMillis: Long = 0L,
    val cachedAtMillis: Long = 0L
)

@Entity(tableName = "active_mock_exams")
data class ActiveMockExamEntity(
    @PrimaryKey val sessionId: String,
    val userId: String,
    val moduleId: String,
    val configJson: String,
    val questionsJson: String,
    val currentIndex: Int,
    val selectedAnswersJson: String,
    val markedForReviewJson: String,
    val visitedQuestionIdsJson: String,
    val remainingSeconds: Long,
    val startedAtMillis: Long,
    val lastSavedAtMillis: Long
)

@Entity(
    tableName = "exam_results",
    indices = [Index(value = ["userId", "moduleId", "completedAtMillis"])]
)
data class ExamResultEntity(
    @PrimaryKey val attemptId: String,
    val userId: String,
    val examId: String,
    val title: String,
    val moduleId: String,
    val totalQuestions: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val unansweredCount: Int,
    val totalScore: Double,
    val maxScore: Double,
    val percentage: Double,
    val accuracyPercentage: Double,
    val timeTakenSeconds: Long,
    val completedAtMillis: Long,
    val isDailyPyq: Boolean,
    val dailyDateKey: String,
    val payloadJson: String,
    val syncedToServer: Boolean = false
)

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["userId", "moduleId", "targetType"])]
)
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val moduleId: String,
    val targetType: String,
    val targetId: String,
    val title: String,
    val subject: String,
    val chapter: String,
    val personalNote: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncedToServer: Boolean = false
)

@Entity(
    tableName = "wrong_questions",
    indices = [Index(value = ["userId", "moduleId", "subject"])]
)
data class WrongQuestionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val moduleId: String,
    val questionId: String,
    val subject: String,
    val chapter: String,
    val topic: String,
    val questionText: String,
    val optionsJson: String,
    val correctIndex: Int,
    val lastSelectedIndex: Int?,
    val wasSkipped: Boolean,
    val explanation: String,
    val personalNote: String,
    val attemptCount: Int,
    val lastAttemptedAtMillis: Long,
    val syncedToServer: Boolean = false
)

@Entity(
    tableName = "mcq_attempts",
    indices = [Index(value = ["userId", "moduleId", "attemptedAtMillis"])]
)
data class McqAttemptEntity(
    @PrimaryKey val compositeKey: String, // userId_moduleId_questionId
    val userId: String,
    val moduleId: String,
    val questionId: String,
    val subject: String,
    val chapter: String,
    val selectedIndex: Int,
    val isCorrect: Boolean,
    val isSkipped: Boolean,
    val dateKey: String,
    val attemptedAtMillis: Long,
    val syncedToServer: Boolean = false
)

@Entity(tableName = "pending_sync_actions")
data class PendingSyncEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val moduleId: String,
    val actionType: String,
    val targetKey: String,
    val payloadJson: String,
    val createdAtMillis: Long
)
