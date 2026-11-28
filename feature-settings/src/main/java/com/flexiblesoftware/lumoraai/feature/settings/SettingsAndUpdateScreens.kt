package com.flexiblesoftware.lumoraai.feature.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flexiblesoftware.lumoraai.core.ai.AiModelCatalog
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraGradientButton
import com.flexiblesoftware.lumoraai.core.model.AccentPreset
import com.flexiblesoftware.lumoraai.core.model.ThemeMode
import com.flexiblesoftware.lumoraai.core.model.UpdateChannel
import com.flexiblesoftware.lumoraai.core.update.ResolvedUpdateInfo
import com.flexiblesoftware.lumoraai.core.update.UpdateCheckResult

/** Screen 21: Mandatory Update Screen (Non-bypassable) */
@Composable
fun MandatoryUpdateScreen(
    info: ResolvedUpdateInfo,
    currentVersionCode: Int,
    onOpenVerification: () -> Unit,
    viewModel: SettingsAndUpdateViewModel = hiltViewModel(),
) {
    val flow by viewModel.updateFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val animatedProgress by animateFloatAsState(flow.progress?.progressFraction ?: 0f, label = "updateProgress")

    Scaffold { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
            Text("Required Update Available", style = MaterialTheme.typography.headlineMedium)
            Text("Version ${info.manifest.versionName} (Code ${info.manifest.versionCode}) is required to continue using Lumora AI.", style = MaterialTheme.typography.bodyLarge)
            GlassCard {
                Text("Release Notes", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(info.manifest.releaseNotes, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Text("Download size: ${"%.1f".format(info.apkSizeBytes / (1024f * 1024f))} MB", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }

            if (flow.phase == UpdateFlowPhase.DOWNLOADING || flow.phase == UpdateFlowPhase.VERIFYING) {
                LinearProgressIndicator(progress = { animatedProgress }, modifier = Modifier.fillMaxWidth())
                flow.progress?.let { p ->
                    val dlMb = p.downloadedBytes / (1024f * 1024f)
                    val totMb = p.totalBytes / (1024f * 1024f)
                    val eta = p.etaSeconds?.let { "${it}s remaining" } ?: "calculating..."
                    Text("${(p.progressFraction * 100).toInt()}% • ${"%.1f".format(dlMb)} / ${"%.1f".format(totMb)} MB • ${p.speedBytesPerSec / 1024} KB/s • $eta", style = MaterialTheme.typography.bodyMedium)
                }
                Text(flow.statusDetail, style = MaterialTheme.typography.labelMedium)
            }

            flow.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.weight(1f))

            when (flow.phase) {
                UpdateFlowPhase.READY_TO_INSTALL -> {
                    LumoraGradientButton(
                        text = "Verify & Install Update",
                        icon = Icons.Rounded.VerifiedUser,
                        onClick = {
                            val apk = flow.downloadedApk ?: return@LumoraGradientButton
                            if (!viewModel.installerLauncher.canInstallPackages()) {
                                context.startActivity(viewModel.installerLauncher.createUnknownSourcesPermissionIntent())
                            } else {
                                context.startActivity(viewModel.installerLauncher.createInstallIntent(apk))
                            }
                            onOpenVerification()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                else -> {
                    LumoraGradientButton(
                        text = if (flow.phase == UpdateFlowPhase.ERROR) "Retry Update Download" else "Download & Install v${info.manifest.versionName}",
                        enabled = flow.phase != UpdateFlowPhase.DOWNLOADING && flow.phase != UpdateFlowPhase.VERIFYING,
                        onClick = { viewModel.downloadAndVerifyUpdate(info, currentVersionCode) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Screen 22: Optional Update Screen */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionalUpdateScreen(
    info: ResolvedUpdateInfo,
    currentVersionCode: Int,
    onOpenVerification: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: SettingsAndUpdateViewModel = hiltViewModel(),
) {
    val flow by viewModel.updateFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(topBar = { TopAppBar(title = { Text("Update Available") }) }) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(info.releaseTitle, style = MaterialTheme.typography.headlineMedium)
            Text("Version ${info.manifest.versionName} • ${"%.1f".format(info.apkSizeBytes / (1024f * 1024f))} MB", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            GlassCard { Text(info.manifest.releaseNotes, style = MaterialTheme.typography.bodyMedium) }
            if (flow.phase == UpdateFlowPhase.DOWNLOADING) {
                LinearProgressIndicator(progress = { flow.progress?.progressFraction ?: 0f }, modifier = Modifier.fillMaxWidth())
            }
            flow.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.weight(1f))
            if (flow.phase == UpdateFlowPhase.READY_TO_INSTALL) {
                LumoraGradientButton(
                    text = "Launch System Installer",
                    onClick = {
                        val apk = flow.downloadedApk ?: return@LumoraGradientButton
                        if (!viewModel.installerLauncher.canInstallPackages()) {
                            context.startActivity(viewModel.installerLauncher.createUnknownSourcesPermissionIntent())
                        } else {
                            context.startActivity(viewModel.installerLauncher.createInstallIntent(apk))
                        }
                        onOpenVerification()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LumoraGradientButton(
                    text = "Download Update",
                    onClick = { viewModel.downloadAndVerifyUpdate(info, currentVersionCode) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Later") }
        }
    }
}

/** Screen 23: Update Verification Screen */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateVerificationScreen(
    onRecheckInstalledVersion: () -> Unit,
    onBack: () -> Unit,
    viewModel: SettingsAndUpdateViewModel = hiltViewModel(),
) {
    val flow by viewModel.updateFlow.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text("Update Verification") }) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
            Text("APK Integrity & Installer Status", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = flow.statusDetail.ifBlank { "After confirming installation in Android's system package installer, tap Recheck to verify the updated version." },
                style = MaterialTheme.typography.bodyMedium,
            )
            LumoraGradientButton(text = "Recheck Installed Version", onClick = onRecheckInstalledVersion, modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}

/** Screen 24: Settings Screen */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentVersionName: String,
    currentVersionCode: Int,
    onOpenAbout: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenOptionalUpdate: (ResolvedUpdateInfo) -> Unit,
    onBack: () -> Unit,
    viewModel: SettingsAndUpdateViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val connStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val updateResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()

    var apiKeyInput by remember { mutableStateOf("") }
    var assistantModel by remember(settings.assistantModelId) { mutableStateOf(settings.assistantModelId) }
    var visionModel by remember(settings.imageUnderstandingModelId) { mutableStateOf(settings.imageUnderstandingModelId) }
    var imageModel by remember(settings.imageEditingModelId) { mutableStateOf(settings.imageEditingModelId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                actions = { OutlinedButton(onClick = onBack) { Text("Done") } },
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Appearance
            GlassCard {
                Text("Appearance", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.updateSettings { it.copy(themeMode = mode) } },
                            label = { Text(mode.name) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccentPreset.entries.take(3).forEach { preset ->
                        FilterChip(
                            selected = settings.accentPreset == preset,
                            onClick = { viewModel.updateSettings { it.copy(accentPreset = preset) } },
                            label = { Text(preset.displayName.substringBefore(" ")) },
                        )
                    }
                }
            }

            // AI Settings
            GlassCard {
                Text("Gemini AI Settings", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (viewModel.hasApiKey()) "API Key Status: Configured (Encrypted)" else "API Key Status: Not set",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Enter Gemini API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LumoraGradientButton(
                        text = "Save Key",
                        onClick = {
                            if (apiKeyInput.isNotBlank()) {
                                viewModel.saveApiKey(apiKeyInput)
                                apiKeyInput = ""
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = { viewModel.testGeminiConnection() }, modifier = Modifier.weight(1f)) {
                        Text("Test API")
                    }
                }
                connStatus?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = assistantModel, onValueChange = { assistantModel = it }, label = { Text("Assistant Model (e.g. gemini-3.6-flash)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = visionModel, onValueChange = { visionModel = it }, label = { Text("Image Understanding Model") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = imageModel, onValueChange = { imageModel = it }, label = { Text("Image Editing Model (e.g. gemini-nano-banana-2.1)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.updateSettings {
                            it.copy(
                                assistantModelId = assistantModel,
                                imageUnderstandingModelId = visionModel,
                                imageEditingModelId = imageModel,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save Model Configuration") }

                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Paid Image Quota Warning")
                    Switch(checked = settings.showPaidApiCostWarning, onCheckedChange = { v -> viewModel.updateSettings { it.copy(showPaidApiCostWarning = v) } })
                }
                OutlinedButton(onClick = { viewModel.clearAiHistory() }, modifier = Modifier.fillMaxWidth()) { Text("Clear AI History") }
            }

            // Editor & Download Settings
            GlassCard {
                Text("Editor & Downloads", style = MaterialTheme.typography.titleLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Autosave Recovery")
                    Switch(checked = settings.autosaveEnabled, onCheckedChange = { v -> viewModel.updateSettings { it.copy(autosaveEnabled = v) } })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Haptic Feedback")
                    Switch(checked = settings.hapticFeedbackEnabled, onCheckedChange = { v -> viewModel.updateSettings { it.copy(hapticFeedbackEnabled = v) } })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Download Notifications")
                    Switch(checked = settings.downloadNotificationsEnabled, onCheckedChange = { v -> viewModel.updateSettings { it.copy(downloadNotificationsEnabled = v) } })
                }
                OutlinedButton(onClick = onOpenDownloads, modifier = Modifier.fillMaxWidth()) { Text("Open Download Manager") }
            }

            // Update Settings
            GlassCard {
                Text("Updates (GitHub Releases)", style = MaterialTheme.typography.titleLarge)
                Text("Installed: v$currentVersionName (versionCode $currentVersionCode)", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UpdateChannel.entries.forEach { ch ->
                        FilterChip(
                            selected = settings.updateChannel == ch,
                            onClick = { viewModel.updateSettings { it.copy(updateChannel = ch) } },
                            label = { Text(ch.name) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LumoraGradientButton(
                    text = "Check for Updates Now",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { viewModel.checkForUpdates(currentVersionCode) },
                    modifier = Modifier.fillMaxWidth(),
                )
                updateResult?.let { res ->
                    Spacer(Modifier.height(8.dp))
                    when (res) {
                        is UpdateCheckResult.UpToDate -> Text("You are on the latest release.", color = MaterialTheme.colorScheme.primary)
                        is UpdateCheckResult.NotConfigured -> Text("GitHub repository is not configured yet (edit UpdateConfig.kt).", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        is UpdateCheckResult.TemporaryNetworkFailure -> Text("Network unreachable: ${res.reason}", color = MaterialTheme.colorScheme.error)
                        is UpdateCheckResult.ServiceUnavailable -> Text("Update service unavailable: ${res.reason}", color = MaterialTheme.colorScheme.error)
                        is UpdateCheckResult.OptionalUpdateAvailable -> {
                            OutlinedButton(onClick = { onOpenOptionalUpdate(res.info) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Install Optional Update v${res.info.manifest.versionName}")
                            }
                        }
                        is UpdateCheckResult.MandatoryUpdateRequired -> {
                            Text("Mandatory update v${res.info.manifest.versionName} required.", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            OutlinedButton(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) { Text("About Lumora AI") }
        }
    }
}
