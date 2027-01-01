package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class StudyImage(
    val url: String = "",
    val caption: String = "",
    val category: String = "",
    val attribution: String = ""
)

@Serializable
data class FlashcardItem(
    val front: String = "",
    val back: String = ""
)

@Serializable
data class StudyCard(
    val id: String = "",
    val moduleId: String = ExamModule.NMCLE.id,
    val subject: String = "",
    val chapter: String = "",
    val topic: String = "",
    val title: String = "",
    val subheading: String = "",
    val definitions: List<String> = emptyList(),
    val importantPoints: List<String> = emptyList(),
    val classification: List<String> = emptyList(),
    val drugExamples: List<String> = emptyList(),
    val clinicalCorrelations: List<String> = emptyList(),
    val pathogenesis: String = "",
    val diagnosis: String = "",
    val investigations: List<String> = emptyList(),
    val management: List<String> = emptyList(),
    val examPearls: List<String> = emptyList(),
    val mnemonics: List<String> = emptyList(),
    val flashcards: List<FlashcardItem> = emptyList(),
    val selfAssessmentQuestionIds: List<String> = emptyList(),
    val images: List<StudyImage> = emptyList(),
    val source: String = "",
    val updatedAtMillis: Long = 0L
)
