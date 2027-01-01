package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.StudyUrlUtils
import com.example.core.common.TimeProvider
import com.example.core.database.AppDatabase
import com.example.core.database.CachedStudyCardEntity
import com.example.core.datastore.AccentPreset
import com.example.domain.model.AccessControlEvaluator
import com.example.domain.model.AccountStatus
import com.example.domain.model.StudyCard
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudyCardsAndWebsiteParityTest {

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
    fun `google drive links normalize to high-res thumbnail URL`() {
        val shareUrl = "https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQr/view?usp=sharing"
        val openUrl = "https://drive.google.com/open?id=1AbCdEfGhIjKlMnOpQr"
        val ucUrl = "https://drive.google.com/uc?export=view&id=1AbCdEfGhIjKlMnOpQr"

        val expected = "https://drive.google.com/thumbnail?id=1AbCdEfGhIjKlMnOpQr&sz=w1600"
        assertEquals(expected, StudyUrlUtils.normalizeImageUrl(shareUrl))
        assertEquals(expected, StudyUrlUtils.normalizeImageUrl(openUrl))
        assertEquals(expected, StudyUrlUtils.normalizeImageUrl(ucUrl))
    }

    @Test
    fun `youtube urls and inline markdown images are extracted cleanly`() {
        assertTrue(StudyUrlUtils.isYouTubeUrl("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", StudyUrlUtils.extractYouTubeId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))

        val text = "Refer to ![ECG Lead II](https://cdn.example.com/ecg.png) and https://drive.google.com/file/d/XYZ12345/view"
        val extracted = StudyUrlUtils.extractLinkedImagesFromText(text)
        assertEquals(2, extracted.linkedImages.size)
        assertEquals("ECG Lead II", extracted.linkedImages[0].caption)
        assertEquals("https://cdn.example.com/ecg.png", extracted.linkedImages[0].url)
        assertEquals("https://drive.google.com/thumbnail?id=XYZ12345&sz=w1600", extracted.linkedImages[1].url)
    }

    @Test
    fun `effectivePublicName never leaks raw email and caps at 24 chars`() {
        val profileWithPublic = UserProfile(
            uid = "u1",
            name = "Dr. Sita Gurung",
            publicName = "Dr. Sita G.",
            email = "sita@example.com"
        )
        assertEquals("Dr. Sita G.", profileWithPublic.effectivePublicName())

        val profileWithEmailAsName = UserProfile(
            uid = "u2",
            name = "avik96045@gmail.com",
            publicName = "",
            email = "avik96045@gmail.com"
        )
        assertFalse(profileWithEmailAsName.effectivePublicName().contains("@"))
        assertEquals("avik96045", profileWithEmailAsName.effectivePublicName())

        val longNameProfile = UserProfile(
            uid = "u3",
            publicName = "VeryLongMedicalStudentDisplayNameExceedingLimit"
        )
        assertEquals(24, longNameProfile.effectivePublicName().length)
    }

    @Test
    fun `study cards cache stays global independent of course`() = runTest {
        db.studyCardDao().upsertAll(
            listOf(
                CachedStudyCardEntity(
                    compositeId = "global_Anatomy_Thorax_Heart",
                    id = "Anatomy_Thorax_Heart",
                    moduleId = StudyCard.GLOBAL_MODULE_ID,
                    subject = "Anatomy",
                    chapter = "Thorax",
                    topic = "Heart",
                    title = "Heart Valves & Auscultation",
                    payloadJson = "{}",
                    cachedAtMillis = 5000L
                )
            )
        )

        val globalCards = db.studyCardDao().observeAll().first()
        assertEquals(1, globalCards.size)
        assertEquals("global", globalCards.first().moduleId)
    }

    @Test
    fun `accent presets cover all 7 website color themes including legacy aliases`() {
        assertEquals(7, AccentPreset.entries.size)
        assertEquals(AccentPreset.DEFAULT, AccentPreset.fromStored("OCEAN_BLUE"))
        assertEquals(AccentPreset.EMERALD, AccentPreset.fromStored("MEDICAL_TEAL"))
        assertEquals(AccentPreset.MIDNIGHT, AccentPreset.fromStored("INDIGO_NAVY"))
        assertEquals(AccentPreset.HIGH_CONTRAST, AccentPreset.fromStored("HIGH_CONTRAST"))
    }

    @Test
    fun `active subscription status grants premium access`() {
        val eval = AccessControlEvaluator.evaluate(
            UserProfile(uid = "u9", subscriptionStatus = "active", subscriptionExpiresAtMillis = 0L),
            object : TimeProvider { override fun nowMillis() = 1_000_000L }
        )
        assertEquals(AccountStatus.PREMIUM, eval.status)
        assertTrue(eval.canAccessPremiumContent)
    }

    @Test
    fun `buildImageCandidates provides Drive fallbacks, https upgrade, relative origin, and fallbackUrl`() {
        val driveCandidates = StudyUrlUtils.buildImageCandidates(
            rawUrl = "https://drive.google.com/file/d/DriveId123/view",
            fallbackUrl = "https://ceemediconepal.xyz/custom-endpoint/diagram"
        )
        assertEquals("https://drive.google.com/thumbnail?id=DriveId123&sz=w1600", driveCandidates[0])
        assertTrue(driveCandidates.contains("https://lh3.googleusercontent.com/d/DriveId123=w1600"))
        assertTrue(driveCandidates.contains("https://drive.google.com/uc?export=view&id=DriveId123"))
        assertTrue(driveCandidates.contains("https://ceemediconepal.xyz/custom-endpoint/diagram"))

        val httpCandidates = StudyUrlUtils.buildImageCandidates("http://example.com/heart.png")
        assertEquals("https://example.com/heart.png", httpCandidates[0])
        assertEquals("http://example.com/heart.png", httpCandidates[1])

        assertEquals(
            "https://ceemediconepal.xyz/images/ecg.png",
            StudyUrlUtils.normalizeImageUrl("/images/ecg.png")
        )
    }
}
