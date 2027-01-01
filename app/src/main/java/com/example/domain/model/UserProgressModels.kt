package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class BookmarkRecord(
    val id: String = "",
    val userId: String = "",
    val moduleId: String = ExamModule.NMCLE.id,
    val targetType: String = "mcq", // "mcq" or "study_card"
    val targetId: String = "",
    val title: String = "",
    val subject: String = "",
    val chapter: String = "",
    val personalNote: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

@Serializable
data class WrongQuestionRecord(
    val id: String = "",
    val userId: String = "",
    val moduleId: String = ExamModule.NMCLE.id,
    val questionId: String = "",
    val subject: String = "",
    val chapter: String = "",
    val topic: String = "",
    val questionText: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val lastSelectedIndex: Int? = null,
    val wasSkipped: Boolean = false,
    val explanation: String = "",
    val personalNote: String = "",
    val attemptCount: Int = 1,
    val lastAttemptedAtMillis: Long = 0L
)

@Serializable
data class DailyActivitySummary(
    val dateKey: String = "",
    val mcqsAttempted: Int = 0,
    val correctCount: Int = 0,
    val studyMinutes: Int = 0
)

data class DashboardStatistics(
    val totalExamsAttempted: Int = 0,
    val totalMcqsAttempted: Int = 0,
    val correctAnswers: Int = 0,
    val incorrectAnswers: Int = 0,
    val skippedQuestions: Int = 0,
    val overallAccuracy: Double = 0.0,
    val bookmarkedCount: Int = 0,
    val wrongQuestionsCount: Int = 0,
    val currentStreakDays: Int = 0,
    val totalStudyMinutes: Long = 0L,
    val avgSecondsPerQuestion: Double = 0.0,
    val averageExamScorePercentage: Double = 0.0,
    val recentResults: List<MockExamResult> = emptyList()
)

data class AnalyticsReport(
    val stats: DashboardStatistics = DashboardStatistics(),
    val weeklyActivity: List<DailyActivitySummary> = emptyList(),
    val monthlyActivity: List<DailyActivitySummary> = emptyList(),
    val subjectAccuracy: List<SubjectPerformance> = emptyList(),
    val chapterAccuracy: List<SubjectPerformance> = emptyList(),
    val strongestSubjects: List<SubjectPerformance> = emptyList(),
    val weakestSubjects: List<SubjectPerformance> = emptyList(),
    val recentExamScores: List<MockExamResult> = emptyList(),
    val recommendations: List<String> = emptyList()
)
