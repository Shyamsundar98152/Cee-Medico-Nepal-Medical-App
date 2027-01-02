package com.example.core.common

import android.net.Uri
import android.util.Base64

data class ExtractedLinkedImage(
    val url: String,
    val caption: String
)

data class ExtractedTextMedia(
    val displayText: String,
    val linkedImages: List<ExtractedLinkedImage>
)

object StudyUrlUtils {

    private const val WEBSITE_ORIGIN = "https://ceemediconepal.xyz"
    private val DRIVE_FILE_REGEX = Regex("""drive\.google\.com/file/d/([^/?#]+)""", RegexOption.IGNORE_CASE)
    private val DRIVE_PARAM_REGEX = Regex("""drive\.google\.com/(?:open|uc|thumbnail)\?(?:[^#]*&)?id=([^&#]+)""", RegexOption.IGNORE_CASE)
    private val DRIVE_USERCONTENT_REGEX = Regex("""drive\.usercontent\.google\.com/download\?(?:[^#]*&)?id=([^&#]+)""", RegexOption.IGNORE_CASE)
    private val GOOGLE_USERCONTENT_DRIVE_REGEX = Regex("""lh3\.googleusercontent\.com/(?:u/\d+/)?d/([^/?#=]+)""", RegexOption.IGNORE_CASE)
    private val GS_URI_REGEX = Regex("""^gs://([^/]+)/(.+)$""", RegexOption.IGNORE_CASE)
    private val GITHUB_BLOB_REGEX = Regex("""^https?://github\.com/([^/]+)/([^/]+)/blob/(.+)$""", RegexOption.IGNORE_CASE)
    private val DROPBOX_REGEX = Regex("""^https?://(?:www\.)?dropbox\.com/(.+)$""", RegexOption.IGNORE_CASE)
    private val MARKDOWN_IMAGE_REGEX = Regex("""!\[([^\]]*)]\((https?://[^\s)]+|data:image/[^\s)]+)\)""", RegexOption.IGNORE_CASE)
    private val HTML_IMG_REGEX = Regex(
        """<img\b[^>]*?\bsrc\s*=\s*["']([^"']+)["'][^>]*?>""",
        RegexOption.IGNORE_CASE
    )
    private val HTML_ALT_REGEX = Regex("""\balt\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val BARE_URL_REGEX = Regex("""https?://[^\s<>"')]+""", RegexOption.IGNORE_CASE)
    private val IMAGE_EXT_REGEX = Regex("""\.(png|jpe?g|gif|webp|svg|bmp|avif)(?:[?#].*)?$""", RegexOption.IGNORE_CASE)
    private val IMAGE_HOST_REGEX = Regex(
        """(?:drive\.google\.com/(?:file/d/|open\?|uc\?|thumbnail\?)|drive\.usercontent\.google\.com/download|lh3\.googleusercontent\.com|i\.imgur\.com|imgur\.com/a/|i\.ibb\.co|i\.postimg\.cc|res\.cloudinary\.com|raw\.githubusercontent\.com|dl\.dropboxusercontent\.com|dropbox\.com/s/|upload\.wikimedia\.org|commons\.wikimedia\.org|firebasestorage\.googleapis\.com|storage\.googleapis\.com|images\.unsplash\.com|ceemediconepal\.xyz/(?:img|images|uploads)|cdn\.)""",
        RegexOption.IGNORE_CASE
    )
    private val YOUTUBE_ID_REGEX = Regex("""(?:v=|youtu\.be/|youtube\.com/embed/)([A-Za-z0-9_-]{6,})""", RegexOption.IGNORE_CASE)

    fun extractGoogleDriveId(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        return DRIVE_FILE_REGEX.find(rawUrl)?.groupValues?.getOrNull(1)
            ?: DRIVE_PARAM_REGEX.find(rawUrl)?.groupValues?.getOrNull(1)
            ?: DRIVE_USERCONTENT_REGEX.find(rawUrl)?.groupValues?.getOrNull(1)
            ?: GOOGLE_USERCONTENT_DRIVE_REGEX.find(rawUrl)?.groupValues?.getOrNull(1)
    }

    fun isDataImageUri(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        return rawUrl.trim().startsWith("data:image/", ignoreCase = true)
    }

    fun decodeDataImageUri(rawUrl: String?): ByteArray? {
        if (!isDataImageUri(rawUrl)) return null
        return try {
            val trimmed = rawUrl!!.trim()
            val commaIndex = trimmed.indexOf(',')
            if (commaIndex <= 0 || commaIndex >= trimmed.lastIndex) return null
            val meta = trimmed.substring(0, commaIndex)
            val dataPart = trimmed.substring(commaIndex + 1).replace("\\s+".toRegex(), "")
            if (meta.contains(";base64", ignoreCase = true)) {
                Base64.decode(dataPart, Base64.DEFAULT)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun normalizeImageUrl(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        var value = rawUrl.trim()
            .replace("\\/", "/")
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&#38;", "&", ignoreCase = true)
            .replace("&#x2F;", "/", ignoreCase = true)
            .replace("&#x3D;", "=", ignoreCase = true)
            .removeSurrounding("'")
            .removeSurrounding("\"")
            .trim()

        if (isDataImageUri(value)) {
            return value
        }

        if (value.startsWith("//")) {
            value = "https:$value"
        } else if (value.startsWith("/")) {
            value = "$WEBSITE_ORIGIN$value"
        } else {
            val gsMatch = GS_URI_REGEX.find(value)
            if (gsMatch != null) {
                val bucket = gsMatch.groupValues[1]
                val objectPath = Uri.encode(gsMatch.groupValues[2])
                return "https://firebasestorage.googleapis.com/v0/b/$bucket/o/$objectPath?alt=media"
            }
        }
        if (!value.startsWith("http://", ignoreCase = true) && !value.startsWith("https://", ignoreCase = true)) {
            return ""
        }

        val driveId = extractGoogleDriveId(value)
        if (!driveId.isNullOrBlank()) {
            return "https://drive.google.com/thumbnail?id=${Uri.encode(driveId)}&sz=w1600"
        }

        val ghMatch = GITHUB_BLOB_REGEX.find(value)
        if (ghMatch != null) {
            val owner = ghMatch.groupValues[1]
            val repo = ghMatch.groupValues[2]
            val rest = ghMatch.groupValues[3]
            return "https://raw.githubusercontent.com/$owner/$repo/$rest".replace(" ", "%20")
        }

        if (DROPBOX_REGEX.containsMatchIn(value)) {
            value = when {
                value.contains("dl=0", ignoreCase = true) -> value.replace(Regex("dl=0", RegexOption.IGNORE_CASE), "raw=1")
                value.contains("raw=1", ignoreCase = true) -> value
                value.contains("?") -> "$value&raw=1"
                else -> "$value?raw=1"
            }
        }

        return value
            .replace(Regex("[),.;]+$"), "")
            .replace(" ", "%20")
    }

    /**
     * Builds an ordered list of candidate image URLs so Google Drive links, http:// links,
     * Dropbox/GitHub links, and explicit fallback URLs cascade automatically when online.
     */
    fun buildImageCandidates(rawUrl: String?, fallbackUrl: String? = null): List<String> {
        val candidates = LinkedHashSet<String>()

        fun addFor(input: String?) {
            val norm = normalizeImageUrl(input)
            if (norm.isBlank()) return
            if (isDataImageUri(norm)) {
                candidates.add(norm)
                return
            }
            if (norm.startsWith("http://", ignoreCase = true)) {
                candidates.add("https://" + norm.removePrefix("http://").removePrefix("HTTP://"))
            }
            candidates.add(norm)

            val driveId = extractGoogleDriveId(input) ?: extractGoogleDriveId(norm)
            if (!driveId.isNullOrBlank()) {
                val encodedId = Uri.encode(driveId)
                candidates.add("https://drive.google.com/thumbnail?id=$encodedId&sz=w1600")
                candidates.add("https://lh3.googleusercontent.com/d/$encodedId=w1600")
                candidates.add("https://drive.google.com/uc?export=view&id=$encodedId")
                candidates.add("https://drive.usercontent.google.com/download?id=$encodedId&export=view")
            }

            if (input != null) {
                val rawTrimmed = input.trim()
                    .replace("\\/", "/")
                    .replace("&amp;", "&", ignoreCase = true)
                    .replace(" ", "%20")
                if (rawTrimmed.startsWith("https://", true) || rawTrimmed.startsWith("http://", true)) {
                    if (driveId.isNullOrBlank() && rawTrimmed != norm) {
                        candidates.add(rawTrimmed)
                    }
                }
            }
        }

        addFor(rawUrl)
        addFor(fallbackUrl)
        return candidates.toList()
    }

    fun isLikelyImageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (isDataImageUri(url)) return true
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

        var processed = HTML_IMG_REGEX.replace(rawText) { match ->
            val tag = match.value
            val src = match.groupValues[1]
            val alt = HTML_ALT_REGEX.find(tag)?.groupValues?.getOrNull(1)?.trim().orEmpty().ifBlank { "Diagram" }
            val norm = normalizeImageUrl(src)
            if (norm.isNotBlank() && seenUrls.add(norm)) {
                found.add(ExtractedLinkedImage(url = norm, caption = alt))
            }
            ""
        }

        processed = MARKDOWN_IMAGE_REGEX.replace(processed) { match ->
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
