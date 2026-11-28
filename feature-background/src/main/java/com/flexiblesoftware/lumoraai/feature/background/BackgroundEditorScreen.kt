package com.flexiblesoftware.lumoraai.feature.background

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraGradientButton
import com.flexiblesoftware.lumoraai.core.editor.BitmapMemoryManager
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.editor.MaskSelectionEngine
import com.flexiblesoftware.lumoraai.core.model.CanvasBackground
import com.flexiblesoftware.lumoraai.core.model.EditorLayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BackgroundEditorViewModel @Inject constructor(
    val session: EditorSessionController,
    private val maskEngine: MaskSelectionEngine,
    private val bitmapMemoryManager: BitmapMemoryManager,
) : ViewModel() {
    suspend fun removeActiveImageBackground(): AppResult<Unit> {
        val doc = session.state.value.document ?: return AppResult.Error("No active project")
        val imgLayer = doc.layers.filterIsInstance<EditorLayer.ImageLayer>().lastOrNull()
            ?: return AppResult.Error("Add an image layer first to remove its background.")
        val bmp = bitmapMemoryManager.decodeSampledBitmap(imgLayer.imagePath, 1440)
            ?: return AppResult.Error("Unable to decode image layer.")
        return when (val res = maskEngine.removeBackground(bmp)) {
            is AppResult.Success -> {
                val saved = bitmapMemoryManager.saveBitmapToProjectAsset(res.data, doc.projectId, prefix = "nobg")
                if (saved is AppResult.Success) {
                    session.mutate { d ->
                        d.copy(
                            background = CanvasBackground.Transparent,
                            layers = d.layers.map { if (it.id == imgLayer.id && it is EditorLayer.ImageLayer) it.copy(imagePath = saved.data) else it }
                        )
                    }
                    AppResult.Success(Unit)
                } else AppResult.Error("Failed to save cutout image.")
            }
            is AppResult.Error -> res
        }
    }
}

/** Screen 9: Background Editor */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackgroundEditorScreen(
    onOpenAiBackground: () -> Unit,
    onBack: () -> Unit,
    viewModel: BackgroundEditorViewModel = hiltViewModel(),
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val solids = listOf(
        "Midnight" to 0xFF090C12L,
        "Studio White" to 0xFFFFFFFFL,
        "Cyan Glow" to 0xFF00B8D4L,
        "Royal Violet" to 0xFF4A148CL,
        "Warm Sand" to 0xFFF5E6D3L,
    )

    Scaffold(topBar = { TopAppBar(title = { Text("Background Editor") }) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GlassCard {
                Text("On-Device Background Remover", style = MaterialTheme.typography.titleMedium)
                Text("Uses ML Kit Subject Segmentation to cut out the subject and switch the canvas to transparent.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.padding(6.dp))
                LumoraGradientButton(
                    text = if (busy) "Removing Background..." else "Remove Background Now",
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            status = when (val res = viewModel.removeActiveImageBackground()) {
                                is AppResult.Success -> "Background removed successfully."
                                is AppResult.Error -> res.message
                            }
                            busy = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            status?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }

            Text("Canvas Background Mode", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = false, onClick = { viewModel.session.setBackground(CanvasBackground.Transparent) }, label = { Text("Transparent") })
                FilterChip(selected = false, onClick = { viewModel.session.setBackground(CanvasBackground.Gradient(0xFF00E5FF, 0xFF7C4DFF)) }, label = { Text("Cyan-Violet") })
                FilterChip(selected = false, onClick = { viewModel.session.setBackground(CanvasBackground.Gradient(0xFF0F2027, 0xFF2C5364)) }, label = { Text("Deep Ocean") })
            }

            Text("Solid Swatches", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                solids.take(3).forEach { (name, argb) ->
                    OutlinedButton(onClick = { viewModel.session.setBackground(CanvasBackground.Solid(argb)) }, modifier = Modifier.weight(1f)) { Text(name) }
                }
            }

            OutlinedButton(onClick = onOpenAiBackground, modifier = Modifier.fillMaxWidth()) {
                Text("Generate New Background with Gemini AI")
            }

            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
    }
}
