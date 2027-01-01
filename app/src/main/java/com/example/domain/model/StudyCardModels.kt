package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class StudyImage(
    val id: String = "",
    val type: String = "image", // "image" or "video"
    val url: String = "",
    val fallbackUrl: String = "",
    val sourcePage: String = "",
    val caption: String = "",
    val title: String = "",
    val description: String = "",
    val alt: String = "",
    val category: String = "",
    val attribution: String = "",
    val placement: String = "topic", // intro, topic, notes, quick, pearl, mnemonic, flashcard, selftest, section, after-section
    val afterSection: String = "",
    val placementIndex: Int? = null,
    val order: Int = 0
)

@Serializable
data class FlashcardItem(
    val front: String = "",
    val back: String = "",
    val hint: String = ""
)

@Serializable
data class StudyNoteSection(
    val heading: String = "",
    val content: String = "",
    val points: List<String> = emptyList()
)

@Serializable
data class SelfTestItem(
    val question: String = "",
    val answer: String = "",
    val explanation: String = ""
)

@Serializable
data class StudyCard(
    val id: String = "",
    val moduleId: String = GLOBAL_MODULE_ID,
    val subjectKey: String = "",
    val chapterKey: String = "",
    val topicKey: String = "",
    val subject: String = "",
    val chapter: String = "",
    val topic: String = "",
    val title: String = "",
    val subheading: String = "",
    val summary: String = "",
    val difficulty: String = "",
    val topicType: String = "",
    val tags: List<String> = emptyList(),
    val learningObjectives: List<String> = emptyList(),
    val quickRevision: List<String> = emptyList(),
    val noteSections: List<StudyNoteSection> = emptyList(),
    val notesText: String = "",
    val clinicalPearls: List<String> = emptyList(),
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
    val selfTest: List<SelfTestItem> = emptyList(),
    val references: List<String> = emptyList(),
    val selfAssessmentQuestionIds: List<String> = emptyList(),
    val images: List<StudyImage> = emptyList(),
    val source: String = "",
    val updatedAtMillis: Long = 0L
) {
    val compositeKey: String
        get() = if (subjectKey.isNotBlank() && chapterKey.isNotBlank() && topicKey.isNotBlank()) {
            "${subjectKey}_${chapterKey}_${topicKey}"
        } else {
            id
        }

    companion object {
        const val GLOBAL_MODULE_ID = "global"
    }
}
