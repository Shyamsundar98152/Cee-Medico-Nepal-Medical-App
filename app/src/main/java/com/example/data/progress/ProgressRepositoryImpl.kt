package com.example.data.progress

import android.util.Log
import com.example.core.common.NepalTime
import com.example.core.database.BookmarkEntity
import com.example.core.database.McqAttemptEntity
import com.example.core.database.PendingSyncEntity
import com.example.core.database.ProgressDao
import com.example.core.database.WrongQuestionEntity
import com.example.core.firebase.FirebasePaths
import com.example.core.firebase.FirebaseService
import com.example.domain.model.BookmarkRecord
import com.example.domain.model.ExamModule
import com.example.domain.model.McqQuestion
import com.example.domain.model.WrongQuestionRecord
import com.example.domain.repository.ProgressRepository
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.ServerValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URLEncoder

class ProgressRepositoryImpl(
    private val firebaseService: FirebaseService,
    private val progressDao: ProgressDao,
    private val json: Json = Json { ignoreUnknownKeys = true }
) : ProgressRepository {

    override fun observeBookmarks(uid: String, module: ExamModule): Flow<List<BookmarkRecord>> {
        return progressDao.observeBookmarks(uid, module.id).map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun observeWrongQuestions(uid: String, module: ExamModule): Flow<List<WrongQuestionRecord>> {
        return progressDao.observeWrongQuestions(uid, module.id).map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun recordMcqAttempt(
        uid: String,
        question: McqQuestion,
        selectedIndex: Int?,
        isSkipped: Boolean
    ) {
        val now = System.currentTimeMillis()
        val dateKey = NepalTime.todayDateKey(now)
        val isCorrect = !isSkipped && selectedIndex != null && selectedIndex == question.correctIndex
        val attemptKey = "${uid}_${question.moduleId}_${question.id}"

        progressDao.upsertAttempt(
            McqAttemptEntity(
                compositeKey = attemptKey,
                userId = uid,
                moduleId = question.moduleId,
                questionId = question.id,
                subject = question.subject,
                chapter = question.chapter,
                selectedIndex = selectedIndex ?: -1,
                isCorrect = isCorrect,
                isSkipped = isSkipped,
                dateKey = dateKey,
                attemptedAtMillis = now,
                syncedToServer = false
            )
        )

        val module = ExamModule.fromId(question.moduleId)
        try {
            firebaseService.database
                .getReference("${FirebasePaths.userAttemptedPath(uid, module)}/${safeRtdbKey(question.id)}")
                .setValue(
                    mapOf(
                        "questionId" to question.id,
                        "subject" to question.subject,
                        "chapter" to question.chapter,
                        "selectedIndex" to (selectedIndex ?: -1),
                        "isCorrect" to isCorrect,
                        "isSkipped" to isSkipped,
                        "dateKey" to dateKey,
                        "attemptedAtMillis" to now
                    )
                )
        } catch (_: Exception) {
        }

        val wrongId = "${uid}_${question.moduleId}_${question.id}"
        if (!isCorrect) {
            val existing = progressDao.getWrongQuestion(wrongId)
            val entity = WrongQuestionEntity(
                id = wrongId,
                userId = uid,
                moduleId = question.moduleId,
                questionId = question.id,
                subject = question.subject,
                chapter = question.chapter,
                topic = question.topic,
                questionText = question.question,
                optionsJson = json.encodeToString(question.options),
                correctIndex = question.correctIndex,
                lastSelectedIndex = selectedIndex,
                wasSkipped = isSkipped,
                explanation = question.explanation,
                personalNote = existing?.personalNote ?: "",
                attemptCount = (existing?.attemptCount ?: 0) + 1,
                lastAttemptedAtMillis = now,
                syncedToServer = false
            )
            progressDao.upsertWrongQuestion(entity)
            syncWrongQuestionOrQueue(uid, module, entity)
        }
    }

    override suspend fun flagQuestion(uid: String, question: McqQuestion, flagged: Boolean): Result<Boolean> {
        return try {
            val qKey = safeRtdbKey(question.id)
            val ref = firebaseService.database
                .getReference("${FirebasePaths.QUESTION_FLAGS}/$qKey/$uid")
            if (flagged) {
                val userEmail = firebaseService.auth.currentUser?.email.orEmpty()
                ref.setValue(
                    mapOf(
                        "questionId" to question.id,
                        "question" to question.question,
                        "subject" to question.subject,
                        "module" to question.moduleId,
                        "userId" to uid,
                        "userEmail" to userEmail,
                        "status" to "open",
                        "flaggedAt" to ServerValue.TIMESTAMP
                    )
                ).await()
                Result.success(true)
            } else {
                ref.removeValue().await()
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update question flag", e)
            Result.failure(e)
        }
    }

    override suspend fun toggleBookmark(
        uid: String,
        module: ExamModule,
        targetType: String,
        targetId: String,
        title: String,
        subject: String,
        chapter: String
    ): Boolean {
        val bookmarkId = "${uid}_${module.id}_${targetType}_$targetId"
        val existing = progressDao.getBookmark(bookmarkId)
        return if (existing != null) {
            removeBookmark(uid, module, bookmarkId)
            false
        } else {
            val now = System.currentTimeMillis()
            val entity = BookmarkEntity(
                id = bookmarkId,
                userId = uid,
                moduleId = module.id,
                targetType = targetType,
                targetId = targetId,
                title = title,
                subject = subject,
                chapter = chapter,
                personalNote = "",
                createdAtMillis = now,
                updatedAtMillis = now,
                syncedToServer = false
            )
            progressDao.upsertBookmark(entity)
            syncBookmarkOrQueue(uid, module, entity)
            true
        }
    }

    override suspend fun updateBookmarkNote(uid: String, bookmarkId: String, note: String) {
        val existing = progressDao.getBookmark(bookmarkId) ?: return
        val now = System.currentTimeMillis()
        val module = ExamModule.fromId(existing.moduleId)
        val updated = existing.copy(
            personalNote = note,
            updatedAtMillis = now,
            syncedToServer = false
        )
        progressDao.upsertBookmark(updated)
        syncBookmarkOrQueue(uid, module, updated)
        try {
            firebaseService.database
                .getReference("${FirebasePaths.userPersonalNotesPath(uid, module)}/${safeRtdbKey(bookmarkId)}")
                .setValue(
                    mapOf(
                        "targetId" to existing.targetId,
                        "targetType" to existing.targetType,
                        "note" to note,
                        "updatedAtMillis" to now
                    )
                )
        } catch (_: Exception) {
        }
    }

    override suspend fun removeBookmark(uid: String, module: ExamModule, bookmarkId: String) {
        progressDao.deleteBookmark(bookmarkId)
        try {
            firebaseService.database
                .getReference("${FirebasePaths.userBookmarksPath(uid, module)}/${safeRtdbKey(bookmarkId)}")
                .removeValue()
                .await()
        } catch (e: Exception) {
            progressDao.enqueueSyncAction(
                PendingSyncEntity(
                    userId = uid,
                    moduleId = module.id,
                    actionType = "DELETE_BOOKMARK",
                    targetKey = bookmarkId,
                    payloadJson = "",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun updateWrongQuestionNote(uid: String, wrongId: String, note: String) {
        val existing = progressDao.getWrongQuestion(wrongId) ?: return
        val now = System.currentTimeMillis()
        val module = ExamModule.fromId(existing.moduleId)
        val updated = existing.copy(
            personalNote = note,
            lastAttemptedAtMillis = now,
            syncedToServer = false
        )
        progressDao.upsertWrongQuestion(updated)
        syncWrongQuestionOrQueue(uid, module, updated)
        try {
            firebaseService.database
                .getReference("${FirebasePaths.userPersonalNotesPath(uid, module)}/${safeRtdbKey(wrongId)}")
                .setValue(
                    mapOf(
                        "targetId" to existing.questionId,
                        "targetType" to "revision_question",
                        "note" to note,
                        "updatedAtMillis" to now
                    )
                )
        } catch (_: Exception) {
        }
    }

    override suspend fun markWrongQuestionResolved(uid: String, module: ExamModule, wrongId: String) {
        val existing = progressDao.getWrongQuestion(wrongId)
        progressDao.deleteWrongQuestion(wrongId)
        try {
            val db = firebaseService.database
            db.getReference("${FirebasePaths.userWrongQuestionsPath(uid, module)}/${safeRtdbKey(wrongId)}")
                .removeValue()
                .await()
            val qid = existing?.questionId ?: wrongId.removePrefix("${uid}_${module.id}_")
            val safeQid = safeRtdbKey(qid)
            db.getReference("${FirebasePaths.userRevisionWrongPath(uid)}/$safeQid").removeValue()
            db.getReference("${FirebasePaths.userRevisionUnattemptedPath(uid)}/$safeQid").removeValue()
        } catch (_: Exception) {
            progressDao.enqueueSyncAction(
                PendingSyncEntity(
                    userId = uid,
                    moduleId = module.id,
                    actionType = "DELETE_WRONG",
                    targetKey = wrongId,
                    payloadJson = existing?.questionId ?: "",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun syncPendingActions(uid: String) {
        val pending = progressDao.getPendingSyncActions(uid)
        for (item in pending) {
            try {
                val module = ExamModule.fromId(item.moduleId)
                when (item.actionType) {
                    "UPSERT_BOOKMARK" -> {
                        val b = progressDao.getBookmark(item.targetKey)
                        if (b != null) pushBookmarkToRtdb(uid, module, b)
                    }
                    "DELETE_BOOKMARK" -> {
                        firebaseService.database
                            .getReference("${FirebasePaths.userBookmarksPath(uid, module)}/${safeRtdbKey(item.targetKey)}")
                            .removeValue()
                            .await()
                    }
                    "UPSERT_WRONG" -> {
                        val w = progressDao.getWrongQuestion(item.targetKey)
                        if (w != null) pushWrongToRtdb(uid, module, w)
                    }
                    "DELETE_WRONG" -> {
                        val db = firebaseService.database
                        db.getReference("${FirebasePaths.userWrongQuestionsPath(uid, module)}/${safeRtdbKey(item.targetKey)}")
                            .removeValue()
                            .await()
                        val qid = item.payloadJson.ifBlank { item.targetKey.removePrefix("${uid}_${module.id}_") }
                        val safeQid = safeRtdbKey(qid)
                        db.getReference("${FirebasePaths.userRevisionWrongPath(uid)}/$safeQid").removeValue()
                        db.getReference("${FirebasePaths.userRevisionUnattemptedPath(uid)}/$safeQid").removeValue()
                    }
                }
                progressDao.deleteSyncAction(item.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Pending sync deferred for action ${item.id}: ${e.message}")
            }
        }
    }

    override suspend fun pullUserProgress(uid: String, module: ExamModule) {
        try {
            val db = firebaseService.database
            val bmSnap = db.getReference(FirebasePaths.userBookmarksPath(uid, module)).get().await()
            for (child in bmSnap.children) {
                val id = child.key ?: continue
                val remoteUpdated = (child.child("updatedAtMillis").value as? Number)?.toLong() ?: 0L
                val local = progressDao.getBookmark(id)
                if (local == null || remoteUpdated > local.updatedAtMillis) {
                    progressDao.upsertBookmark(
                        BookmarkEntity(
                            id = id,
                            userId = uid,
                            moduleId = module.id,
                            targetType = child.child("targetType").value?.toString() ?: "mcq",
                            targetId = child.child("targetId").value?.toString() ?: id,
                            title = child.child("title").value?.toString() ?: "",
                            subject = child.child("subject").value?.toString() ?: "General",
                            chapter = child.child("chapter").value?.toString() ?: "",
                            personalNote = child.child("personalNote").value?.toString() ?: "",
                            createdAtMillis = (child.child("createdAtMillis").value as? Number)?.toLong() ?: remoteUpdated,
                            updatedAtMillis = remoteUpdated,
                            syncedToServer = true
                        )
                    )
                }
            }

            // Pull legacy module-scoped revision questions
            val wrongSnap = db.getReference(FirebasePaths.userWrongQuestionsPath(uid, module)).get().await()
            pullRevisionChildren(wrongSnap, uid, module, defaultWasSkipped = false)

            // Pull website-compatible structured revisionQuestions/wrong & revisionQuestions/unattempted
            val structuredWrongSnap = db.getReference(FirebasePaths.userRevisionWrongPath(uid)).get().await()
            pullRevisionChildren(structuredWrongSnap, uid, module, defaultWasSkipped = false)

            val structuredUnattemptedSnap = db.getReference(FirebasePaths.userRevisionUnattemptedPath(uid)).get().await()
            pullRevisionChildren(structuredUnattemptedSnap, uid, module, defaultWasSkipped = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Unable to pull user progress from RTDB: ${e.message}")
        }
    }

    private suspend fun pullRevisionChildren(
        snap: DataSnapshot,
        uid: String,
        module: ExamModule,
        defaultWasSkipped: Boolean
    ) {
        if (!snap.exists()) return
        for (child in snap.children) {
            val rawKey = child.key ?: continue
            val itemModule = child.child("module").value?.toString()
                ?: child.child("moduleId").value?.toString()
            if (!itemModule.isNullOrBlank() && ExamModule.fromId(itemModule) != module) continue

            val questionId = child.child("questionId").value?.toString()
                ?: child.child("id").value?.toString()
                ?: rawKey
            val canonicalId = if (rawKey.startsWith("${uid}_${module.id}_")) rawKey else "${uid}_${module.id}_$questionId"
            val remoteTime = (child.child("lastAttemptedAtMillis").value as? Number)?.toLong()
                ?: (child.child("savedAt").value as? Number)?.toLong()
                ?: 0L
            val local = progressDao.getWrongQuestion(canonicalId)
            if (local == null || remoteTime > local.lastAttemptedAtMillis) {
                val options = child.child("options").children.mapNotNull { it.value?.toString() }
                val questionText = child.child("questionText").value?.toString()
                    ?: child.child("question").value?.toString()
                    ?: ""
                val correctIdx = (child.child("correctIndex").value as? Number)?.toInt()
                    ?: (child.child("correct").value as? Number)?.toInt()
                    ?: 0
                val wasSkipped = (child.child("wasSkipped").value as? Boolean) ?: defaultWasSkipped
                progressDao.upsertWrongQuestion(
                    WrongQuestionEntity(
                        id = canonicalId,
                        userId = uid,
                        moduleId = module.id,
                        questionId = questionId,
                        subject = child.child("subject").value?.toString() ?: "General",
                        chapter = child.child("chapter").value?.toString() ?: "",
                        topic = child.child("topic").value?.toString() ?: "",
                        questionText = questionText,
                        optionsJson = json.encodeToString(options),
                        correctIndex = correctIdx,
                        lastSelectedIndex = (child.child("lastSelectedIndex").value as? Number)?.toInt(),
                        wasSkipped = wasSkipped,
                        explanation = child.child("explanation").value?.toString() ?: "",
                        personalNote = child.child("personalNote").value?.toString() ?: "",
                        attemptCount = (child.child("attemptCount").value as? Number)?.toInt() ?: 1,
                        lastAttemptedAtMillis = remoteTime,
                        syncedToServer = true
                    )
                )
            }
        }
    }

    private suspend fun syncBookmarkOrQueue(uid: String, module: ExamModule, entity: BookmarkEntity) {
        try {
            pushBookmarkToRtdb(uid, module, entity)
        } catch (_: Exception) {
            progressDao.enqueueSyncAction(
                PendingSyncEntity(
                    userId = uid,
                    moduleId = module.id,
                    actionType = "UPSERT_BOOKMARK",
                    targetKey = entity.id,
                    payloadJson = "",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    private suspend fun pushBookmarkToRtdb(uid: String, module: ExamModule, entity: BookmarkEntity) {
        val map = mapOf(
            "id" to entity.id,
            "userId" to uid,
            "moduleId" to module.id,
            "targetType" to entity.targetType,
            "targetId" to entity.targetId,
            "title" to entity.title,
            "subject" to entity.subject,
            "chapter" to entity.chapter,
            "personalNote" to entity.personalNote,
            "createdAtMillis" to entity.createdAtMillis,
            "updatedAtMillis" to entity.updatedAtMillis
        )
        firebaseService.database
            .getReference("${FirebasePaths.userBookmarksPath(uid, module)}/${safeRtdbKey(entity.id)}")
            .setValue(map)
            .await()
        progressDao.upsertBookmark(entity.copy(syncedToServer = true))
    }

    private suspend fun syncWrongQuestionOrQueue(uid: String, module: ExamModule, entity: WrongQuestionEntity) {
        try {
            pushWrongToRtdb(uid, module, entity)
        } catch (_: Exception) {
            progressDao.enqueueSyncAction(
                PendingSyncEntity(
                    userId = uid,
                    moduleId = module.id,
                    actionType = "UPSERT_WRONG",
                    targetKey = entity.id,
                    payloadJson = "",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    private suspend fun pushWrongToRtdb(uid: String, module: ExamModule, entity: WrongQuestionEntity) {
        val options = try {
            json.decodeFromString<List<String>>(entity.optionsJson)
        } catch (_: Exception) {
            emptyList()
        }
        val db = firebaseService.database
        val structuredPayload = mapOf(
            "id" to entity.questionId,
            "questionId" to entity.questionId,
            "module" to module.id,
            "moduleId" to module.id,
            "question" to entity.questionText,
            "questionText" to entity.questionText,
            "options" to options,
            "correct" to entity.correctIndex,
            "correctIndex" to entity.correctIndex,
            "lastSelectedIndex" to entity.lastSelectedIndex,
            "wasSkipped" to entity.wasSkipped,
            "explanation" to entity.explanation,
            "subject" to entity.subject,
            "chapter" to entity.chapter,
            "topic" to entity.topic,
            "personalNote" to entity.personalNote,
            "attemptCount" to entity.attemptCount,
            "savedAt" to entity.lastAttemptedAtMillis,
            "lastAttemptedAtMillis" to entity.lastAttemptedAtMillis
        )
        val safeQid = safeRtdbKey(entity.questionId)
        val bucketPath = if (entity.wasSkipped) {
            FirebasePaths.userRevisionUnattemptedPath(uid)
        } else {
            FirebasePaths.userRevisionWrongPath(uid)
        }
        db.getReference("$bucketPath/$safeQid").setValue(structuredPayload).await()
        if (!entity.wasSkipped) {
            db.getReference("${FirebasePaths.userRevisionUnattemptedPath(uid)}/$safeQid").removeValue()
        }
        // Keep legacy module path synced as well
        db.getReference("${FirebasePaths.userWrongQuestionsPath(uid, module)}/${safeRtdbKey(entity.id)}")
            .setValue(structuredPayload)
        progressDao.upsertWrongQuestion(entity.copy(syncedToServer = true))
    }

    private fun safeRtdbKey(raw: String): String {
        return try {
            URLEncoder.encode(raw, "UTF-8")
                .replace(".", "%2E")
                .replace("#", "%23")
                .replace("$", "%24")
                .replace("[", "%5B")
                .replace("]", "%5D")
                .replace("/", "%2F")
        } catch (_: Exception) {
            raw.replace(Regex("[.#$\\[\\]/]"), "_")
        }
    }

    private fun BookmarkEntity.toDomain() = BookmarkRecord(
        id = id,
        userId = userId,
        moduleId = moduleId,
        targetType = targetType,
        targetId = targetId,
        title = title,
        subject = subject,
        chapter = chapter,
        personalNote = personalNote,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    private fun WrongQuestionEntity.toDomain(): WrongQuestionRecord {
        val options = try {
            json.decodeFromString<List<String>>(optionsJson)
        } catch (_: Exception) {
            emptyList()
        }
        return WrongQuestionRecord(
            id = id,
            userId = userId,
            moduleId = moduleId,
            questionId = questionId,
            subject = subject,
            chapter = chapter,
            topic = topic,
            questionText = questionText,
            options = options,
            correctIndex = correctIndex,
            lastSelectedIndex = lastSelectedIndex,
            wasSkipped = wasSkipped,
            explanation = explanation,
            personalNote = personalNote,
            attemptCount = attemptCount,
            lastAttemptedAtMillis = lastAttemptedAtMillis
        )
    }

    private companion object {
        const val TAG = "ProgressRepository"
    }
}
