package com.example.data.study

import android.util.Log
import com.example.core.database.CachedStudyCardEntity
import com.example.core.database.StudyCardDao
import com.example.core.firebase.FirebasePaths
import com.example.core.firebase.FirebaseService
import com.example.core.firebase.RtdbMapper
import com.example.domain.model.ExamModule
import com.example.domain.model.StudyCard
import com.example.domain.repository.StudyCardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class StudyCardRepositoryImpl(
    private val firebaseService: FirebaseService,
    private val studyCardDao: StudyCardDao,
    private val json: Json = Json { ignoreUnknownKeys = true }
) : StudyCardRepository {

    override fun observeStudyCards(): Flow<List<StudyCard>> {
        return studyCardDao.observeByModule(StudyCard.GLOBAL_MODULE_ID).map { list ->
            list.mapNotNull { it.toDomain() }
        }
    }

    override suspend fun refreshStudyCards(force: Boolean, customPath: String): Result<Int> {
        return try {
            val latestCached = studyCardDao.getLatestCachedAt(StudyCard.GLOBAL_MODULE_ID) ?: 0L
            val now = System.currentTimeMillis()
            if (!force && latestCached > 0L && (now - latestCached < TTL_STUDY_NOTES_MS)) {
                val existingCount = studyCardDao.getLatestCachedAt(StudyCard.GLOBAL_MODULE_ID)
                if (existingCount != null) {
                    return Result.success(0)
                }
            }

            val basePath = customPath.trim().ifBlank { FirebasePaths.STUDY_NOTES }
            val snap = firebaseService.database.getReference(basePath).get().await()
            val parsed = if (snap.exists()) {
                RtdbMapper.parseStudyCards(snap, StudyCard.GLOBAL_MODULE_ID)
            } else {
                emptyList()
            }

            // Preserve existing personal progress across legacy per-course records if any exist.
            val entities = parsed.map { card ->
                val compositeId = "${StudyCard.GLOBAL_MODULE_ID}_${card.id}"
                val existing = studyCardDao.getById(compositeId) ?: studyCardDao.getByCardId(card.id)
                CachedStudyCardEntity(
                    compositeId = compositeId,
                    id = card.id,
                    moduleId = StudyCard.GLOBAL_MODULE_ID,
                    subject = card.subject,
                    chapter = card.chapter,
                    topic = card.topic,
                    title = card.title,
                    payloadJson = json.encodeToString(card),
                    isCompleted = existing?.isCompleted ?: false,
                    personalNote = existing?.personalNote ?: "",
                    lastOpenedAtMillis = existing?.lastOpenedAtMillis ?: 0L,
                    cachedAtMillis = now
                )
            }

            // Replace global library snapshot so admin deletions/edits propagate accurately.
            if (snap.exists()) {
                studyCardDao.deleteByModule(StudyCard.GLOBAL_MODULE_ID)
                ExamModule.entries.forEach { oldMod ->
                    studyCardDao.deleteByModule(oldMod.id)
                }
            }
            if (entities.isNotEmpty()) {
                studyCardDao.upsertAll(entities)
            }
            Result.success(entities.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Global study_notes fetch failed: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun syncStudentStudyProgress(uid: String) {
        if (uid.isBlank()) return
        try {
            val snap = firebaseService.database
                .getReference(FirebasePaths.studentStudyProgressPath(uid))
                .get()
                .await()
            if (!snap.exists()) return
            for (child in snap.children) {
                val topicId = child.child("topicId").value?.toString()
                    ?: child.key
                    ?: continue
                val compositeId = "${StudyCard.GLOBAL_MODULE_ID}_$topicId"
                val reviewed = child.child("reviewed").value as? Boolean
                    ?: child.child("completed").value as? Boolean
                    ?: false
                val note = child.child("note").value?.toString() ?: ""
                val lastOpened = (child.child("lastOpenedAt").value as? Number)?.toLong() ?: 0L
                studyCardDao.updateCompleted(compositeId, reviewed)
                if (note.isNotBlank()) studyCardDao.updateNote(compositeId, note)
                if (lastOpened > 0L) studyCardDao.updateLastOpened(compositeId, lastOpened)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Could not sync student_study_progress: ${e.message}")
        }
    }

    override suspend fun getLastReadCard(): StudyCard? {
        return studyCardDao.getLastRead(StudyCard.GLOBAL_MODULE_ID)?.toDomain()
    }

    override suspend fun markCardOpened(uid: String, card: StudyCard) {
        val now = System.currentTimeMillis()
        val compositeId = "${StudyCard.GLOBAL_MODULE_ID}_${card.id}"
        studyCardDao.updateLastOpened(compositeId, now)
        pushStudyProgress(uid, card, lastOpenedAt = now)
    }

    override suspend fun setCardCompleted(uid: String, card: StudyCard, completed: Boolean) {
        val compositeId = "${StudyCard.GLOBAL_MODULE_ID}_${card.id}"
        studyCardDao.updateCompleted(compositeId, completed)
        pushStudyProgress(uid, card, reviewed = completed)
    }

    override suspend fun saveCardNote(uid: String, card: StudyCard, note: String) {
        val compositeId = "${StudyCard.GLOBAL_MODULE_ID}_${card.id}"
        studyCardDao.updateNote(compositeId, note)
        pushStudyProgress(uid, card, note = note)
    }

    override suspend fun isCardCompleted(compositeId: String): Boolean {
        return studyCardDao.getById(compositeId)?.isCompleted ?: false
    }

    override suspend fun getCardNote(compositeId: String): String {
        return studyCardDao.getById(compositeId)?.personalNote ?: ""
    }

    private suspend fun pushStudyProgress(
        uid: String,
        card: StudyCard,
        reviewed: Boolean? = null,
        note: String? = null,
        lastOpenedAt: Long? = null
    ) {
        if (uid.isBlank()) return
        try {
            val safeKey = sanitizeFirebaseKey(card.id)
            val updates = mutableMapOf<String, Any>(
                "topicId" to card.id,
                "subject" to card.subject,
                "chapter" to card.chapter,
                "title" to card.title,
                "updatedAt" to System.currentTimeMillis()
            )
            if (reviewed != null) updates["reviewed"] = reviewed
            if (note != null) updates["note"] = note
            if (lastOpenedAt != null) updates["lastOpenedAt"] = lastOpenedAt
            firebaseService.database
                .getReference("${FirebasePaths.studentStudyProgressPath(uid)}/$safeKey")
                .updateChildren(updates)
                .await()
        } catch (e: Exception) {
            Log.d(TAG, "Offline or failed student_study_progress update: ${e.message}")
        }
    }

    private fun sanitizeFirebaseKey(raw: String): String {
        return raw.replace(Regex("[.#$\\[\\]/]"), "_")
    }

    private fun CachedStudyCardEntity.toDomain(): StudyCard? {
        return try {
            json.decodeFromString<StudyCard>(payloadJson)
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val TAG = "StudyCardRepository"
        const val TTL_STUDY_NOTES_MS = 6L * 60L * 60L * 1000L
    }
}
