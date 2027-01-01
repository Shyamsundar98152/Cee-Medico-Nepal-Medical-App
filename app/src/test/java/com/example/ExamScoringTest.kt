package com.example

import com.example.core.common.ExamScoring
import com.example.domain.model.MarkingScheme
import com.example.domain.model.McqQuestion
import org.junit.Assert.assertEquals
import org.junit.Test

class ExamScoringTest {

    private fun sampleQuestion(id: String, subject: String, correct: Int): McqQuestion {
        return McqQuestion(
            id = id,
            moduleId = "nmcle",
            subject = subject,
            chapter = "Ch 1",
            question = "Sample question $id",
            options = listOf("Option A", "Option B", "Option C", "Option D"),
            correctIndex = correct
        )
    }

    @Test
    fun `evaluate default negative marking scheme with mixed answers`() {
        val questions = listOf(
            sampleQuestion("q1", "Anatomy", 0),
            sampleQuestion("q2", "Anatomy", 1),
            sampleQuestion("q3", "Pharmacology", 2),
            sampleQuestion("q4", "Pharmacology", 3)
        )
        val answers = mapOf(
            "q1" to 0, // correct (+1.0)
            "q2" to 2, // wrong (-0.25)
            "q3" to 2  // correct (+1.0)
            // q4 unanswered (0.0)
        )

        val result = ExamScoring.evaluate(
            questions = questions,
            selectedAnswers = answers,
            markingScheme = MarkingScheme(correctMarks = 1.0, negativeMarks = 0.25, unansweredMarks = 0.0)
        )

        assertEquals(4, result.totalQuestions)
        assertEquals(2, result.correctCount)
        assertEquals(1, result.incorrectCount)
        assertEquals(1, result.unansweredCount)
        assertEquals(1.75, result.totalScore, 0.001)
        assertEquals(4.0, result.maxScore, 0.001)
        assertEquals(43.75, result.percentage, 0.01)
        assertEquals(66.67, result.accuracyPercentage, 0.01)
        assertEquals(2, result.subjectBreakdown.size)
    }

    @Test
    fun `evaluate all unanswered returns zero score and zero accuracy`() {
        val questions = listOf(
            sampleQuestion("q1", "Pathology", 1),
            sampleQuestion("q2", "Pathology", 2)
        )

        val result = ExamScoring.evaluate(questions, emptyMap(), MarkingScheme())

        assertEquals(0, result.correctCount)
        assertEquals(0, result.incorrectCount)
        assertEquals(2, result.unansweredCount)
        assertEquals(0.0, result.totalScore, 0.001)
        assertEquals(0.0, result.accuracyPercentage, 0.001)
    }

    @Test
    fun `evaluate custom marking scheme with 4 marks correct and 1 negative`() {
        val questions = listOf(
            sampleQuestion("q1", "Medicine", 0),
            sampleQuestion("q2", "Medicine", 1)
        )
        val answers = mapOf("q1" to 0, "q2" to 0)

        val result = ExamScoring.evaluate(
            questions = questions,
            selectedAnswers = answers,
            markingScheme = MarkingScheme(correctMarks = 4.0, negativeMarks = 1.0, unansweredMarks = 0.0)
        )

        assertEquals(3.0, result.totalScore, 0.001)
        assertEquals(8.0, result.maxScore, 0.001)
        assertEquals(37.5, result.percentage, 0.01)
    }
}
