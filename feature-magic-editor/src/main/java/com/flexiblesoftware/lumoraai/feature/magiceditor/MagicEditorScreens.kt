package com.flexiblesoftware.lumoraai.feature.magiceditor

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.flexiblesoftware.lumoraai.core.ai.GeminiImageEditEngine
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraGradientButton
import com.flexiblesoftware.lumoraai.core.editor.BitmapMemoryManager
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.editor.MaskSelectionEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MagicEditorState(
    val sourceBitmap: Bitmap? = null,
    val maskBitmap: Bitmap? = null,
    val resultBitmap: Bitmap? = null,
    val isProcessing: Boolean = false,
    val showMaskPreview: Boolean = true,
    val statusMessage: String? = null,
    val error: String? = null,
)

@HiltViewModel
class MagicEditorViewModel @Inject constructor(
    private val maskEngine: MaskSelectionEngine,
    private val geminiImageEngine: GeminiImageEditEngine,
    private val session: EditorSessionController,
    private val bitmapMemoryManager: BitmapMemoryManager,
) : ViewModel() {

    private val _state = MutableStateFlow(MagicEditorState())
    val state: StateFlow<MagicEditorState> = _state.asStateFlow()

    fun loadCanvasSource() {
        val bmp = session.renderPreviewBitmap(1024) ?: return
        val existingMask = _state.value.maskBitmap ?: maskEngine.createEmptyMask(bmp.width, bmp.height)
        _state.value = _state.value.copy(sourceBitmap = bmp, maskBitmap = existingMask)
    }

    fun selectSubjectWithMlKit() {
        val src = _state.value.sourceBitmap ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(isProcessing = true, error = null)
            when (val res = maskEngine.segmentForegroundMask(src)) {
                is AppResult.Success -> _state.value = _state.value.copy(
                    isProcessing = false,
                    maskBitmap = res.data,
                    statusMessage = "Subject selected via on-device ML Kit segmentation.",
                )
                is AppResult.Error -> _state.value = _state.value.copy(isProcessing = false, error = res.message)
            }
        }
    }

    fun selectBackgroundWithMlKit() {
        val src = _state.value.sourceBitmap ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(isProcessing = true, error = null)
            when (val res = maskEngine.segmentForegroundMask(src)) {
                is AppResult.Success -> _state.value = _state.value.copy(
                    isProcessing = false,
                    maskBitmap = maskEngine.invertMask(res.data),
                    statusMessage = "Background selected.",
                )
                is AppResult.Error -> _state.value = _state.value.copy(isProcessing = false, error = res.message)
            }
        }
    }

    fun invertSelection() {
        val mask = _state.value.maskBitmap ?: return
        _state.value = _state.value.copy(maskBitmap = maskEngine.invertMask(mask))
    }

    fun clearSelection() {
        val src = _state.value.sourceBitmap ?: return
        _state.value = _state.value.copy(maskBitmap = maskEngine.createEmptyMask(src.width, src.height))
    }

    fun addBrushPoints(points: List<PointF>, brushSize: Float, add: Boolean, feather: Float) {
        val mask = _state.value.maskBitmap ?: return
        val updated = maskEngine.applyBrushStroke(mask, points, brushSize, add, feather)
        _state.value = _state.value.copy(maskBitmap = updated)
    }

    fun toggleMaskPreview(show: Boolean) {
        _state.value = _state.value.copy(showMaskPreview = show)
    }

    fun executeMagicEdit(actionPrompt: String, operationType: String, onApplied: () -> Unit) {
        val src = _state.value.sourceBitmap ?: return
        val mask = _state.value.maskBitmap
        val doc = session.state.value.document ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(isProcessing = true, error = null)
            when (val res = geminiImageEngine.editImage(src, actionPrompt, operationType, doc.projectId, mask)) {
                is AppResult.Success -> {
                    val saved = bitmapMemoryManager.saveBitmapToProjectAsset(res.data.editedBitmap, doc.projectId, prefix = "magic")
                    if (saved is AppResult.Success) {
                        session.addImageLayer(saved.data, "Magic Edit")
                        session.save()
                        _state.value = _state.value.copy(isProcessing = false, resultBitmap = res.data.editedBitmap)
                        onApplied()
                    }
                }
                is AppResult.Error -> _state.value = _state.value.copy(isProcessing = false, error = res.message)
            }
        }
    }
}

