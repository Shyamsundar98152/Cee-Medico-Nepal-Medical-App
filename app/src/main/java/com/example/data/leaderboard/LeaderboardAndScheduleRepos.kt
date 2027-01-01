package com.example.data.leaderboard

import android.util.Log
import com.example.core.common.NepalTime
import com.example.core.firebase.FirebasePaths
import com.example.core.firebase.FirebaseService
import com.example.core.firebase.RtdbMapper
import com.example.domain.model.DailyLeaderboardSummary
import com.example.domain.model.ExamModule
import com.example.domain.model.ExamScheduleItem
import com.example.domain.model.LeaderboardBoard
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.LeaderboardPeriod
import com.example.domain.repository.LeaderboardRepository
import com.example.domain.repository.ScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class LeaderboardRepositoryImpl(
    private val firebaseService: FirebaseService
) : LeaderboardRepository {

    private data class RawLeaderboardRow(
        val uid: String,
        val name: String,
        val moduleId: String,
        val marks: Double,
        val maxMarks: Double,
        val correctCount: Int,
        val incorrectCount: Int,
        val unansweredCount: Int,
        val timeTakenSeconds: Long,
        val submittedAtMillis: Long
    )

    private var cachedRows: List<RawLeaderboardRow> = emptyList()
    private var lastFetchedAtMillis: Long = 0L

    override suspend fun fetchLeaderboardBoard(
        module: ExamModule?,
        period: LeaderboardPeriod,
        currentUserId: String,
        dateKey: String,
        forceRefresh: Boolean
    ): Result<LeaderboardBoard> {
        return try {
            val now = System.currentTimeMillis()
            val cacheExpired = (now - lastFetchedAtMillis) > CACHE_TTL_MS
            if (forceRefresh || cachedRows.isEmpty() || cacheExpired) {
                val snapshot = firebaseService.database
                    .getReference(FirebasePaths.LEADERBOARD)
                    .orderByChild("submittedAt")
                    .limitToLast(500)
                    .get()
                    .await()

                val parsed = mutableListOf<RawLeaderboardRow>()
                if (snapshot.exists()) {
                    for (child in snapshot.children) {
                        val uid = child.child("uid").value?.toString()
                            ?: child.child("userId").value?.toString()
                            ?: continue
                        val rawName = child.child("name").value?.toString()
                            ?: child.child("displayName").value?.toString()
                            ?: "Medical Student"
                        // Privacy guard: strip email-like strings
                        val safeName = if (rawName.contains("@")) {
                            rawName.substringBefore("@").ifBlank { "Student" }
                        } else {
                            rawName
                        }
                        val rawModule = child.child("module").value?.toString()
                            ?: child.child("moduleId").value?.toString()
                        val modId = ExamModule.fromId(rawModule).id
                        val marks = (child.child("marks").value as? Number)?.toDouble()
                            ?: (child.child("score").value as? Number)?.toDouble()
                            ?: 0.0
                        val maxMarks = ((child.child("maxMarks").value as? Number)?.toDouble()
                            ?: (child.child("maxScore").value as? Number)?.toDouble()
                            ?: 100.0).coerceAtLeast(1.0)
                        val submittedAt = (child.child("submittedAt").value as? Number)?.toLong()
                            ?: (child.child("submittedAtMillis").value as? Number)?.toLong()
                            ?: 0L
                        parsed.add(
                            RawLeaderboardRow(
                                uid = uid,
                                name = safeName,
                                moduleId = modId,
                                marks = marks,
                                maxMarks = maxMarks,
                                correctCount = (child.child("correctCount").value as? Number)?.toInt() ?: 0,
                                incorrectCount = (child.child("incorrectCount").value as? Number)?.toInt() ?: 0,
                                unansweredCount = (child.child("unansweredCount").value as? Number)?.toInt() ?: 0,
                                timeTakenSeconds = (child.child("timeTakenSeconds").value as? Number)?.toLong() ?: 0L,
                                submittedAtMillis = submittedAt
                            )
                        )
                    }
                }
                cachedRows = parsed
                lastFetchedAtMillis = now
            }

            // 1) Daily Ranking Summary (Today in Asia/Kathmandu)
            val todayRows = cachedRows.filter { row ->
                (module == null || row.moduleId == module.id) &&
                    NepalTime.todayDateKey(row.submittedAtMillis) == dateKey
            }
            val dailyAggregated = aggregateRows(todayRows, groupByModule = module == null, currentUserId = currentUserId)
            val myDailyEntry = dailyAggregated.firstOrNull { it.isCurrentUser }
            val topMarks = dailyAggregated.firstOrNull()?.score ?: 0.0
            val avgMarks = if (dailyAggregated.isNotEmpty()) {
                dailyAggregated.map { it.score }.average()
            } else {
                0.0
            }
            val myAcc = myDailyEntry?.let { entry ->
                if (entry.maxScore > 0.0) ((entry.score * 100.0) / entry.maxScore).roundToInt().coerceIn(0, 100) else 0
            } ?: 0

            val dailySummary = DailyLeaderboardSummary(
                dateKey = dateKey,
                totalParticipants = dailyAggregated.size,
                myRank = myDailyEntry?.rank,
                myMarks = myDailyEntry?.score ?: 0.0,
                myAccuracyPercent = myAcc,
                topMarks = topMarks,
                averageMarks = avgMarks,
                myPercentile = myDailyEntry?.percentile,
                dailyEntries = dailyAggregated.take(20)
            )

            // 2) Period + Module Filtered National Leaderboard
            val cutoffMillis = when (period) {
                LeaderboardPeriod.DAILY -> -1L // use exact dateKey match
                LeaderboardPeriod.WEEKLY -> now - 7L * 86_400_000L
                LeaderboardPeriod.MONTHLY -> now - 30L * 86_400_000L
                LeaderboardPeriod.OVERALL -> 0L
            }

            val periodRows = cachedRows.filter { row ->
                val moduleMatch = module == null || row.moduleId == module.id
                val periodMatch = when (period) {
                    LeaderboardPeriod.DAILY -> NepalTime.todayDateKey(row.submittedAtMillis) == dateKey
                    LeaderboardPeriod.WEEKLY, LeaderboardPeriod.MONTHLY -> row.submittedAtMillis >= cutoffMillis
                    LeaderboardPeriod.OVERALL -> true
                }
                moduleMatch && periodMatch
            }
            val periodEntries = aggregateRows(periodRows, groupByModule = module == null, currentUserId = currentUserId)

            Result.success(
                LeaderboardBoard(
                    periodEntries = periodEntries,
                    dailySummary = dailySummary
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load leaderboard: ${e.message}")
            Result.failure(e)
        }
    }

    private fun aggregateRows(
        rows: List<RawLeaderboardRow>,
        groupByModule: Boolean,
        currentUserId: String
    ): List<LeaderboardEntry> {
        if (rows.isEmpty()) return emptyList()
        val grouped = rows.groupBy { row ->
            if (groupByModule) "${row.uid}::${row.moduleId}" else row.uid
        }
        val summed = grouped.values.map { list ->
            val latest = list.maxByOrNull { it.submittedAtMillis } ?: list.first()
            val totalMarks = list.sumOf { it.marks }
            val totalMax = list.sumOf { it.maxMarks }.coerceAtLeast(1.0)
            val totalCorrect = list.sumOf { it.correctCount }
            val totalIncorrect = list.sumOf { it.incorrectCount }
            val totalUnanswered = list.sumOf { it.unansweredCount }
            val totalTime = list.sumOf { it.timeTakenSeconds }
            LeaderboardEntry(
                userId = latest.uid,
                displayName = latest.name,
                moduleId = latest.moduleId,
                score = (totalMarks * 100.0).roundToInt() / 100.0,
                maxScore = (totalMax * 100.0).roundToInt() / 100.0,
                attemptsCount = list.size,
                correctCount = totalCorrect,
                incorrectCount = totalIncorrect,
                unansweredCount = totalUnanswered,
                timeTakenSeconds = totalTime,
                submittedAtMillis = latest.submittedAtMillis,
                isCurrentUser = latest.uid == currentUserId
            )
        }.sortedWith(
            compareByDescending<LeaderboardEntry> { it.score }
                .thenBy { if (it.submittedAtMillis > 0L) it.submittedAtMillis else Long.MAX_VALUE }
                .thenBy { it.userId }
        )

        val total = summed.size
        return summed.mapIndexed { idx, entry ->
            val rank = idx + 1
            val percentile = if (total <= 1) {
                100
            } else {
                (((total - rank).toDouble() / (total - 1).toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
            }
            entry.copy(rank = rank, percentile = percentile)
        }
    }

    private companion object {
        const val TAG = "LeaderboardRepo"
        const val CACHE_TTL_MS = 5 * 60_000L
    }
}

class ScheduleRepositoryImpl(
    private val firebaseService: FirebaseService
) : ScheduleRepository {

    override suspend fun fetchSchedules(module: ExamModule?): Result<List<ExamScheduleItem>> {
        return try {
            val db = firebaseService.database
            val primarySnap = db.getReference(FirebasePaths.EXAM_SCHEDULES).get().await()
            val primaryList = RtdbMapper.parseExamSchedules(primarySnap, module)

            val fallbackSnap = db.getReference(FirebasePaths.SCHEDULES).get().await()
            val fallbackList = RtdbMapper.parseExamSchedules(fallbackSnap, module)

            val merged = (primaryList + fallbackList)
                .distinctBy { it.id }
                .sortedBy { it.startTimeMillis }

            Result.success(merged)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load examSchedules/schedules: ${e.message}")
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "ScheduleRepo"
    }
}
