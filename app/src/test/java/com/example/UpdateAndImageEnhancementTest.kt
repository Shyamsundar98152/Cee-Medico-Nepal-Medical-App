package com.example

import com.example.core.common.StudyUrlUtils
import com.example.domain.model.AppUpdateConfig
import com.example.domain.model.AppUpdateEvaluator
import com.example.domain.model.AppUpdateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdateAndImageEnhancementTest {

    @Test
    fun `version evaluator returns UpToDate when versionName and versionCode match`() {
        val cfg = AppUpdateConfig(latestVersionName = "v1.0.0", latestVersionCode = 1)
        val result = AppUpdateEvaluator.evaluate(cfg, currentVersionName = "1.0.0", currentVersionCode = 1)
        assertEquals(AppUpdateStatus.UpToDate, result)
    }

    @Test
    fun `version evaluator returns UpdateAvailable when versionName differs`() {
        val cfg = AppUpdateConfig(
            latestVersionName = "1.0.2",
            downloadUrl = "https://ceemediconepal.xyz/download",
            forceUpdate = true
        )
        val result = AppUpdateEvaluator.evaluate(cfg, currentVersionName = "1.0.0", currentVersionCode = 1)
        assertTrue(result is AppUpdateStatus.UpdateAvailable)
        val avail = result as AppUpdateStatus.UpdateAvailable
        assertEquals("https://ceemediconepal.xyz/download", avail.config.downloadUrl)
        assertTrue(avail.config.forceUpdate)
    }

    @Test
    fun `version evaluator falls back to default download url when invalid`() {
        val cfg = AppUpdateConfig(latestVersionName = "2.0.0", downloadUrl = "javascript:alert(1)")
        val result = AppUpdateEvaluator.evaluate(cfg, currentVersionName = "1.0.0", currentVersionCode = 1)
        val avail = result as AppUpdateStatus.UpdateAvailable
        assertEquals(AppUpdateConfig.DEFAULT_DOWNLOAD_URL, avail.config.downloadUrl)
    }

    @Test
    fun `version evaluator returns UpToDate when no remote version configured`() {
        assertEquals(
            AppUpdateStatus.UpToDate,
            AppUpdateEvaluator.evaluate(null, "1.0.0", 1)
        )
        assertEquals(
            AppUpdateStatus.UpToDate,
            AppUpdateEvaluator.evaluate(AppUpdateConfig(), "1.0.0", 1)
        )
    }

    @Test
    fun `image utils handles dropbox github html img tags spaces and data uris`() {
        assertEquals(
            "https://www.dropbox.com/s/abc123/chest.png?raw=1",
            StudyUrlUtils.normalizeImageUrl("https://www.dropbox.com/s/abc123/chest.png?dl=0")
        )
        assertEquals(
            "https://raw.githubusercontent.com/user/repo/main/img/ecg.png",
            StudyUrlUtils.normalizeImageUrl("https://github.com/user/repo/blob/main/img/ecg.png")
        )
        assertEquals(
            "https://ceemediconepal.xyz/uploads/my%20diagram.png",
            StudyUrlUtils.normalizeImageUrl("https:\\/\\/ceemediconepal.xyz\\/uploads\\/my diagram.png")
        )

        val htmlSample = """See lesion: <img src="https://i.ibb.co/xyz/rash.jpg" alt="Dermatology Rash" />"""
        val extracted = StudyUrlUtils.extractLinkedImagesFromText(htmlSample)
        assertEquals(1, extracted.linkedImages.size)
        assertEquals("Dermatology Rash", extracted.linkedImages[0].caption)
        assertEquals("https://i.ibb.co/xyz/rash.jpg", extracted.linkedImages[0].url)

        val driveCandidates = StudyUrlUtils.buildImageCandidates("https://drive.google.com/file/d/DriveAbc/view")
        assertTrue(driveCandidates.contains("https://drive.usercontent.google.com/download?id=DriveAbc&export=view"))
        assertTrue(driveCandidates.contains("https://lh3.googleusercontent.com/d/DriveAbc=w1600"))

        val dataUri = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+X2ZkAAAAASUVORK5CYII="
        assertTrue(StudyUrlUtils.isDataImageUri(dataUri))
        assertTrue(StudyUrlUtils.isLikelyImageUrl(dataUri))
        assertNotNull(StudyUrlUtils.decodeDataImageUri(dataUri))
        assertFalse(StudyUrlUtils.isDataImageUri("https://example.com/a.png"))
    }
}
