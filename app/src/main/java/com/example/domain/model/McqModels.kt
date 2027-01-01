package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class McqQuestion(
    val id: String = "",
    val moduleId: String = ExamModule.NMCLE.id,
    val subject: String = "",
    val chapter: String = "",
    val topic: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanation: String = "",
    val source: String = "",
    val year: String = "",
    val isPyq: Boolean = false,
    val imageUrl: String = ""
)

data class TopicSummary(
    val name: String,
    val subject: String,
    val chapter: String,
    val questionCount: Int,
    val completedCount: Int = 0,
    val accuracyPercentage: Double = 0.0
)

data class ChapterSummary(
    val name: String,
    val subject: String,
    val topics: List<TopicSummary>,
    val questionCount: Int,
    val completedCount: Int = 0,
    val accuracyPercentage: Double = 0.0
)

data class SubjectSummary(
    val name: String,
    val chapters: List<ChapterSummary>,
    val questionCount: Int,
    val completedCount: Int = 0,
    val accuracyPercentage: Double = 0.0
)

enum class PracticeMode(val label: String, val description: String) {
    INSTANT_FEEDBACK("Instant Feedback", "Reveal answer & explanation immediately after each tap"),
    QUIET_PRACTICE("Silent Practice", "Practice without immediate answer reveal; reveal on demand"),
    EXAM_SIMULATION("Exam Simulation", "Answers hidden until session review is completed")
}

enum class PracticeOrder(val label: String) {
    SEQUENTIAL("Sequential"),
    RANDOM("Randomized")
}

data class PracticeSessionConfig(
    val module: ExamModule,
    val subject: String? = null,
    val chapter: String? = null,
    val topic: String? = null,
    val questionCount: Int = 25,
    val order: PracticeOrder = PracticeOrder.SEQUENTIAL,
    val mode: PracticeMode = PracticeMode.INSTANT_FEEDBACK,
    val pyqOnly: Boolean = false,
    val yearFilter: String? = null,
    val mistakeRevisionOnly: Boolean = false,
    val resumeSessionId: String? = null
)