/** Screen 7: Magic Editor */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MagicEditorScreen(
    onOpenSelectionWorkspace: () -> Unit,
    onDone: () -> Unit,
    viewModel: MagicEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var customPrompt by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { viewModel.loadCanvasSource() }

    Scaffold(topBar = { TopAppBar(title = { Text("Magic Editor") }) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                state.sourceBitmap?.let { bmp ->
                    Image(bitmap = bmp.asImageBitmap(), contentDescription = "Source", modifier = Modifier.fillMaxSize())
                }
                if (state.showMaskPreview) {
                    state.maskBitmap?.let { mask ->
                        Image(bitmap = mask.asImageBitmap(), contentDescription = "Mask Overlay", modifier = Modifier.fillMaxSize().alpha(0.35f))
                    }
                }
            }

            if (state.isProcessing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            state.statusMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
            state.error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenSelectionWorkspace, modifier = Modifier.weight(1f)) { Text("Refine Selection") }
                OutlinedButton(onClick = { viewModel.selectSubjectWithMlKit() }, modifier = Modifier.weight(1f)) { Text("Select Subject") }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { viewModel.executeMagicEdit("Remove the masked object cleanly and fill naturally with matching background texture.", "MAGIC_REMOVE", onDone) },
                    enabled = !state.isProcessing,
                    modifier = Modifier.weight(1f),
                ) { Text("Remove Object") }
                OutlinedButton(
                    onClick = { viewModel.executeMagicEdit("Generate seamless missing content inside the masked area.", "MAGIC_FILL", onDone) },
                    enabled = !state.isProcessing,
                    modifier = Modifier.weight(1f),
                ) { Text("Generative Fill") }
            }

            OutlinedTextField(
                value = customPrompt,
                onValueChange = { customPrompt = it },
                label = { Text("Replace or Modify Selected Region") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            LumoraGradientButton(
                text = "Apply Magic Prompt",
                enabled = !state.isProcessing && customPrompt.isNotBlank(),
                onClick = { viewModel.executeMagicEdit(customPrompt, "MAGIC_REPLACE", onDone) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Screen 8: Object Selection Workspace */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObjectSelectionWorkspaceScreen(
    onBack: () -> Unit,
    viewModel: MagicEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var addMode by remember { mutableStateOf(true) }
    var brushSize by remember { mutableFloatStateOf(36f) }
    var feather by remember { mutableFloatStateOf(4f) }

    LaunchedEffect(Unit) { viewModel.loadCanvasSource() }

    Scaffold(topBar = { TopAppBar(title = { Text("Object Selection Workspace") }) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(addMode, brushSize, feather) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val mask = state.maskBitmap ?: return@detectDragGestures
                            val sx = mask.width.toFloat() / size.width.coerceAtLeast(1)
                            val sy = mask.height.toFloat() / size.height.coerceAtLeast(1)
                            val pt = PointF(change.position.x * sx, change.position.y * sy)
                            viewModel.addBrushPoints(listOf(pt, PointF(pt.x + 1f, pt.y + 1f)), brushSize, addMode, feather)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                state.sourceBitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize()) }
                if (state.showMaskPreview) {
                    state.maskBitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize().alpha(0.45f)) }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = addMode, onClick = { addMode = true }, label = { Text("Add Brush") })
                FilterChip(selected = !addMode, onClick = { addMode = false }, label = { Text("Subtract") })
                FilterChip(selected = false, onClick = { viewModel.selectSubjectWithMlKit() }, label = { Text("Subject") })
                FilterChip(selected = false, onClick = { viewModel.selectBackgroundWithMlKit() }, label = { Text("BG") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.invertSelection() }, modifier = Modifier.weight(1f)) { Text("Invert") }
                OutlinedButton(onClick = { viewModel.clearSelection() }, modifier = Modifier.weight(1f)) { Text("Clear") }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Mask Preview")
                Switch(checked = state.showMaskPreview, onCheckedChange = { viewModel.toggleMaskPreview(it) })
            }
            Text("Brush Size: ${brushSize.toInt()} px • Feather: ${feather.toInt()} px", style = MaterialTheme.typography.bodyMedium)
            Slider(value = brushSize, onValueChange = { brushSize = it }, valueRange = 8f..120f)
            Slider(value = feather, onValueChange = { feather = it }, valueRange = 0f..24f)
            LumoraGradientButton(text = "Use Selection in Magic Editor", onClick = onBack, modifier = Modifier.fillMaxWidth())
        }
    }
}
