package com.flexiblesoftware.lumoraai.feature.aiassistant

import android.graphics.Color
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.flexiblesoftware.lumoraai.core.ai.GeminiAssistantEngine
import com.flexiblesoftware.lumoraai.core.ai.ValidatedEditorToolCall
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.model.CanvasBackground
import com.flexiblesoftware.lumoraai.core.model.FilterSettings
import com.flexiblesoftware.lumoraai.core.model.ShapeType
import com.flexiblesoftware.lumoraai.core.ui.DestructiveActionConfirmDialog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AssistantMessage(
    val isUser: Boolean,
    val text: String,
    val toolCalls: List<ValidatedEditorToolCall> = emptyList(),
)

data class AssistantUiState(
    val messages: List<AssistantMessage> = listOf(
        AssistantMessage(false, "Hi! I'm your Lumora AI Assistant. Ask for design ideas, typography tips, prompt improvements, or tell me to add text, apply filters, change backgrounds, or create shapes directly on your canvas.")
    ),
    val isThinking: Boolean = false,
    val pendingConfirmation: ValidatedEditorToolCall? = null,
    val lastActionStatus: String? = null,
)

@HiltViewModel
class AiAssistantViewModel @Inject constructor(
    private val assistantEngine: GeminiAssistantEngine,
    val session: EditorSessionController,
) : ViewModel() {
    private val _state = MutableStateFlow(AssistantUiState())
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    fun send(prompt: String, attachCanvasImage: Boolean) {
        if (prompt.isBlank()) return
        val preview = if (attachCanvasImage) session.renderPreviewBitmap(768) else null
        _state.value = _state.value.copy(
            messages = _state.value.messages + AssistantMessage(true, prompt),
            isThinking = true,
            lastActionStatus = null,
        )
        viewModelScope.launch {
            when (val res = assistantEngine.askAssistant(prompt, session.state.value.document, preview)) {
                is AppResult.Success -> {
                    val reply = res.data
                    _state.value = _state.value.copy(
                        messages = _state.value.messages + AssistantMessage(false, reply.text, reply.proposedToolCalls),
                        isThinking = false,
                    )
                }
                is AppResult.Error -> {
                    _state.value = _state.value.copy(
                        messages = _state.value.messages + AssistantMessage(false, "Error: ${res.message}"),
                        isThinking = false,
                    )
                }
            }
        }
    }

    fun requestToolExecution(call: ValidatedEditorToolCall, onNavigateAiEdit: () -> Unit, onNavigateExport: () -> Unit) {
        if (call.isDestructive) {
            _state.value = _state.value.copy(pendingConfirmation = call)
        } else {
            executeTool(call, onNavigateAiEdit, onNavigateExport)
        }
    }

    fun confirmPendingTool(onNavigateAiEdit: () -> Unit, onNavigateExport: () -> Unit) {
        val call = _state.value.pendingConfirmation ?: return
        _state.value = _state.value.copy(pendingConfirmation = null)
        executeTool(call, onNavigateAiEdit, onNavigateExport)
    }

    fun dismissPendingTool() {
        _state.value = _state.value.copy(pendingConfirmation = null)
    }

    private fun executeTool(call: ValidatedEditorToolCall, onNavigateAiEdit: () -> Unit, onNavigateExport: () -> Unit) {
        val doc = session.state.value.document
        when (call) {
            is ValidatedEditorToolCall.AddText -> session.addTextLayer(call.text, call.fontSizeSp, parseColorLong(call.colorHex))
            is ValidatedEditorToolCall.UpdateText -> {
                val activeId = doc?.activeLayerId ?: return
                session.mutate { d ->
                    d.copy(layers = d.layers.map { if (it.id == activeId && it is com.flexiblesoftware.lumoraai.core.model.EditorLayer.TextLayer) it.copy(text = call.text) else it })
                }
            }
            is ValidatedEditorToolCall.DeleteLayer -> {
                val target = call.layerId ?: doc?.activeLayerId ?: return
                session.deleteLayer(target)
            }
            is ValidatedEditorToolCall.DuplicateLayer -> {
                val target = call.layerId ?: doc?.activeLayerId ?: return
                session.duplicateLayer(target)
            }
            is ValidatedEditorToolCall.ChangeBackground -> session.setBackground(CanvasBackground.Solid(parseColorLong(call.colorHex)))
            is ValidatedEditorToolCall.ApplyFilter -> {
                val f = when (call.preset.lowercase()) {
                    "noir" -> FilterSettings(grayscale = true, contrast = 1.35f, presetName = "Noir")
                    "vivid" -> FilterSettings(saturation = 1.45f, contrast = 1.15f, presetName = "Vivid")
                    "warm" -> FilterSettings(temperature = 0.35f, presetName = "Warm")
                    "vintage" -> FilterSettings(sepia = true, vignette = 0.3f, presetName = "Vintage")
                    else -> FilterSettings(contrast = 1.2f, vignette = 0.25f, presetName = call.preset)
                }
                session.updateGlobalFilters(f)
            }
            is ValidatedEditorToolCall.ApplyShadow -> {
                val activeId = doc?.activeLayerId ?: return
                session.mutate { d ->
                    d.copy(layers = d.layers.map { l ->
                        if (l.id == activeId) {
                            val sh = l.shadow.copy(enabled = call.enabled, radius = call.radius)
                            when (l) {
                                is com.flexiblesoftware.lumoraai.core.model.EditorLayer.ImageLayer -> l.copy(shadow = sh)
                                is com.flexiblesoftware.lumoraai.core.model.EditorLayer.TextLayer -> l.copy(shadow = sh)
                                is com.flexiblesoftware.lumoraai.core.model.EditorLayer.ShapeLayer -> l.copy(shadow = sh)
                                is com.flexiblesoftware.lumoraai.core.model.EditorLayer.StickerLayer -> l.copy(shadow = sh)
                            }
                        } else l
                    })
                }
            }
            is ValidatedEditorToolCall.CreateShape -> session.addShapeLayer(ShapeType.valueOf(call.shapeType), parseColorLong(call.colorHex))
            is ValidatedEditorToolCall.ResizeImage -> session.mutate { it.copy(width = call.width, height = call.height) }
            is ValidatedEditorToolCall.CreateLayer -> session.addTextLayer(call.name)
            is ValidatedEditorToolCall.StartAiEdit -> onNavigateAiEdit()
            is ValidatedEditorToolCall.ExportDesign -> onNavigateExport()
            else -> { /* Handled via Magic Editor / Background workflows */ }
        }
        _state.value = _state.value.copy(lastActionStatus = "Executed: ${call.summary}")
    }

    private fun parseColorLong(hex: String): Long =
        runCatching { Color.parseColor(hex).toLong() and 0xFFFFFFFFL }.getOrDefault(0xFFFFFFFFL)
}

