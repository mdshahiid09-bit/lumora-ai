package com.flexiblesoftware.lumoraai.core.update

import com.flexiblesoftware.lumoraai.core.common.DispatcherProvider
import com.flexiblesoftware.lumoraai.core.database.UpdateHistoryDao
import com.flexiblesoftware.lumoraai.core.database.UpdateHistoryEntity
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UpdateCheckManager @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val updateHistoryDao: UpdateHistoryDao,
    private val dispatchers: DispatcherProvider,
) {
    private var lastCheckEpochMs: Long = 0L

    fun shouldRunForegroundCheck(): Boolean =
        System.currentTimeMillis() - lastCheckEpochMs >= UpdateConfig.FOREGROUND_CHECK_COOLDOWN_MS

    suspend fun checkForUpdates(
        currentVersionCode: Int,
        releaseApiUrl: String = UpdateConfig.latestReleaseApiUrl(),
        bypassConfigCheck: Boolean = false,
    ): UpdateCheckResult = withContext(dispatchers.io) {
        if (!bypassConfigCheck && !UpdateConfig.isConfigured()) {
            return@withContext UpdateCheckResult.NotConfigured
        }
        lastCheckEpochMs = System.currentTimeMillis()

        try {
            val request = Request.Builder()
                .url(releaseApiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "LumoraAI-Android-Updater")
                .get()
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.code == 403 || response.code == 429) {
                    return@withContext UpdateCheckResult.ServiceUnavailable("GitHub API rate limit reached. Please retry later.")
                }
                if (response.code == 404) {
                    return@withContext UpdateCheckResult.ServiceUnavailable("No published stable release found.")
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.ServiceUnavailable("Update service returned HTTP ${response.code}.")
                }

                val body = response.body?.string().orEmpty()
                val release = runCatching { json.decodeFromString<GitHubReleaseResponse>(body) }
                    .getOrElse { return@withContext UpdateCheckResult.ServiceUnavailable("Malformed GitHub release response.") }

                if (release.draft || release.prerelease) {
                    return@withContext UpdateCheckResult.UpToDate
                }

                val manifestAsset = release.assets.find { it.name == UpdateConfig.MANIFEST_ASSET_NAME }
                    ?: return@withContext UpdateCheckResult.ServiceUnavailable("Release manifest '${UpdateConfig.MANIFEST_ASSET_NAME}' is missing from the release.")

                val manifestRaw = fetchText(manifestAsset.browser_download_url)
                    ?: return@withContext UpdateCheckResult.TemporaryNetworkFailure("Unable to download release manifest.")

                val manifest = ManifestValidator.parseAndValidate(manifestRaw, json)
                    .getOrElse { err ->
                        return@withContext UpdateCheckResult.ServiceUnavailable("Invalid release manifest: ${err.message}")
                    }

                val apkAsset = release.assets.find { it.name == manifest.apkAssetName }
                    ?: return@withContext UpdateCheckResult.ServiceUnavailable("APK asset '${manifest.apkAssetName}' not found in release.")

                val hasUpdate = VersionComparator.isUpdateAvailable(currentVersionCode, manifest.versionCode)
                val isMandatory = VersionComparator.isMandatory(currentVersionCode, manifest)

                updateHistoryDao.insert(
                    UpdateHistoryEntity(
                        id = UUID.randomUUID().toString(),
                        versionName = manifest.versionName,
                        versionCode = manifest.versionCode,
                        mandatory = isMandatory,
                        status = when {
                            isMandatory -> "MANDATORY_AVAILABLE"
                            hasUpdate -> "OPTIONAL_AVAILABLE"
                            else -> "UP_TO_DATE"
                        },
                        checkedAtEpochMs = System.currentTimeMillis(),
                    )
                )

                if (!hasUpdate) return@withContext UpdateCheckResult.UpToDate

                val resolved = ResolvedUpdateInfo(
                    manifest = manifest,
                    apkDownloadUrl = apkAsset.browser_download_url,
                    apkSizeBytes = apkAsset.size,
                    releaseTitle = release.name.ifBlank { "Lumora AI ${manifest.versionName}" },
                    isMandatoryForCurrentApp = isMandatory,
                )
                if (isMandatory) {
                    UpdateCheckResult.MandatoryUpdateRequired(resolved)
                } else {
                    UpdateCheckResult.OptionalUpdateAvailable(resolved)
                }
            }
        } catch (e: IOException) {
            UpdateCheckResult.TemporaryNetworkFailure("Network unreachable: ${e.message}")
        } catch (e: Exception) {
            UpdateCheckResult.ServiceUnavailable("Update check error: ${e.message}")
        }
    }

    private fun fetchText(url: String): String? {
        return runCatching {
            val req = Request.Builder().url(url).get().build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }
}
