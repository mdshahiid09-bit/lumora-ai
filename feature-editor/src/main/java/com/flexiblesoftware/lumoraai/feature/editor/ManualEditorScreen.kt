package com.flexiblesoftware.lumoraai.feature.editor

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraGradientButton
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.editor.ExportEngine
import com.flexiblesoftware.lumoraai.core.model.ExportConfig
import com.flexiblesoftware.lumoraai.core.model.ExportFormat
import com.flexiblesoftware.lumoraai.core.model.ExportRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class ManualEditorViewModel @Inject constructor(
    val session: EditorSessionController,
    private val exportEngine: ExportEngine,
) : ViewModel() {

    fun ensureProjectLoaded() {
        if (session.state.value.document == null) {
            viewModelScope.launch {
                session.createAndOpenProject("Quick Studio", 1080, 1080)
            }
        }
    }

    fun toggleGrid() = session.mutate { it.copy(showGrid = !it.showGrid) }
    fun saveNow() { viewModelScope.launch { session.save(isAutosaveRecovery = false) } }
    fun autosaveRecovery() { viewModelScope.launch { session.save(isAutosaveRecovery = true) } }

    suspend fun export(config: ExportConfig): AppResult<ExportRecord> {
        val doc = session.state.value.document ?: return AppResult.Error("No active project")
        return exportEngine.exportDocument(doc, config)
    }
}

/** Screen 10: Manual Graphic Editor */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualEditorScreen(
    onOpenTextEditor: () -> Unit,
    onOpenLayers: () -> Unit,
    onOpenBackground: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenStickers: () -> Unit,
    onOpenAiEditor: () -> Unit,
    onOpenMagicEditor: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenExport: () -> Unit,
    viewModel: ManualEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.session.state.collectAsStateWithLifecycle()
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) { viewModel.ensureProjectLoaded() }
    LaunchedEffect(state.document) {
        if (state.document != null) {
            delay(2500)
            viewModel.autosaveRecovery()
        }
    }

    val previewBitmap = remember(state.document) { viewModel.session.renderPreviewBitmap(1080) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.document?.name ?: "Manual Editor", style = MaterialTheme.typography.titleMedium)
                        Text("Status: ${state.saveStatus.name}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.session.undo() }, enabled = state.canUndo) { Icon(Icons.Rounded.Undo, contentDescription = "Undo") }
                    IconButton(onClick = { viewModel.session.redo() }, enabled = state.canRedo) { Icon(Icons.Rounded.Redo, contentDescription = "Redo") }
                    IconButton(onClick = { viewModel.toggleGrid() }) { Icon(Icons.Rounded.GridOn, contentDescription = "Grid") }
                    IconButton(onClick = { zoom = 1f; panX = 0f; panY = 0f }) { Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Fit") }
                    IconButton(onClick = { viewModel.saveNow() }) { Icon(Icons.Rounded.Save, contentDescription = "Save") }
                    IconButton(onClick = onOpenExport) { Icon(Icons.Rounded.Download, contentDescription = "Export") }
                },
            )
        },
        bottomBar = {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(vertical = 10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { EditorDockChip("Text", Icons.Rounded.TextFields, onOpenTextEditor) }
                item { EditorDockChip("Layers", Icons.Rounded.Layers, onOpenLayers) }
                item { EditorDockChip("BG", Icons.Rounded.Wallpaper, onOpenBackground) }
                item { EditorDockChip("Filters", Icons.Rounded.Tune, onOpenFilters) }
                item { EditorDockChip("Stickers", Icons.Rounded.EmojiEmotions, onOpenStickers) }
                item { EditorDockChip("AI Edit", Icons.Rounded.AutoAwesome, onOpenAiEditor) }
                item { EditorDockChip("Magic", Icons.Rounded.AutoFixHigh, onOpenMagicEditor) }
                item { EditorDockChip("Assistant", Icons.Rounded.SmartToy, onOpenAssistant) }
            }
        }
    ) { pad ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        zoom = (zoom * gestureZoom).coerceIn(0.4f, 4f)
                        panX += pan.x
                        panY += pan.y
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Canvas Preview",
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .graphicsLayer(scaleX = zoom, scaleY = zoom, translationX = panX, translationY = panY),
                )
            } else {
                Text("Initializing canvas...", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun EditorDockChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    GlassCard(onClick = onClick, cornerRadius = 14.dp, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Screen 19: Export Screen */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    onBack: () -> Unit,
    viewModel: ManualEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.session.state.collectAsStateWithLifecycle()
    val doc = state.document
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var format by remember { mutableStateOf(ExportFormat.PNG) }
    var quality by remember { mutableFloatStateOf(95f) }
    var transparentBg by remember { mutableStateOf(false) }
    var width by remember(doc) { mutableStateOf((doc?.width ?: 1080).toString()) }
    var height by remember(doc) { mutableStateOf((doc?.height ?: 1080).toString()) }
    var exporting by remember { mutableStateOf(false) }
    var lastExport by remember { mutableStateOf<ExportRecord?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(topBar = { TopAppBar(title = { Text("Export Design") }) }) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Format", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportFormat.entries.forEach { fmt ->
                    FilterChip(selected = format == fmt, onClick = { format = fmt }, label = { Text(fmt.name) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = width, onValueChange = { width = it.filter(Char::isDigit) }, label = { Text("Width") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = height, onValueChange = { height = it.filter(Char::isDigit) }, label = { Text("Height") }, modifier = Modifier.weight(1f))
            }
            Text("Quality: ${quality.toInt()}%", style = MaterialTheme.typography.titleMedium)
            Slider(value = quality, onValueChange = { quality = it }, valueRange = 20f..100f)
            if (format == ExportFormat.PNG) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Transparent PNG Background")
                    Switch(checked = transparentBg, onCheckedChange = { transparentBg = it })
                }
            }

            LumoraGradientButton(
                text = if (exporting) "Exporting..." else "Export & Save to Device",
                enabled = !exporting && doc != null,
                onClick = {
                    scope.launch {
                        exporting = true
                        errorMsg = null
                        val cfg = ExportConfig(
                            format = format,
                            quality = quality.toInt(),
                            width = (width.toIntOrNull() ?: 1080).coerceIn(128, 4096),
                            height = (height.toIntOrNull() ?: 1080).coerceIn(128, 4096),
                            transparentBackground = transparentBg,
                            fileName = doc?.name ?: "lumora_export",
                        )
                        when (val res = viewModel.export(cfg)) {
                            is AppResult.Success -> lastExport = res.data
                            is AppResult.Error -> errorMsg = res.message
                        }
                        exporting = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            lastExport?.let { rec ->
                GlassCard {
                    Text("Export Saved", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text("${rec.fileName} (${rec.width}x${rec.height}, ${rec.sizeBytes / 1024} KB)", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        val file = File(rec.filePath)
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "image/*"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(share, "Share Lumora AI Export"))
                    }) { Text("Share Export") }
                }
            }

            errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to Editor") }
        }
    }
}
