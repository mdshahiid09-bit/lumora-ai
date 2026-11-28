package com.flexiblesoftware.lumoraai.feature.aieditor

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.flexiblesoftware.lumoraai.core.ai.GeminiImageEditEngine
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.database.AiHistoryDao
import com.flexiblesoftware.lumoraai.core.database.AiHistoryEntity
import com.flexiblesoftware.lumoraai.core.database.SettingsRepository
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraEmptyState
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraGradientButton
import com.flexiblesoftware.lumoraai.core.editor.BitmapMemoryManager
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.ui.BeforeAfterComparisonSlider
import com.flexiblesoftware.lumoraai.core.ui.PaidApiCostWarningDialog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AiEditorUiState(
    val isGenerating: Boolean = false,
    val sourceBitmap: Bitmap? = null,
    val resultBitmap: Bitmap? = null,
    val commentary: String? = null,
    val error: String? = null,
)

@HiltViewModel
class AiPhotoEditorViewModel @Inject constructor(
    private val imageEditEngine: GeminiImageEditEngine,
    private val session: EditorSessionController,
    private val bitmapMemoryManager: BitmapMemoryManager,
    private val aiHistoryDao: AiHistoryDao,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiEditorUiState())
    val uiState: StateFlow<AiEditorUiState> = _uiState.asStateFlow()

    val settings = settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val history: StateFlow<List<AiHistoryEntity>> =
        aiHistoryDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeJob: Job? = null

    fun runAiEdit(prompt: String, operationType: String = "PROMPT_EDIT") {
        val src = session.renderPreviewBitmap(1024)
        if (src == null) {
            _uiState.value = _uiState.value.copy(error = "Open or create a project with an image first.")
            return
        }
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.value = AiEditorUiState(isGenerating = true, sourceBitmap = src)
            when (val res = imageEditEngine.editImage(src, prompt, operationType, session.state.value.document?.projectId)) {
                is AppResult.Success -> _uiState.value = AiEditorUiState(
                    isGenerating = false,
                    sourceBitmap = src,
                    resultBitmap = res.data.editedBitmap,
                    commentary = res.data.commentary,
                )
                is AppResult.Error -> _uiState.value = AiEditorUiState(
                    isGenerating = false,
                    sourceBitmap = src,
                    error = res.message,
                )
            }
        }
    }

    fun cancelGeneration() {
        activeJob?.cancel()
        _uiState.value = _uiState.value.copy(isGenerating = false, error = "Generation cancelled.")
    }

    fun applyResultToProject(onApplied: () -> Unit) {
        val result = _uiState.value.resultBitmap ?: return
        val doc = session.state.value.document ?: return
        viewModelScope.launch {
            when (val saved = bitmapMemoryManager.saveBitmapToProjectAsset(result, doc.projectId, prefix = "ai_edit")) {
                is AppResult.Success -> {
                    session.addImageLayer(saved.data, "AI Edited Layer")
                    session.save()
                    onApplied()
                }
                is AppResult.Error -> _uiState.value = _uiState.value.copy(error = saved.message)
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch { aiHistoryDao.clearAll() }
    }
}

/** Screen 6: AI Photo Editor */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiPhotoEditorScreen(
    onOpenHistory: () -> Unit,
    onAppliedToManualEditor: () -> Unit,
    onBack: () -> Unit,
    viewModel: AiPhotoEditorViewModel = hiltViewModel(),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var prompt by remember { mutableStateOf("") }
    var showCostDialog by remember { mutableStateOf(false) }

    val presets = listOf(
        "Change Sky" to "Replace the sky with a dramatic golden hour sunset with soft warm clouds",
        "Relight Studio" to "Relight the subject with soft studio key lighting and natural realistic shadows",
        "Photo Restore" to "Restore clarity, remove scratches and noise, enhance natural colors while keeping authenticity",
        "Product Shot" to "Place the product on a clean reflective studio plinth with balanced commercial lighting",
        "Portrait Pro" to "Subtle natural skin retouching, balanced portrait lighting, soft background bokeh",
        "Outpaint" to "Expand the scene naturally beyond the original frame boundaries with seamless environment continuation",
    )

    if (showCostDialog) {
        PaidApiCostWarningDialog(
            modelId = settings?.imageEditingModelId ?: "gemini-nano-banana-2.1",
            operationDescription = "AI Photo Edit",
            onConfirm = {
                showCostDialog = false
                viewModel.runAiEdit(prompt)
            },
            onDismiss = { showCostDialog = false },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Photo Editor") },
                actions = { IconButton(onClick = onOpenHistory) { Icon(Icons.Rounded.History, contentDescription = "History") } },
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Editing Presets", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets) { (label, presetPrompt) ->
                    AssistChip(onClick = { prompt = presetPrompt }, label = { Text(label) })
                }
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Describe your edit") },
                placeholder = { Text("e.g., Replace background with a cyberpunk Tokyo street at dusk") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LumoraGradientButton(
                    text = if (ui.isGenerating) "Generating..." else "Run AI Edit",
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = !ui.isGenerating && prompt.isNotBlank(),
                    onClick = {
                        if (settings?.showPaidApiCostWarning == true) showCostDialog = true
                        else viewModel.runAiEdit(prompt)
                    },
                    modifier = Modifier.weight(1f),
                )
                if (ui.isGenerating) {
                    OutlinedButton(onClick = { viewModel.cancelGeneration() }) { Text("Cancel") }
                }
            }

            if (ui.isGenerating) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Sending image to Gemini (${settings?.imageEditingModelId ?: "gemini-nano-banana-2.1"})...", style = MaterialTheme.typography.bodyMedium)
            }

            ui.error?.let {
                GlassCard {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { viewModel.runAiEdit(prompt) }) { Text("Retry") }
                }
            }

            if (ui.sourceBitmap != null && ui.resultBitmap != null) {
                BeforeAfterComparisonSlider(
                    beforeBitmap = ui.sourceBitmap!!,
                    afterBitmap = ui.resultBitmap!!,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LumoraGradientButton(
                        text = "Apply & Edit Manually",
                        onClick = { viewModel.applyResultToProject(onAppliedToManualEditor) },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = onBack) { Text("Close") }
                }
            } else {
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
            }
        }
    }
}

/** Screen 16: AI Generation History */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiHistoryScreen(
    onBack: () -> Unit,
    viewModel: AiPhotoEditorViewModel = hiltViewModel(),
) {
    val history by viewModel.history.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Generation History") },
                actions = {
                    if (history.isNotEmpty()) {
                        OutlinedButton(onClick = { viewModel.clearHistory() }) { Text("Clear") }
                    }
                },
            )
        }
    ) { pad ->
        if (history.isEmpty()) {
            LumoraEmptyState(
                icon = Icons.Rounded.History,
                title = "No AI History",
                subtitle = "Your Gemini image edits and statuses will appear here.",
                actionLabel = "Back",
                onAction = onBack,
                modifier = Modifier.padding(pad),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(history) { item ->
                    GlassCard {
                        Text(item.prompt, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text("${item.modelId} • ${item.operationType} • ${item.status}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
