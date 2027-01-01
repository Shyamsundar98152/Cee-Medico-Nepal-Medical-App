package com.example.core.common

import com.example.domain.model.MarkingScheme
import com.example.domain.model.McqQuestion
import com.example.domain.model.SubjectPerformance
import kotlin.math.roundToInt

data class ExamEvaluation(
    val totalQuestions: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val unansweredCount: Int,
    val totalScore: Double,
    val maxScore: Double,
    val percentage: Double,
    val accuracyPercentage: Double,
    val subjectBreakdown: List<SubjectPerformance>
)

object ExamScoring {
    fun evaluate(
        questions: List<McqQuestion>,
        selectedAnswers: Map<String, Int>,
        markingScheme: MarkingScheme
    ): ExamEvaluation {
        var correct = 0
        var incorrect = 0
        var unanswered = 0

        val subjectBuckets = linkedMapOf<String, MutableList<Pair<McqQuestion, Int?>>>()

        for (q in questions) {
            val chosen = selectedAnswers[q.id]
            when {
                chosen == null || chosen < 0 -> unanswered++
                chosen == q.correctIndex -> correct++
                else -> incorrect++
            }
            val subj = q.subject.ifBlank { "General" }
            subjectBuckets.getOrPut(subj) { mutableListOf() }.add(q to chosen)
        }

        val totalScore = (correct * markingScheme.correctMarks) -
            (incorrect * markingScheme.negativeMarks) +
            (unanswered * markingScheme.unansweredMarks)
        val roundedScore = (totalScore * 100.0).roundToInt() / 100.0

        val maxScore = questions.size * markingScheme.correctMarks
        val percentage = if (maxScore > 0.0) {
            ((roundedScore / maxScore) * 10000.0).roundToInt() / 100.0
        } else {
            0.0
        }

        val attempted = correct + incorrect
        val accuracy = if (attempted > 0) {
            ((correct.toDouble() / attempted) * 10000.0).roundToInt() / 100.0
        } else {
            0.0
        }

        val breakdown = subjectBuckets.map { (subject, items) ->
            var sCorrect = 0
            var sIncorrect = 0
            var sUnanswered = 0
            for ((question, ans) in items) {
                when {
                    ans == null || ans < 0 -> sUnanswered++
                    ans == question.correctIndex -> sCorrect++
                    else -> sIncorrect++
                }
            }
            val sAttempted = sCorrect + sIncorrect
            val sAcc = if (sAttempted > 0) {
                ((sCorrect.toDouble() / sAttempted) * 10000.0).roundToInt() / 100.0
            } else {
                0.0
            }
            SubjectPerformance(
                subject = subject,
                totalQuestions = items.size,
                correctCount = sCorrect,
                incorrectCount = sIncorrect,
                unansweredCount = sUnanswered,
                accuracyPercentage = sAcc
            )
        }.sortedByDescending { it.totalQuestions }

        return ExamEvaluation(
            totalQuestions = questions.size,
            correctCount = correct,
            incorrectCount = incorrect,
            unansweredCount = unanswered,
            totalScore = roundedScore,
            maxScore = maxScore,
            percentage = percentage,
            accuracyPercentage = accuracy,
            subjectBreakdown = breakdown
        )
    }
}
