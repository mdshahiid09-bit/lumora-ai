package com.flexiblesoftware.lumoraai.feature.stickers

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraGradientButton
import com.flexiblesoftware.lumoraai.core.editor.BitmapMemoryManager
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.model.ShapeType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class StickersViewModel @Inject constructor(
    val session: EditorSessionController,
    val bitmapMemoryManager: BitmapMemoryManager,
) : ViewModel()

/** Screen 14: Stickers and Assets */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickersAssetsScreen(
    onBack: () -> Unit,
    viewModel: StickersViewModel = hiltViewModel(),
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val doc = viewModel.session.state.value.document ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val res = viewModel.bitmapMemoryManager.importUriToProjectAsset(uri, doc.projectId)
            if (res is AppResult.Success) {
                viewModel.session.addStickerLayer(res.data, isCustomImage = true, name = "Custom Sticker")
                onBack()
            }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Stickers & Shapes") }) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Vector Shapes", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShapeType.entries.forEach { shape ->
                    OutlinedButton(
                        onClick = { viewModel.session.addShapeLayer(shape); onBack() },
                        modifier = Modifier.weight(1f),
                    ) { Text(shape.name.take(5)) }
                }
            }

            Text("Built-in Decorative Elements", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(onClick = { viewModel.session.addStickerLayer("star_burst", false, "Starburst"); onBack() }, modifier = Modifier.weight(1f)) {
                    Text("Starburst", style = MaterialTheme.typography.titleMedium)
                    Text("Vector badge", style = MaterialTheme.typography.bodyMedium)
                }
                GlassCard(onClick = { viewModel.session.addStickerLayer("badge_frame", false, "Frame Badge"); onBack() }, modifier = Modifier.weight(1f)) {
                    Text("Frame Badge", style = MaterialTheme.typography.titleMedium)
                    Text("Rounded outline", style = MaterialTheme.typography.bodyMedium)
                }
                GlassCard(onClick = { viewModel.session.addStickerLayer("diamond", false, "Diamond"); onBack() }, modifier = Modifier.weight(1f)) {
                    Text("Diamond", style = MaterialTheme.typography.titleMedium)
                    Text("Accent prism", style = MaterialTheme.typography.bodyMedium)
                }
            }

            LumoraGradientButton(
                text = "Import Custom Image as Sticker",
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}
