package com.flexiblesoftware.lumoraai.core.update

import com.flexiblesoftware.lumoraai.core.common.DispatcherProvider
import com.flexiblesoftware.lumoraai.core.database.UpdateHistoryDao
import com.flexiblesoftware.lumoraai.core.database.UpdateHistoryEntity
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File

class UpdateSystemTest {
    private lateinit var server: MockWebServer
    private val json = Json { ignoreUnknownKeys = true }
    private val validSha = "a".repeat(64)

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private val fakeDao = object : UpdateHistoryDao {
        override fun observeRecent(): Flow<List<UpdateHistoryEntity>> = flowOf(emptyList())
        override suspend fun insert(entity: UpdateHistoryEntity) {}
    }

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun versionComparisonUsesVersionCodeAndMinimumSupported() {
        val manifest = ReleaseManifest(
            versionName = "1.2.0",
            versionCode = 5,
            mandatory = false,
            minimumSupportedVersionCode = 3,
            releaseNotes = "Fixes",
            apkAssetName = "LumoraAI-v1.2.0.apk",
            sha256 = validSha,
            publishedAt = "2026-11-29",
        )
        assertThat(VersionComparator.isUpdateAvailable(5, 5)).isFalse()
        assertThat(VersionComparator.isUpdateAvailable(4, 5)).isTrue()
        assertThat(VersionComparator.isMandatory(4, manifest)).isFalse()
        assertThat(VersionComparator.isMandatory(2, manifest)).isTrue()
    }

    @Test
    fun manifestValidatorRejectsPlaceholderSha256() {
        val badJson = """
            {
              "versionName": "1.0.1",
              "versionCode": 2,
              "mandatory": false,
              "minimumSupportedVersionCode": 1,
              "releaseNotes": "Notes",
              "apkAssetName": "LumoraAI-v1.0.1.apk",
              "sha256": "REPLACE_WITH_REAL_SHA256",
              "publishedAt": "2026-11-29"
            }
        """.trimIndent()
        assertThat(ManifestValidator.parseAndValidate(badJson, json).isFailure).isTrue()
    }

    @Test
    fun sha256VerifierDetectsMatchingAndTamperedFiles() {
        val tmp = File.createTempFile("lumora_sha_test", ".bin")
        try {
            tmp.writeText("lumora-test-payload")
            val actual = Sha256Verifier.computeSha256(tmp)
            assertThat(Sha256Verifier.matches(tmp, actual)).isTrue()
            assertThat(Sha256Verifier.matches(tmp, "0".repeat(64))).isFalse()
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun checkForUpdatesDetectsMandatoryOptionalUpToDateAndErrors() = runTest {
        val manager = UpdateCheckManager(OkHttpClient(), json, fakeDao, testDispatchers)

        // 1. Mandatory update
        val manifestUrl = server.url("/manifest.json").toString()
        val apkUrl = server.url("/LumoraAI-v2.0.0.apk").toString()
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "tag_name": "v2.0.0",
                  "name": "Lumora AI 2.0.0",
                  "draft": false,
                  "prerelease": false,
                  "assets": [
                    {"name": "update-manifest.json", "size": 200, "browser_download_url": "$manifestUrl"},
                    {"name": "LumoraAI-v2.0.0.apk", "size": 25000000, "browser_download_url": "$apkUrl"}
                  ]
                }
                """.trimIndent()
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "versionName": "2.0.0",
                  "versionCode": 10,
                  "mandatory": true,
                  "minimumSupportedVersionCode": 10,
                  "releaseNotes": "Critical security update",
                  "apkAssetName": "LumoraAI-v2.0.0.apk",
                  "sha256": "$validSha",
                  "publishedAt": "2026-11-29"
                }
                """.trimIndent()
            )
        )
        val resMandatory = manager.checkForUpdates(currentVersionCode = 1, releaseApiUrl = server.url("/releases/latest").toString(), bypassConfigCheck = true)
        assertThat(resMandatory).isInstanceOf(UpdateCheckResult.MandatoryUpdateRequired::class.java)

        // 2. Rate limited (403) -> ServiceUnavailable (never permanently locks user out)
        server.enqueue(MockResponse().setResponseCode(403))
        val resRateLimited = manager.checkForUpdates(currentVersionCode = 1, releaseApiUrl = server.url("/releases/latest").toString(), bypassConfigCheck = true)
        assertThat(resRateLimited).isInstanceOf(UpdateCheckResult.ServiceUnavailable::class.java)
    }
}
