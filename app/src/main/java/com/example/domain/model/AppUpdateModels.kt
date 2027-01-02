package com.example.domain.model

data class AppUpdateConfig(
    val latestVersionName: String = "",
    val latestVersionCode: Int? = null,
    val downloadUrl: String = DEFAULT_DOWNLOAD_URL,
    val title: String = "App Update Required",
    val message: String = "A newer version of CEE Medico Nepal is available. Please update the app to continue.",
    val releaseNotes: String = "",
    val forceUpdate: Boolean = true
) {
    companion object {
        const val DEFAULT_DOWNLOAD_URL = "https://ceemediconepal.xyz/download"
    }
}

sealed interface AppUpdateStatus {
    data object Checking : AppUpdateStatus
    data object UpToDate : AppUpdateStatus
    data class UpdateAvailable(
        val config: AppUpdateConfig,
        val currentVersionName: String,
        val currentVersionCode: Int
    ) : AppUpdateStatus
    data class CheckUnavailable(val reason: String) : AppUpdateStatus
}

object AppUpdateEvaluator {

    fun normalizeVersionName(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .trim()
            .lowercase()
    }

    fun sanitizeDownloadUrl(rawUrl: String?): String {
        val candidate = rawUrl?.trim().orEmpty()
        return if (
            candidate.startsWith("https://", ignoreCase = true) ||
            candidate.startsWith("http://", ignoreCase = true)
        ) {
            candidate
        } else {
            AppUpdateConfig.DEFAULT_DOWNLOAD_URL
        }
    }

    fun evaluate(
        config: AppUpdateConfig?,
        currentVersionName: String,
        currentVersionCode: Int
    ): AppUpdateStatus {
        if (config == null) return AppUpdateStatus.UpToDate

        val remoteName = normalizeVersionName(config.latestVersionName)
        val localName = normalizeVersionName(currentVersionName)
        val remoteCode = config.latestVersionCode

        if (remoteName.isBlank() && remoteCode == null) {
            return AppUpdateStatus.UpToDate
        }

        val nameMatches = remoteName.isBlank() || remoteName == localName
        val codeMatches = remoteCode == null || remoteCode == currentVersionCode

        return if (nameMatches && codeMatches) {
            AppUpdateStatus.UpToDate
        } else {
            AppUpdateStatus.UpdateAvailable(
                config = config.copy(downloadUrl = sanitizeDownloadUrl(config.downloadUrl)),
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode
            )
        }
    }
}
