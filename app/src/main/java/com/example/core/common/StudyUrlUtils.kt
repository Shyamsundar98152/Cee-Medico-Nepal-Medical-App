package com.example.core.common

data class ExtractedLinkedImage(
    val url: String,
    val caption: String
)

data class ExtractedTextMedia(
    val displayText: String,
    val linkedImages: List<ExtractedLinkedImage>
)

object StudyUrlUtils {

    private val DRIVE_FILE_REGEX = Regex("""drive\.google\.com/file/d/([^/?#]+)""", RegexOption.IGNORE_CASE)
    private val DRIVE_PARAM_REGEX = Regex("""drive\.google\.com/(?:open|uc|thumbnail)\?(?:[^#]*&)?id=([^&#]+)""", RegexOption.IGNORE_CASE)
    private val MARKDOWN_IMAGE_REGEX = Regex("""!\[([^\]]*)]\((https?://[^\s)]+)\)""", RegexOption.IGNORE_CASE)
    private val BARE_URL_REGEX = Regex("""https?://[^\s<>"')]+""", RegexOption.IGNORE_CASE)
    private val IMAGE_EXT_REGEX = Regex("""\.(png|jpe?g|gif|webp|svg|bmp|avif)(?:[?#].*)?$""", RegexOption.IGNORE_CASE)
    private val IMAGE_HOST_REGEX = Regex(
        """(?:drive\.google\.com/(?:file/d/|open\?|uc\?|thumbnail\?)|i\.imgur\.com|upload\.wikimedia\.org|firebasestorage\.googleapis\.com|storage\.googleapis\.com|images\.unsplash\.com|cdn\.)""",
        RegexOption.IGNORE_CASE
    )
    private val YOUTUBE_ID_REGEX = Regex("""(?:v=|youtu\.be/|youtube\.com/embed/)([A-Za-z0-9_-]{6,})""", RegexOption.IGNORE_CASE)

    fun normalizeImageUrl(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        var value = rawUrl.trim()
            .replace("&amp;", "&", ignoreCase = true)
            .removeSurrounding("'")
            .removeSurrounding("\"")
        if (value.startsWith("//")) value = "https:$value"
        if (!value.startsWith("http://", ignoreCase = true) && !value.startsWith("https://", ignoreCase = true)) {
            return ""
        }

        val driveId = DRIVE_FILE_REGEX.find(value)?.groupValues?.getOrNull(1)
            ?: DRIVE_PARAM_REGEX.find(value)?.groupValues?.getOrNull(1)
        if (!driveId.isNullOrBlank()) {
            return "https://drive.google.com/thumbnail?id=${android.net.Uri.encode(driveId)}&sz=w1600"
        }

        return value.replace(Regex("[),.;]+$"), "")
    }

    fun isLikelyImageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return false
        }
        return IMAGE_EXT_REGEX.containsMatchIn(url) || IMAGE_HOST_REGEX.containsMatchIn(url)
    }

    fun isYouTubeUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.contains("youtube.com", ignoreCase = true) || url.contains("youtu.be", ignoreCase = true)
    }

    fun extractYouTubeId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return YOUTUBE_ID_REGEX.find(url)?.groupValues?.getOrNull(1)
    }

    fun extractLinkedImagesFromText(rawText: String?): ExtractedTextMedia {
        if (rawText.isNullOrBlank()) return ExtractedTextMedia("", emptyList())
        val found = mutableListOf<ExtractedLinkedImage>()
        val seenUrls = mutableSetOf<String>()

        var processed = MARKDOWN_IMAGE_REGEX.replace(rawText) { match ->
            val alt = match.groupValues[1].trim().ifBlank { "Diagram" }
            val norm = normalizeImageUrl(match.groupValues[2])
            if (norm.isNotBlank() && seenUrls.add(norm)) {
                found.add(ExtractedLinkedImage(url = norm, caption = alt))
            }
            ""
        }

        BARE_URL_REGEX.findAll(processed).forEach { match ->
            val clean = match.value.replace(Regex("[.,;!?]+$"), "")
            val norm = normalizeImageUrl(clean)
            if (norm.isNotBlank() && isLikelyImageUrl(norm) && seenUrls.add(norm)) {
                found.add(ExtractedLinkedImage(url = norm, caption = "Linked image"))
            }
        }

        processed = processed.trim()
        return ExtractedTextMedia(
            displayText = processed,
            linkedImages = found
        )
    }
}
