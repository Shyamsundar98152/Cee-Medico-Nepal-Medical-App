package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.ActiveMockExamEntity
import com.example.core.database.AppDatabase
import com.example.core.database.CachedMcqEntity
import com.example.core.database.WrongQuestionEntity
import com.example.domain.model.ExamModule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppDatabaseAndModuleRobolectricTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `exam modules map to isolated Firebase RTDB paths`() {
        assertEquals("mcq_sets", ExamModule.NMCLE.rtdbPath)
        assertEquals("neetpg_mcq_sets", ExamModule.PGCEE.rtdbPath)
        assertEquals("nursing_license_mcq_sets", ExamModule.NURSING.rtdbPath)
    }

    @Test
    fun `cached MCQs stay isolated per module`() = runTest {
        db.mcqDao().upsertAll(
            listOf(
                CachedMcqEntity(
                    compositeId = "nmcle_q1",
                    id = "q1",
                    moduleId = ExamModule.NMCLE.id,
                    subject = "Anatomy",
                    chapter = "Upper Limb",
                    topic = "",
                    question = "Brachial plexus root value?",
                    optionsJson = "[\"C5-T1\",\"C3-C5\"]",
                    correctIndex = 0,
                    explanation = "",
                    source = "NMCLE",
                    year = "2024",
                    isPyq = true,
                    imageUrl = "",
                    cachedAtMillis = 100L
                ),
                CachedMcqEntity(
                    compositeId = "pgcee_q1",
                    id = "q1",
                    moduleId = ExamModule.PGCEE.id,
                    subject = "Medicine",
                    chapter = "Cardiology",
                    topic = "",
                    question = "First line for STEMI?",
                    optionsJson = "[\"PCI\",\"Rest\"]",
                    correctIndex = 0,
                    explanation = "",
                    source = "PGCEE",
                    year = "2024",
                    isPyq = true,
                    imageUrl = "",
                    cachedAtMillis = 100L
                )
            )
        )

        val nmcle = db.mcqDao().getByModule(ExamModule.NMCLE.id)
        val pgcee = db.mcqDao().getByModule(ExamModule.PGCEE.id)
        val nursing = db.mcqDao().getByModule(ExamModule.NURSING.id)

        assertEquals(1, nmcle.size)
        assertEquals(1, pgcee.size)
        assertEquals(0, nursing.size)
        assertEquals("Anatomy", nmcle.first().subject)
        assertEquals("Medicine", pgcee.first().subject)
    }

    @Test
    fun `active mock exam state saves and restores cleanly per user and module`() = runTest {
        val entity = ActiveMockExamEntity(
            sessionId = "sess_1",
            userId = "uid_1",
            moduleId = ExamModule.NMCLE.id,
            configJson = "{}",
            questionsJson = "[]",
            currentIndex = 12,
            selectedAnswersJson = "{\"q1\":2}",
            markedForReviewJson = "[\"q5\"]",
            visitedQuestionIdsJson = "[\"q1\",\"q2\"]",
            remainingSeconds = 3400L,
            startedAtMillis = 1000L,
            lastSavedAtMillis = 2000L
        )
        db.mockExamDao().upsertActiveExam(entity)

        val restored = db.mockExamDao().getActiveExam("uid_1", ExamModule.NMCLE.id)
        assertNotNull(restored)
        assertEquals(12, restored!!.currentIndex)
        assertEquals(3400L, restored.remainingSeconds)
    }

    @Test
    fun `wrong answer notebook upserts cleanly without duplicate rows`() = runTest {
        val id = "uid_1_nmcle_q10"
        val first = WrongQuestionEntity(
            id = id,
            userId = "uid_1",
            moduleId = ExamModule.NMCLE.id,
            questionId = "q10",
            subject = "Pathology",
            chapter = "Inflammation",
            topic = "",
            questionText = "Acute phase reactant?",
            optionsJson = "[\"CRP\",\"Albumin\"]",
            correctIndex = 0,
            lastSelectedIndex = 1,
            wasSkipped = false,
            explanation = "CRP increases in acute inflammation",
            personalNote = "",
            attemptCount = 1,
            lastAttemptedAtMillis = 1000L
        )
        db.progressDao().upsertWrongQuestion(first)
        db.progressDao().upsertWrongQuestion(first.copy(attemptCount = 2, lastAttemptedAtMillis = 2000L))

        val list = db.progressDao().observeWrongQuestions("uid_1", ExamModule.NMCLE.id).first()
        assertEquals(1, list.size)
        assertEquals(2, list.first().attemptCount)
    }
}
