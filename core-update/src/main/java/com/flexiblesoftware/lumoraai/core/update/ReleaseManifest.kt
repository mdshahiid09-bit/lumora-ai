package com.flexiblesoftware.lumoraai.core.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ReleaseManifest(
    val versionName: String,
    val versionCode: Int,
    val mandatory: Boolean,
    val minimumSupportedVersionCode: Int,
    val releaseNotes: String,
    val apkAssetName: String,
    val sha256: String,
    val publishedAt: String,
)

@Serializable
data class GitHubReleaseResponse(
    val tag_name: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val published_at: String = "",
    val assets: List<GitHubReleaseAsset> = emptyList(),
)

@Serializable
data class GitHubReleaseAsset(
    val name: String = "",
    val size: Long = 0L,
    val browser_download_url: String = "",
)

data class ResolvedUpdateInfo(
    val manifest: ReleaseManifest,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val releaseTitle: String,
    val isMandatoryForCurrentApp: Boolean,
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class OptionalUpdateAvailable(val info: ResolvedUpdateInfo) : UpdateCheckResult
    data class MandatoryUpdateRequired(val info: ResolvedUpdateInfo) : UpdateCheckResult
    data class TemporaryNetworkFailure(val reason: String) : UpdateCheckResult
    data class ServiceUnavailable(val reason: String) : UpdateCheckResult
    data object NotConfigured : UpdateCheckResult
}

object ManifestValidator {
    private val sha256Regex = Regex("^[a-fA-F0-9]{64}$")

    fun parseAndValidate(rawJson: String, json: Json): Result<ReleaseManifest> = runCatching {
        val manifest = json.decodeFromString<ReleaseManifest>(rawJson)
        require(manifest.versionName.isNotBlank()) { "versionName is blank" }
        require(manifest.versionCode > 0) { "versionCode must be > 0" }
        require(manifest.minimumSupportedVersionCode >= 1) { "minimumSupportedVersionCode must be >= 1" }
        require(manifest.apkAssetName.endsWith(".apk")) { "apkAssetName must end with .apk" }
        require(sha256Regex.matches(manifest.sha256.trim())) {
            "sha256 must be a valid 64-character hex digest (placeholders are rejected)"
        }
        require(manifest.publishedAt.isNotBlank()) { "publishedAt is blank" }
        manifest
    }
}

object VersionComparator {
    fun isUpdateAvailable(currentVersionCode: Int, remoteVersionCode: Int): Boolean =
        remoteVersionCode > currentVersionCode

    fun isMandatory(currentVersionCode: Int, manifest: ReleaseManifest): Boolean =
        isUpdateAvailable(currentVersionCode, manifest.versionCode) &&
            (manifest.mandatory || currentVersionCode < manifest.minimumSupportedVersionCode)
}
