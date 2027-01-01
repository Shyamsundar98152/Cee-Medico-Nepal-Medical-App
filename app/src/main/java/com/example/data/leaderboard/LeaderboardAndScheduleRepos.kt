package com.example.data.leaderboard

import android.util.Log
import com.example.core.common.NepalTime
import com.example.core.firebase.FirebasePaths
import com.example.core.firebase.FirebaseService
import com.example.core.firebase.RtdbMapper
import com.example.domain.model.ExamModule
import com.example.domain.model.ExamScheduleItem
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.LeaderboardPeriod
import com.example.domain.repository.LeaderboardRepository
import com.example.domain.repository.ScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class LeaderboardRepositoryImpl(
    private val firebaseService: FirebaseService
) : LeaderboardRepository {

    override suspend fun fetchLeaderboard(
        module: ExamModule,
        period: LeaderboardPeriod,
        currentUserId: String,
        dateKey: String
    ): Result<List<LeaderboardEntry>> {
        return try {
            val db = firebaseService.database
            val path = when (period) {
                LeaderboardPeriod.DAILY -> "${FirebasePaths.LEADERBOARDS}/daily/${module.dailyModuleKey}/$dateKey"
                LeaderboardPeriod.WEEKLY -> {
                    val monthPrefix = dateKey.take(7)
                    "${FirebasePaths.LEADERBOARDS}/weekly/${module.dailyModuleKey}/$monthPrefix"
                }
                LeaderboardPeriod.MOCK -> "${FirebasePaths.LEADERBOARDS}/mock/${module.dailyModuleKey}"
            }
            var snapshot = db.getReference(path).get().await()
            if (!snapshot.exists() && period == LeaderboardPeriod.DAILY) {
                snapshot = db.getReference("${FirebasePaths.DAILY_HISTORY}/${module.dailyModuleKey}/$dateKey")
                    .get()
                    .await()
            }
            Result.success(RtdbMapper.parseLeaderboard(snapshot, currentUserId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load leaderboard: ${e.message}")
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "LeaderboardRepo"
    }
}

class ScheduleRepositoryImpl(
    private val firebaseService: FirebaseService
) : ScheduleRepository {

    override suspend fun fetchSchedules(module: ExamModule?): Result<List<ExamScheduleItem>> {
        return try {
            val snap = firebaseService.database
                .getReference(FirebasePaths.EXAM_SCHEDULES)
                .get()
                .await()
            Result.success(RtdbMapper.parseExamSchedules(snap, module))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load examSchedules: ${e.message}")
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "ScheduleRepo"
    }
}
