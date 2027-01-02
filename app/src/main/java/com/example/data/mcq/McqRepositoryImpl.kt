package com.example.data.mcq

import android.util.Log
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.example.core.common.NepalTime
import com.example.core.database.CachedMcqEntity
import com.example.core.database.McqDao
import com.example.core.database.ProgressDao
import com.example.core.database.MockExamDao
import com.example.core.firebase.FirebasePaths
import com.example.core.firebase.FirebaseService
import com.example.core.firebase.RtdbMapper
import com.example.domain.model.ChapterSummary
import com.example.domain.model.DailyPyqQuiz
import com.example.domain.model.ExamModule
import com.example.domain.model.McqQuestion
import com.example.domain.model.SubjectSummary
import com.example.domain.model.TopicSummary
import com.example.domain.repository.McqRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class McqRepositoryImpl(
    private val firebaseService: FirebaseService,
    private val mcqDao: McqDao,
    private val progressDao: ProgressDao,
    private val mockExamDao: MockExamDao,
    private val json: Json = Json { ignoreUnknownKeys = true }
) : McqRepository {

    override fun observeQuestions(module: ExamModule): Flow<List<McqQuestion>> {
        return mcqDao.observeByModule(module.id).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeSubjectHierarchy(module: ExamModule, uid: String): Flow<List<SubjectSummary>> {
        return combine(
            mcqDao.observeByModule(module.id),
            progressDao.observeAttempts(uid, module.id)
        ) { questions, attempts ->
            val attemptMap = attempts.associateBy { it.questionId }
            questions
                .groupBy { it.subject.ifBlank { "Other" } }
                .entries
                .sortedWith { a, b -> naturalCompare(a.key, b.key) }
                .map { (subjectName, subjEntities) ->
                    val chapters = subjEntities
                        .groupBy { it.chapter.ifBlank { "Practice Set" } }
                        .entries
                        .sortedWith { a, b -> naturalCompare(a.key, b.key) }
                        .map { (chapterName, chapEntities) ->
                            val topics = chapEntities
                                .groupBy { it.topic.ifBlank { "All Topics" } }
                                .entries
                                .sortedWith { a, b -> naturalCompare(a.key, b.key) }
                                .map { (topicName, topicEntities) ->
                                    val topicAttempts = topicEntities.mapNotNull { attemptMap[it.id] }
                                    val correct = topicAttempts.count { it.isCorrect }
                                    val attempted = topicAttempts.count { !it.isSkipped }
                                    TopicSummary(
                                        name = topicName,
                                        subject = subjectName,
                                        chapter = chapterName,
                                        questionCount = topicEntities.size,
                                        completedCount = topicAttempts.size,
                                        accuracyPercentage = if (attempted > 0) (correct * 100.0 / attempted) else 0.0
                                    )
                                }
                            val chapAttempts = chapEntities.mapNotNull { attemptMap[it.id] }
                            val chapCorrect = chapAttempts.count { it.isCorrect }
                            val chapAttempted = chapAttempts.count { !it.isSkipped }
                            ChapterSummary(
                                name = chapterName,
                                subject = subjectName,
                                topics = topics,
                                questionCount = chapEntities.size,
                                completedCount = chapAttempts.size,
                                accuracyPercentage = if (chapAttempted > 0) (chapCorrect * 100.0 / chapAttempted) else 0.0
                            )
                        }
                    val subjAttempts = subjEntities.mapNotNull { attemptMap[it.id] }
                    val subjCorrect = subjAttempts.count { it.isCorrect }
                    val subjAttempted = subjAttempts.count { !it.isSkipped }
                    SubjectSummary(
                        name = subjectName,
                        chapters = chapters,
                        questionCount = subjEntities.size,
                        completedCount = subjAttempts.size,
                        accuracyPercentage = if (subjAttempted > 0) (subjCorrect * 100.0 / subjAttempted) else 0.0
                    )
                }
        }
    }

    override fun pagingMcqs(
        module: ExamModule,
        subject: String?,
        chapter: String?,
        pyqOnly: Boolean
    ): Flow<PagingData<McqQuestion>> {
        return Pager(
            config = PagingConfig(pageSize = 30, enablePlaceholders = false),
            pagingSourceFactory = {
                mcqDao.pagingMcqs(module.id, subject, chapter, pyqOnly)
            }
        ).flow.map { pagingData ->
            pagingData.map { it.toDomain() }
        }
    }

    override suspend fun refreshModuleQuestions(module: ExamModule, force: Boolean): Result<Int> {
        return try {
            val cachedCount = mcqDao.countByModule(module.id)
            val hasCollapsedLegacyChapters = if (!force && cachedCount > 0) {
                val distinct = mcqDao.getDistinctChapters(module.id)
                distinct.isNotEmpty() && distinct.all {
                    it.isBlank() || it.equals("Practice Set", ignoreCase = true) || it.equals("Core Concepts", ignoreCase = true)
                }
            } else {
                false
            }
            if (!force && cachedCount > 0 && !hasCollapsedLegacyChapters) {
                return Result.success(cachedCount)
            }
            val ref = firebaseService.database.getReference(FirebasePaths.mcqSetPath(module))
            val snapshot = ref.get().await()
            val questions = RtdbMapper.parseMcqCollection(snapshot, module)
            val now = System.currentTimeMillis()
            val entities = questions.map { it.toEntity(now) }
            if (entities.isNotEmpty()) {
                mcqDao.replaceByModule(module.id, entities)
            }
            Result.success(entities.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error refreshing MCQs for ${module.id} from ${module.rtdbPath}", e)
            Result.failure(e)
        }
    }

    override suspend fun getFilteredQuestions(
        module: ExamModule,
        subject: String?,
        chapter: String?,
        topic: String?,
        pyqOnly: Boolean,
        yearFilter: String?
    ): List<McqQuestion> {
        val all = mcqDao.getByModule(module.id).map { it.toDomain() }
        return all.filter { q ->
            (subject == null || q.subject == subject) &&
                (chapter == null || q.chapter == chapter) &&
                (topic == null || q.topic == topic || (topic == "All Topics" && q.topic.isBlank())) &&
                (!pyqOnly || q.isPyq) &&
                (yearFilter.isNullOrBlank() || q.year == yearFilter)
        }
    }

    override suspend fun getDailyPyq(module: ExamModule, uid: String): Result<DailyPyqQuiz> {
        return try {
            val todayKey = NepalTime.todayDateKey()
            val db = firebaseService.database
            val quizSnapshot = db.getReference(FirebasePaths.dailyQuizPath(module, todayKey)).get().await()
            val indexSnapshot = db.getReference(FirebasePaths.dailyIndexPath(module, todayKey)).get().await()
            val configSnapshot = db.getReference(FirebasePaths.DAILY_CONFIG).get().await()
            val historySnapshot = db.getReference(FirebasePaths.dailyHistoryUserPath(module, todayKey, uid)).get().await()

            val parsed = RtdbMapper.parseDailyPyq(
                quizSnapshot = quizSnapshot,
                indexSnapshot = indexSnapshot,
                configSnapshot = configSnapshot,
                module = module,
                dateKey = todayKey
            )

            val localAttempted = mockExamDao.hasCompletedDailyPyq(uid, module.id, todayKey)
            val remoteAttempted = historySnapshot.exists()
            val remoteResult = if (remoteAttempted) {
                RtdbMapper.parseExamHistory(historySnapshot).firstOrNull()
                    ?: mockExamDao.getByModuleOrNull(uid, module.id, todayKey)
            } else {
                null
            }

            Result.success(
                parsed.copy(
                    isAttemptedByUser = localAttempted || remoteAttempted,
                    userResult = remoteResult
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch Daily PYQ for ${module.id}", e)
            Result.failure(e)
        }
    }

    private suspend fun MockExamDao.getByModuleOrNull(
        uid: String,
        moduleId: String,
        dateKey: String
    ) = try {
        val local = getResultById("daily_${uid}_${moduleId}_$dateKey")
        local?.let { json.decodeFromString<com.example.domain.model.MockExamResult>(it.payloadJson) }
    } catch (_: Exception) {
        null
    }

    private fun CachedMcqEntity.toDomain(): McqQuestion {
        val options = try {
            json.decodeFromString<List<String>>(optionsJson)
        } catch (_: Exception) {
            emptyList()
        }
        return McqQuestion(
            id = id,
            moduleId = moduleId,
            subject = subject,
            chapter = chapter,
            topic = topic,
            question = question,
            options = options,
            correctIndex = correctIndex,
            explanation = explanation,
            source = source,
            year = year,
            isPyq = isPyq,
            imageUrl = imageUrl
        )
    }

    private fun McqQuestion.toEntity(timestamp: Long): CachedMcqEntity {
        return CachedMcqEntity(
            compositeId = "${moduleId}_$id",
            id = id,
            moduleId = moduleId,
            subject = subject,
            chapter = chapter,
            topic = topic,
            question = question,
            optionsJson = json.encodeToString(options),
            correctIndex = correctIndex,
            explanation = explanation,
            source = source,
            year = year,
            isPyq = isPyq,
            imageUrl = imageUrl,
            cachedAtMillis = timestamp
        )
    }

    private companion object {
        const val TAG = "McqRepository"
        val NUMBER_CHUNK_REGEX = Regex("(\\d+|\\D+)")

        fun naturalCompare(a: String, b: String): Int {
            val chunksA = NUMBER_CHUNK_REGEX.findAll(a.trim()).map { it.value }.toList()
            val chunksB = NUMBER_CHUNK_REGEX.findAll(b.trim()).map { it.value }.toList()
            val limit = minOf(chunksA.size, chunksB.size)
            for (i in 0 until limit) {
                val ca = chunksA[i]
                val cb = chunksB[i]
                val na = ca.toBigIntegerOrNull()
                val nb = cb.toBigIntegerOrNull()
                val cmp = if (na != null && nb != null) {
                    na.compareTo(nb)
                } else {
                    ca.compareTo(cb, ignoreCase = true)
                }
                if (cmp != 0) return cmp
            }
            return chunksA.size.compareTo(chunksB.size)
        }
    }
}
