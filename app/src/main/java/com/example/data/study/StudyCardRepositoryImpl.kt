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

    override fun observeStudyCards(module: ExamModule): Flow<List<StudyCard>> {
        return studyCardDao.observeByModule(module.id).map { list ->
            list.mapNotNull { it.toDomain() }
        }
    }

    override suspend fun refreshStudyCards(module: ExamModule, customPath: String): Result<Int> {
        return try {
            val basePath = customPath.trim().ifBlank { FirebasePaths.DEFAULT_STUDY_CARDS_PATH }
            val candidates = listOf(
                "$basePath/${module.dailyModuleKey}",
                "$basePath/${module.id}",
                basePath
            ).distinct()

            var parsed = emptyList<StudyCard>()
            for (path in candidates) {
                val snap = firebaseService.database.getReference(path).get().await()
                if (snap.exists()) {
                    val cards = RtdbMapper.parseStudyCards(snap, module)
                    if (cards.isNotEmpty()) {
                        parsed = cards
                        break
                    }
                }
            }

            val now = System.currentTimeMillis()
            val entities = parsed.map { card ->
                val compositeId = "${module.id}_${card.id}"
                val existing = studyCardDao.getById(compositeId)
                CachedStudyCardEntity(
                    compositeId = compositeId,
                    id = card.id,
                    moduleId = module.id,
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
            if (entities.isNotEmpty()) {
                studyCardDao.upsertAll(entities)
            }
            Result.success(entities.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Study cards fetch failed for ${module.id}: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun getLastReadCard(module: ExamModule): StudyCard? {
        return studyCardDao.getLastRead(module.id)?.toDomain()
    }

    override suspend fun markCardOpened(compositeId: String) {
        studyCardDao.updateLastOpened(compositeId, System.currentTimeMillis())
    }

    override suspend fun setCardCompleted(compositeId: String, completed: Boolean) {
        studyCardDao.updateCompleted(compositeId, completed)
    }

    override suspend fun saveCardNote(compositeId: String, note: String) {
        studyCardDao.updateNote(compositeId, note)
    }

    override suspend fun isCardCompleted(compositeId: String): Boolean {
        return studyCardDao.getById(compositeId)?.isCompleted ?: false
    }

    override suspend fun getCardNote(compositeId: String): String {
        return studyCardDao.getById(compositeId)?.personalNote ?: ""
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
    }
}
