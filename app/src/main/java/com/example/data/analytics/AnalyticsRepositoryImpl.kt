package com.example.data.analytics

import com.example.core.common.NepalTime
import com.example.core.database.MockExamDao
import com.example.core.database.ProgressDao
import com.example.domain.model.AnalyticsReport
import com.example.domain.model.DailyActivitySummary
import com.example.domain.model.DashboardStatistics
import com.example.domain.model.ExamModule
import com.example.domain.model.MockExamResult
import com.example.domain.model.SubjectPerformance
import com.example.domain.repository.AnalyticsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.json.Json
import java.util.Calendar
import java.util.Locale

class AnalyticsRepositoryImpl(
    private val mockExamDao: MockExamDao,
    private val progressDao: ProgressDao,
    private val json: Json = Json { ignoreUnknownKeys = true }
) : AnalyticsRepository {

    override fun observeDashboardStats(uid: String, module: ExamModule): Flow<DashboardStatistics> {
        return combine(
            mockExamDao.observeResults(uid, module.id),
            progressDao.observeAttempts(uid, module.id),
            progressDao.observeBookmarks(uid, module.id),
            progressDao.observeWrongQuestions(uid, module.id)
        ) { resultEntities, attempts, bookmarks, wrongs ->
            val results = resultEntities.mapNotNull {
                try {
                    json.decodeFromString<MockExamResult>(it.payloadJson)
                } catch (_: Exception) {
                    null
                }
            }
            val examCorrect = results.sumOf { it.correctCount }
            val examIncorrect = results.sumOf { it.incorrectCount }
            val examSkipped = results.sumOf { it.unansweredCount }

            val practiceCorrect = attempts.count { it.isCorrect }
            val practiceIncorrect = attempts.count { !it.isCorrect && !it.isSkipped }
            val practiceSkipped = attempts.count { it.isSkipped }

            val totalCorrect = examCorrect + practiceCorrect
            val totalIncorrect = examIncorrect + practiceIncorrect
            val totalSkipped = examSkipped + practiceSkipped
            val totalMcqs = totalCorrect + totalIncorrect + totalSkipped
            val attemptedNonSkipped = totalCorrect + totalIncorrect
            val accuracy = if (attemptedNonSkipped > 0) (totalCorrect * 100.0 / attemptedNonSkipped) else 0.0

            val avgScore = if (results.isNotEmpty()) {
                results.map { it.percentage }.average()
            } else {
                0.0
            }

            val totalStudySeconds = results.sumOf { it.timeTakenSeconds } + (attempts.size * 30L)
            val totalStudyMinutes = totalStudySeconds / 60L
            val avgSecondsPerQuestion = if (totalMcqs > 0) {
                totalStudySeconds.toDouble() / totalMcqs.toDouble()
            } else {
                0.0
            }

            val activityDates = (attempts.map { it.dateKey } +
                results.map { NepalTime.todayDateKey(it.completedAtMillis) })
                .filter { it.isNotBlank() }
                .toSet()

            DashboardStatistics(
                totalExamsAttempted = results.size,
                totalMcqsAttempted = totalMcqs,
                correctAnswers = totalCorrect,
                incorrectAnswers = totalIncorrect,
                skippedQuestions = totalSkipped,
                overallAccuracy = accuracy,
                bookmarkedCount = bookmarks.size,
                wrongQuestionsCount = wrongs.size,
                currentStreakDays = computeStreak(activityDates),
                totalStudyMinutes = totalStudyMinutes,
                avgSecondsPerQuestion = avgSecondsPerQuestion,
                averageExamScorePercentage = avgScore,
                recentResults = results.take(10)
            )
        }
    }

    override fun observeAnalyticsReport(uid: String, module: ExamModule): Flow<AnalyticsReport> {
        return combine(
            observeDashboardStats(uid, module),
            mockExamDao.observeResults(uid, module.id),
            progressDao.observeAttempts(uid, module.id)
        ) { stats, resultEntities, attempts ->
            val results = resultEntities.mapNotNull {
                try {
                    json.decodeFromString<MockExamResult>(it.payloadJson)
                } catch (_: Exception) {
                    null
                }
            }

            val subjectStatsMap = linkedMapOf<String, IntArray>() // [correct, incorrect, skipped]
            attempts.forEach { a ->
                val arr = subjectStatsMap.getOrPut(a.subject.ifBlank { "General" }) { IntArray(3) }
                when {
                    a.isSkipped -> arr[2]++
                    a.isCorrect -> arr[0]++
                    else -> arr[1]++
                }
            }
            results.forEach { r ->
                r.subjectBreakdown.forEach { sb ->
                    val arr = subjectStatsMap.getOrPut(sb.subject.ifBlank { "General" }) { IntArray(3) }
                    arr[0] += sb.correctCount
                    arr[1] += sb.incorrectCount
                    arr[2] += sb.unansweredCount
                }
            }

            val subjectAccuracy = subjectStatsMap.map { (subj, counts) ->
                val total = counts[0] + counts[1] + counts[2]
                val attempted = counts[0] + counts[1]
                SubjectPerformance(
                    subject = subj,
                    totalQuestions = total,
                    correctCount = counts[0],
                    incorrectCount = counts[1],
                    unansweredCount = counts[2],
                    accuracyPercentage = if (attempted > 0) (counts[0] * 100.0 / attempted) else 0.0
                )
            }.sortedByDescending { it.totalQuestions }

            val chapterMap = linkedMapOf<String, IntArray>()
            attempts.forEach { a ->
                val label = "${a.subject.ifBlank { "General" }} • ${a.chapter.ifBlank { "Core" }}"
                val arr = chapterMap.getOrPut(label) { IntArray(3) }
                when {
                    a.isSkipped -> arr[2]++
                    a.isCorrect -> arr[0]++
                    else -> arr[1]++
                }
            }
            val chapterAccuracy = chapterMap.map { (chap, counts) ->
                val total = counts[0] + counts[1] + counts[2]
                val attempted = counts[0] + counts[1]
                SubjectPerformance(
                    subject = chap,
                    totalQuestions = total,
                    correctCount = counts[0],
                    incorrectCount = counts[1],
                    unansweredCount = counts[2],
                    accuracyPercentage = if (attempted > 0) (counts[0] * 100.0 / attempted) else 0.0
                )
            }.sortedByDescending { it.totalQuestions }

            val qualified = subjectAccuracy.filter { (it.correctCount + it.incorrectCount) > 0 }
            val strongest = qualified.sortedByDescending { it.accuracyPercentage }.take(3)
            val weakest = qualified.sortedBy { it.accuracyPercentage }.take(3)

            val weekly = buildDailyActivityWindow(7, attempts, results)
            val monthly = buildDailyActivityWindow(30, attempts, results)

            val recommendations = buildRecommendations(stats, weakest, strongest)

            AnalyticsReport(
                stats = stats,
                weeklyActivity = weekly,
                monthlyActivity = monthly,
                subjectAccuracy = subjectAccuracy,
                chapterAccuracy = chapterAccuracy,
                strongestSubjects = strongest,
                weakestSubjects = weakest,
                recentExamScores = results.take(10),
                recommendations = recommendations
            )
        }
    }

    private fun buildDailyActivityWindow(
        days: Int,
        attempts: List<com.example.core.database.McqAttemptEntity>,
        results: List<MockExamResult>
    ): List<DailyActivitySummary> {
        val cal = Calendar.getInstance(NepalTime.timeZone, Locale.US)
        val keys = mutableListOf<String>()
        for (i in (days - 1) downTo 0) {
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
            keys.add(NepalTime.todayDateKey(c.timeInMillis))
        }
        val attemptsByDate = attempts.groupBy { it.dateKey }
        val examsByDate = results.groupBy { NepalTime.todayDateKey(it.completedAtMillis) }
        return keys.map { key ->
            val dayAttempts = attemptsByDate[key].orEmpty()
            val dayExams = examsByDate[key].orEmpty()
            DailyActivitySummary(
                dateKey = key,
                mcqsAttempted = dayAttempts.size + dayExams.sumOf { it.totalQuestions },
                correctCount = dayAttempts.count { it.isCorrect } + dayExams.sumOf { it.correctCount },
                studyMinutes = (dayAttempts.size / 2) + dayExams.sumOf { (it.timeTakenSeconds / 60L).toInt() }
            )
        }
    }

    private fun computeStreak(activeDates: Set<String>): Int {
        if (activeDates.isEmpty()) return 0
        val cal = Calendar.getInstance(NepalTime.timeZone, Locale.US)
        var streak = 0
        val todayKey = NepalTime.todayDateKey(cal.timeInMillis)
        if (!activeDates.contains(todayKey)) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        while (true) {
            val key = NepalTime.todayDateKey(cal.timeInMillis)
            if (activeDates.contains(key)) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    private fun buildRecommendations(
        stats: DashboardStatistics,
        weakest: List<SubjectPerformance>,
        strongest: List<SubjectPerformance>
    ): List<String> {
        if (stats.totalMcqsAttempted == 0) {
            return listOf(
                "Attempt today's Daily PYQ or a 25-question Practice session to start generating personalized subject analytics."
            )
        }
        val list = mutableListOf<String>()
        weakest.firstOrNull()?.let { weak ->
            list.add("Focus next on ${weak.subject} (current accuracy ${weak.accuracyPercentage.toInt()}%) using chapter-wise MCQs and Study Cards.")
        }
        if (stats.wrongQuestionsCount > 0) {
            list.add("You have ${stats.wrongQuestionsCount} questions in your Wrong Answer Notebook ready for targeted revision.")
        }
        if (stats.skippedQuestions > stats.correctAnswers / 2 && stats.skippedQuestions > 5) {
            list.add("Reduce unanswered skips by practicing timed 50-question drills with elimination strike-outs.")
        }
        strongest.firstOrNull()?.let { strong ->
            list.add("Strong momentum in ${strong.subject} (${strong.accuracyPercentage.toInt()}% accuracy). Maintain retention with weekly mocks.")
        }
        return list
    }
}
