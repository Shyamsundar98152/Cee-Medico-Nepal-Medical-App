package com.example.data.mcq

import android.util.Log
import com.example.core.common.ExamScoring
import com.example.core.common.NepalTime
import com.example.core.database.ActiveMockExamEntity
import com.example.core.database.ExamResultEntity
import com.example.core.database.MockExamDao
import com.example.core.firebase.FirebasePaths
import com.example.core.firebase.FirebaseService
import com.example.core.firebase.RtdbMapper
import com.example.domain.model.ActiveMockExamState
import com.example.domain.model.ExamModule
import com.example.domain.model.McqQuestion
import com.example.domain.model.MockExamConfig
import com.example.domain.model.MockExamResult
import com.example.domain.model.UserProfile
import com.example.domain.repository.MockExamRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class MockExamRepositoryImpl(
    private val firebaseService: FirebaseService,
    private val mockExamDao: MockExamDao,
    private val json: Json = Json { ignoreUnknownKeys = true }
) : MockExamRepository {

    private val submissionMutex = Mutex()
    private val submittedSessions = mutableSetOf<String>()

    override fun observeActiveExam(uid: String, module: ExamModule): Flow<ActiveMockExamState?> {
        return mockExamDao.observeActiveExam(uid, module.id).map { entity ->
            entity?.toDomain()
        }
    }

    override suspend fun startMockExam(
        uid: String,
        config: MockExamConfig,
        questions: List<McqQuestion>
    ): ActiveMockExamState {
        val now = System.currentTimeMillis()
        val sessionId = if (config.isDailyPyq) {
            "daily_${uid}_${config.moduleId}_${config.dailyDateKey}"
        } else {
            "mock_${uid}_${config.moduleId}_${UUID.randomUUID().toString().take(8)}"
        }
        val firstId = questions.firstOrNull()?.id
        val state = ActiveMockExamState(
            sessionId = sessionId,
            config = config,
            questions = questions,
            currentIndex = 0,
            selectedAnswers = emptyMap(),
            markedForReview = emptySet(),
            visitedQuestionIds = if (firstId != null) setOf(firstId) else emptySet(),
            remainingSeconds = config.durationMinutes * 60L,
            startedAtMillis = now,
            lastSavedAtMillis = now
        )
        mockExamDao.upsertActiveExam(state.toEntity(uid))
        return state
    }

    override suspend fun saveExamProgress(uid: String, state: ActiveMockExamState) {
        val updated = state.copy(lastSavedAtMillis = System.currentTimeMillis())
        mockExamDao.upsertActiveExam(updated.toEntity(uid))
    }

    override suspend fun submitMockExam(
        uid: String,
        profile: UserProfile,
        state: ActiveMockExamState
    ): Result<MockExamResult> = submissionMutex.withLock {
        if (submittedSessions.contains(state.sessionId)) {
            val existing = mockExamDao.getResultById(state.sessionId)
            if (existing != null) {
                return@withLock Result.success(json.decodeFromString(existing.payloadJson))
            }
        }
        return@withLock try {
            val now = System.currentTimeMillis()
            val module = ExamModule.fromId(state.config.moduleId)
            val evaluation = ExamScoring.evaluate(
                questions = state.questions,
                selectedAnswers = state.selectedAnswers,
                markingScheme = state.config.markingScheme
            )
            val totalAllowedSeconds = state.config.durationMinutes * 60L
            val timeTaken = (totalAllowedSeconds - state.remainingSeconds).coerceAtLeast(1L)

            val result = MockExamResult(
                attemptId = state.sessionId,
                examId = state.config.examId.ifBlank { state.sessionId },
                title = state.config.title,
                moduleId = state.config.moduleId,
                totalQuestions = evaluation.totalQuestions,
                correctCount = evaluation.correctCount,
                incorrectCount = evaluation.incorrectCount,
                unansweredCount = evaluation.unansweredCount,
                totalScore = evaluation.totalScore,
                maxScore = evaluation.maxScore,
                percentage = evaluation.percentage,
                accuracyPercentage = evaluation.accuracyPercentage,
                timeTakenSeconds = timeTaken,
                completedAtMillis = now,
                isDailyPyq = state.config.isDailyPyq,
                dailyDateKey = state.config.dailyDateKey,
                subjectBreakdown = evaluation.subjectBreakdown,
                selectedAnswers = state.selectedAnswers,
                questionIds = state.questions.map { it.id }
            )

            submittedSessions.add(state.sessionId)

            val entity = ExamResultEntity(
                attemptId = result.attemptId,
                userId = uid,
                examId = result.examId,
                title = result.title,
                moduleId = result.moduleId,
                totalQuestions = result.totalQuestions,
                correctCount = result.correctCount,
                incorrectCount = result.incorrectCount,
                unansweredCount = result.unansweredCount,
                totalScore = result.totalScore,
                maxScore = result.maxScore,
                percentage = result.percentage,
                accuracyPercentage = result.accuracyPercentage,
                timeTakenSeconds = result.timeTakenSeconds,
                completedAtMillis = result.completedAtMillis,
                isDailyPyq = result.isDailyPyq,
                dailyDateKey = result.dailyDateKey,
                payloadJson = json.encodeToString(result),
                syncedToServer = false
            )
            mockExamDao.upsertResult(entity)
            mockExamDao.deleteActiveExam(state.sessionId)

            // Sync to Firebase RTDB (history + reviews + revisionQuestions + root leaderboard + dailyHistory)
            syncResultToRemote(uid, profile, module, result, state.questions)
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to submit mock exam", e)
            Result.failure(e)
        }
    }

    private suspend fun syncResultToRemote(
        uid: String,
        profile: UserProfile,
        module: ExamModule,
        result: MockExamResult,
        questions: List<McqQuestion>
    ) {
        try {
            val db = firebaseService.database
            val historyPayload = mapOf(
                "attemptId" to result.attemptId,
                "examId" to result.examId,
                "scheduleId" to result.examId,
                "title" to result.title,
                "moduleId" to result.moduleId,
                "module" to result.moduleId,
                "totalQuestions" to result.totalQuestions,
                "total" to result.totalQuestions,
                "correctCount" to result.correctCount,
                "correct" to result.correctCount,
                "incorrectCount" to result.incorrectCount,
                "wrong" to result.incorrectCount,
                "unansweredCount" to result.unansweredCount,
                "skipped" to result.unansweredCount,
                "totalScore" to result.totalScore,
                "marks" to result.totalScore,
                "maxScore" to result.maxScore,
                "maxMarks" to result.maxScore,
                "percentage" to result.percentage,
                "accuracyPercentage" to result.accuracyPercentage,
                "accuracy" to result.accuracyPercentage,
                "timeTakenSeconds" to result.timeTakenSeconds,
                "durationSec" to result.timeTakenSeconds,
                "completedAtMillis" to result.completedAtMillis,
                "submittedAt" to result.completedAtMillis,
                "isDailyPyq" to result.isDailyPyq,
                "dailyDateKey" to result.dailyDateKey,
                "selectedAnswers" to result.selectedAnswers,
                "questionIds" to result.questionIds,
                "subjectBreakdown" to result.subjectBreakdown.map {
                    mapOf(
                        "subject" to it.subject,
                        "totalQuestions" to it.totalQuestions,
                        "correctCount" to it.correctCount,
                        "incorrectCount" to it.incorrectCount,
                        "unansweredCount" to it.unansweredCount,
                        "accuracyPercentage" to it.accuracyPercentage
                    )
                }
            )
            db.getReference("${FirebasePaths.userExamHistoryPath(uid, module)}/${result.attemptId}")
                .setValue(historyPayload).await()

            // Store website-compatible per-attempt review list
            val reviewPayload = questions.map { q ->
                mapOf(
                    "id" to q.id,
                    "q" to q.question,
                    "o" to q.options,
                    "c" to q.correctIndex,
                    "a" to (result.selectedAnswers[q.id] ?: -1),
                    "e" to q.explanation
                )
            }
            db.getReference("${FirebasePaths.userReviewsPath(uid, module)}/${result.attemptId}")
                .setValue(reviewPayload)

            // Sync wrong & unattempted questions for Revision Notebook parity
            questions.forEach { q ->
                val chosen = result.selectedAnswers[q.id]
                val safeQid = q.id.replace(Regex("[.#$\\[\\]/]"), "_")
                val revPayload = mapOf(
                    "id" to q.id,
                    "questionId" to q.id,
                    "module" to module.id,
                    "moduleId" to module.id,
                    "question" to q.question,
                    "questionText" to q.question,
                    "options" to q.options,
                    "correct" to q.correctIndex,
                    "correctIndex" to q.correctIndex,
                    "lastSelectedIndex" to chosen,
                    "wasSkipped" to (chosen == null),
                    "explanation" to q.explanation,
                    "subject" to q.subject,
                    "chapter" to q.chapter,
                    "savedAt" to result.completedAtMillis,
                    "lastAttemptedAtMillis" to result.completedAtMillis
                )
                if (chosen == null) {
                    db.getReference("${FirebasePaths.userRevisionUnattemptedPath(uid)}/$safeQid")
                        .setValue(revPayload)
                } else if (chosen != q.correctIndex) {
                    db.getReference("${FirebasePaths.userRevisionWrongPath(uid)}/$safeQid")
                        .setValue(revPayload)
                    db.getReference("${FirebasePaths.userRevisionUnattemptedPath(uid)}/$safeQid")
                        .removeValue()
                }
            }

            // Publish privacy-safe entry to shared root `leaderboard/$entryId`
            // Matches RTDB rules: uid, name, module, marks, maxMarks > 0, submittedAt (number)
            val safeMaxMarks = result.maxScore.takeIf { it > 0.0 } ?: result.totalQuestions.toDouble().coerceAtLeast(1.0)
            val rootLeaderboardPayload = mapOf(
                "uid" to uid,
                "name" to profile.effectivePublicName(),
                "module" to module.id,
                "marks" to result.totalScore,
                "maxMarks" to safeMaxMarks,
                "correctCount" to result.correctCount,
                "incorrectCount" to result.incorrectCount,
                "unansweredCount" to result.unansweredCount,
                "timeTakenSeconds" to result.timeTakenSeconds,
                "title" to result.title,
                "submittedAt" to com.google.firebase.database.ServerValue.TIMESTAMP
            )
            db.getReference("${FirebasePaths.LEADERBOARD}/${result.attemptId}")
                .setValue(rootLeaderboardPayload).await()

            if (result.isDailyPyq && result.dailyDateKey.isNotBlank()) {
                db.getReference(FirebasePaths.dailyHistoryUserPath(module, result.dailyDateKey, uid))
                    .setValue(
                        mapOf(
                            "attemptId" to result.attemptId,
                            "userId" to uid,
                            "displayName" to profile.effectivePublicName(),
                            "score" to result.totalScore,
                            "maxScore" to safeMaxMarks,
                            "totalScore" to result.totalScore,
                            "correctCount" to result.correctCount,
                            "incorrectCount" to result.incorrectCount,
                            "unansweredCount" to result.unansweredCount,
                            "timeTakenSeconds" to result.timeTakenSeconds,
                            "completedAtMillis" to result.completedAtMillis
                        )
                    ).await()
            }
            mockExamDao.markResultSynced(result.attemptId)
        } catch (e: Exception) {
            Log.w(TAG, "Result saved locally; remote sync deferred: ${e.message}")
        }
    }

    override suspend fun discardActiveExam(uid: String, sessionId: String, module: ExamModule) {
        mockExamDao.deleteActiveExam(sessionId)
    }

    override fun observeExamHistory(uid: String, module: ExamModule): Flow<List<MockExamResult>> {
        return mockExamDao.observeResults(uid, module.id).map { list ->
            list.mapNotNull { entity ->
                try {
                    json.decodeFromString<MockExamResult>(entity.payloadJson)
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    override suspend fun getResultById(attemptId: String): MockExamResult? {
        val entity = mockExamDao.getResultById(attemptId) ?: return null
        return try {
            json.decodeFromString<MockExamResult>(entity.payloadJson)
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun syncHistoryFromRemote(uid: String, module: ExamModule): Result<Unit> {
        return try {
            val snap = firebaseService.database
                .getReference(FirebasePaths.userExamHistoryPath(uid, module))
                .get()
                .await()
            val remoteResults = RtdbMapper.parseExamHistory(snap)
            for (r in remoteResults) {
                val existing = mockExamDao.getResultById(r.attemptId)
                if (existing == null || r.completedAtMillis > existing.completedAtMillis) {
                    mockExamDao.upsertResult(
                        ExamResultEntity(
                            attemptId = r.attemptId,
                            userId = uid,
                            examId = r.examId,
                            title = r.title,
                            moduleId = r.moduleId,
                            totalQuestions = r.totalQuestions,
                            correctCount = r.correctCount,
                            incorrectCount = r.incorrectCount,
                            unansweredCount = r.unansweredCount,
                            totalScore = r.totalScore,
                            maxScore = r.maxScore,
                            percentage = r.percentage,
                            accuracyPercentage = r.accuracyPercentage,
                            timeTakenSeconds = r.timeTakenSeconds,
                            completedAtMillis = r.completedAtMillis,
                            isDailyPyq = r.isDailyPyq,
                            dailyDateKey = r.dailyDateKey,
                            payloadJson = json.encodeToString(r),
                            syncedToServer = true
                        )
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Unable to sync remote exam history: ${e.message}")
            Result.failure(e)
        }
    }

    private fun ActiveMockExamState.toEntity(uid: String): ActiveMockExamEntity {
        return ActiveMockExamEntity(
            sessionId = sessionId,
            userId = uid,
            moduleId = config.moduleId,
            configJson = json.encodeToString(config),
            questionsJson = json.encodeToString(questions),
            currentIndex = currentIndex,
            selectedAnswersJson = json.encodeToString(selectedAnswers),
            markedForReviewJson = json.encodeToString(markedForReview.toList()),
            visitedQuestionIdsJson = json.encodeToString(visitedQuestionIds.toList()),
            remainingSeconds = remainingSeconds,
            startedAtMillis = startedAtMillis,
            lastSavedAtMillis = lastSavedAtMillis
        )
    }

    private fun ActiveMockExamEntity.toDomain(): ActiveMockExamState? {
        return try {
            ActiveMockExamState(
                sessionId = sessionId,
                config = json.decodeFromString(configJson),
                questions = json.decodeFromString(questionsJson),
                currentIndex = currentIndex,
                selectedAnswers = json.decodeFromString(selectedAnswersJson),
                markedForReview = json.decodeFromString<List<String>>(markedForReviewJson).toSet(),
                visitedQuestionIds = json.decodeFromString<List<String>>(visitedQuestionIdsJson).toSet(),
                remainingSeconds = remainingSeconds,
                startedAtMillis = startedAtMillis,
                lastSavedAtMillis = lastSavedAtMillis
            )
        } catch (e: Exception) {
            Log.w(TAG, "Corrupted active exam cache", e)
            null
        }
    }

    private companion object {
        const val TAG = "MockExamRepository"
    }
}
