package com.flexiblesoftware.lumoraai.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flexiblesoftware.lumoraai.core.ai.GeminiAssistantEngine
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.database.AiHistoryDao
import com.flexiblesoftware.lumoraai.core.database.SecureApiKeyStore
import com.flexiblesoftware.lumoraai.core.database.SettingsRepository
import com.flexiblesoftware.lumoraai.core.database.UpdateHistoryDao
import com.flexiblesoftware.lumoraai.core.database.UpdateHistoryEntity
import com.flexiblesoftware.lumoraai.core.download.DownloadManagerRepository
import com.flexiblesoftware.lumoraai.core.download.DownloadProgressSnapshot
import com.flexiblesoftware.lumoraai.core.model.AppSettings
import com.flexiblesoftware.lumoraai.core.update.ApkInstallerLauncher
import com.flexiblesoftware.lumoraai.core.update.ApkIntegrityValidator
import com.flexiblesoftware.lumoraai.core.update.ResolvedUpdateInfo
import com.flexiblesoftware.lumoraai.core.update.UpdateCheckManager
import com.flexiblesoftware.lumoraai.core.update.UpdateCheckResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

enum class UpdateFlowPhase { IDLE, DOWNLOADING, VERIFYING, READY_TO_INSTALL, ERROR }

data class UpdateFlowUiState(
    val phase: UpdateFlowPhase = UpdateFlowPhase.IDLE,
    val progress: DownloadProgressSnapshot? = null,
    val downloadedApk: File? = null,
    val error: String? = null,
    val statusDetail: String = "",
)

@HiltViewModel
class SettingsAndUpdateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val apiKeyStore: SecureApiKeyStore,
    private val assistantEngine: GeminiAssistantEngine,
    private val aiHistoryDao: AiHistoryDao,
    private val updateCheckManager: UpdateCheckManager,
    private val downloadRepository: DownloadManagerRepository,
    private val apkValidator: ApkIntegrityValidator,
    val installerLauncher: ApkInstallerLauncher,
    updateHistoryDao: UpdateHistoryDao,
) : ViewModel() {

    val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val updateHistory: StateFlow<List<UpdateHistoryEntity>> =
        updateHistoryDao.observeRecent().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _connectionStatus = MutableStateFlow<String?>(null)
    val connectionStatus: StateFlow<String?> = _connectionStatus.asStateFlow()

    private val _updateCheckResult = MutableStateFlow<UpdateCheckResult?>(null)
    val updateCheckResult: StateFlow<UpdateCheckResult?> = _updateCheckResult.asStateFlow()

    private val _updateFlow = MutableStateFlow(UpdateFlowUiState())
    val updateFlow: StateFlow<UpdateFlowUiState> = _updateFlow.asStateFlow()

    fun hasApiKey(): Boolean = apiKeyStore.hasApiKey()

    fun saveApiKey(key: String) {
        apiKeyStore.saveGeminiApiKey(key)
        _connectionStatus.value = "API key saved securely in encrypted storage."
    }

    fun clearApiKey() {
        apiKeyStore.clearGeminiApiKey()
        _connectionStatus.value = "API key cleared."
    }

    fun testGeminiConnection() {
        viewModelScope.launch {
            _connectionStatus.value = "Testing Gemini API connection..."
            _connectionStatus.value = when (val res = assistantEngine.testConnection()) {
                is AppResult.Success -> res.data
                is AppResult.Error -> "Connection failed: ${res.message}"
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepository.updateSettings(transform) }
    }

    fun clearAiHistory() {
        viewModelScope.launch { aiHistoryDao.clearAll() }
    }

    fun checkForUpdates(currentVersionCode: Int) {
        viewModelScope.launch {
            _updateCheckResult.value = updateCheckManager.checkForUpdates(currentVersionCode)
        }
    }

    fun downloadAndVerifyUpdate(info: ResolvedUpdateInfo, currentVersionCode: Int) {
        viewModelScope.launch {
            val dest = File(File(context.cacheDir, "updates").apply { mkdirs() }, info.manifest.apkAssetName)
            _updateFlow.value = UpdateFlowUiState(phase = UpdateFlowPhase.DOWNLOADING, statusDetail = "Downloading ${info.manifest.apkAssetName}...")
            val dl = downloadRepository.downloadFile(
                title = "Lumora AI v${info.manifest.versionName}",
                url = info.apkDownloadUrl,
                destinationFile = dest,
                isAppUpdate = true,
                expectedSha256 = info.manifest.sha256,
                onProgress = { snap ->
                    _updateFlow.value = _updateFlow.value.copy(progress = snap)
                },
            )
            when (dl) {
                is AppResult.Error -> _updateFlow.value = UpdateFlowUiState(phase = UpdateFlowPhase.ERROR, error = dl.message)
                is AppResult.Success -> {
                    _updateFlow.value = _updateFlow.value.copy(
                        phase = UpdateFlowPhase.VERIFYING,
                        downloadedApk = dl.data,
                        statusDetail = "Verifying SHA-256 checksum, package ID, version, and signing certificate...",
                    )
                    when (val valid = apkValidator.validateApk(dl.data, info.manifest.sha256, currentVersionCode)) {
                        is AppResult.Success -> _updateFlow.value = _updateFlow.value.copy(
                            phase = UpdateFlowPhase.READY_TO_INSTALL,
                            downloadedApk = dl.data,
                            statusDetail = "APK verified. Ready to launch Android package installer.",
                        )
                        is AppResult.Error -> {
                            dl.data.delete()
                            _updateFlow.value = UpdateFlowUiState(phase = UpdateFlowPhase.ERROR, error = valid.message)
                        }
                    }
                }
            }
        }
    }
}
