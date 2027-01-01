package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class MarkingScheme(
    val correctMarks: Double = 1.0,
    val negativeMarks: Double = 0.25,
    val unansweredMarks: Double = 0.0
)

@Serializable
data class MockExamConfig(
    val examId: String = "",
    val title: String = "Full Mock Examination",
    val moduleId: String = ExamModule.NMCLE.id,
    val subjects: List<String> = emptyList(),
    val chapters: List<String> = emptyList(),
    val questionCount: Int = 100,
    val durationMinutes: Int = 120,
    val randomized: Boolean = true,
    val markingScheme: MarkingScheme = MarkingScheme(),
    val isDailyPyq: Boolean = false,
    val dailyDateKey: String = "",
    val enforceSingleAttempt: Boolean = false,
    val scheduleId: String = ""
)

enum class QuestionPaletteState {
    NOT_VISITED,
    VISITED_UNANSWERED,
    ANSWERED,
    MARKED_FOR_REVIEW,
    ANSWERED_AND_MARKED
}

@Serializable
data class SubjectPerformance(
    val subject: String = "",
    val totalQuestions: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val unansweredCount: Int = 0,
    val accuracyPercentage: Double = 0.0
)

@Serializable
data class MockExamResult(
    val attemptId: String = "",
    val examId: String = "",
    val title: String = "",
    val moduleId: String = ExamModule.NMCLE.id,
    val totalQuestions: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val unansweredCount: Int = 0,
    val totalScore: Double = 0.0,
    val maxScore: Double = 0.0,
    val percentage: Double = 0.0,
    val accuracyPercentage: Double = 0.0,
    val timeTakenSeconds: Long = 0L,
    val completedAtMillis: Long = 0L,
    val isDailyPyq: Boolean = false,
    val dailyDateKey: String = "",
    val subjectBreakdown: List<SubjectPerformance> = emptyList(),
    val selectedAnswers: Map<String, Int> = emptyMap(),
    val questionIds: List<String> = emptyList()
)

data class ActiveMockExamState(
    val sessionId: String,
    val config: MockExamConfig,
    val questions: List<McqQuestion>,
    val currentIndex: Int = 0,
    val selectedAnswers: Map<String, Int> = emptyMap(),
    val markedForReview: Set<String> = emptySet(),
    val visitedQuestionIds: Set<String> = emptySet(),
    val eliminatedOptions: Map<String, Set<Int>> = emptyMap(),
    val flaggedQuestionIds: Set<String> = emptySet(),
    val remainingSeconds: Long,
    val startedAtMillis: Long,
    val lastSavedAtMillis: Long
)