/** Screen 15: AI Assistant */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    onOpenAiEditor: () -> Unit,
    onOpenExport: () -> Unit,
    onBack: () -> Unit,
    viewModel: AiAssistantViewModel = hiltViewModel(),
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val editorState by viewModel.session.state.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var includeCanvas by remember { mutableStateOf(false) }

    ui.pendingConfirmation?.let { pending ->
        DestructiveActionConfirmDialog(
            title = "Confirm Editor Action",
            message = "The AI Assistant requested a destructive edit: ${pending.summary}. Proceed?",
            onConfirm = { viewModel.confirmPendingTool(onOpenAiEditor, onOpenExport) },
            onDismiss = { viewModel.dismissPendingTool() },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gemini AI Assistant") },
                actions = {
                    IconButton(onClick = { viewModel.session.undo() }, enabled = editorState.canUndo) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Undo Assistant Action")
                    }
                    OutlinedButton(onClick = onBack) { Text("Done") }
                },
            )
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(12.dp)) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(ui.messages) { msg ->
                    GlassCard {
                        Text(if (msg.isUser) "You" else "Lumora AI", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                        msg.toolCalls.forEach { call ->
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { viewModel.requestToolExecution(call, onOpenAiEditor, onOpenExport) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Apply: ${call.summary}") }
                        }
                    }
                }
            }

            if (ui.isThinking) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            ui.lastActionStatus?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 4.dp)) }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Attach current canvas image to Gemini", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = includeCanvas, onCheckedChange = { includeCanvas = it })
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask for edits, colors, typography, or tools...") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                IconButton(
                    onClick = {
                        viewModel.send(input, includeCanvas)
                        input = ""
                    },
                    enabled = !ui.isThinking && input.isNotBlank(),
                ) { Icon(Icons.Rounded.Send, contentDescription = "Send") }
            }
        }
    }
}
