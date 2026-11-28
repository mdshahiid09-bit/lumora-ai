package com.flexiblesoftware.lumoraai.feature.layers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraEmptyState
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.model.EditorLayer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class LayerManagerViewModel @Inject constructor(
    val session: EditorSessionController,
) : ViewModel()

/** Screen 12: Layer Manager */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayerManagerScreen(
    onBack: () -> Unit,
    viewModel: LayerManagerViewModel = hiltViewModel(),
) {
    val state by viewModel.session.state.collectAsStateWithLifecycle()
    val layers = state.document?.layers.orEmpty()
    val activeId = state.document?.activeLayerId

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Layer Manager (${layers.size})") },
                actions = { OutlinedButton(onClick = onBack) { Text("Done") } },
            )
        }
    ) { pad ->
        if (layers.isEmpty()) {
            LumoraEmptyState(
                icon = Icons.Rounded.Layers,
                title = "No Layers Yet",
                subtitle = "Add text, shapes, stickers, or images from the Manual Editor.",
                actionLabel = "Back to Editor",
                onAction = onBack,
                modifier = Modifier.padding(pad),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(layers, key = { _, l -> l.id }) { index, layer ->
                    GlassCard(onClick = { viewModel.session.mutate { it.copy(activeLayerId = layer.id) } }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (layer.id == activeId) "${layer.name} (Active)" else layer.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (layer.id == activeId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                Text("Opacity ${(layer.opacity * 100).toInt()}% • ${layer.blendMode.name}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row {
                                IconButton(onClick = { viewModel.session.reorderLayer(index, (index - 1).coerceAtLeast(0)) }, enabled = index > 0) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up")
                                }
                                IconButton(onClick = { viewModel.session.reorderLayer(index, (index + 1).coerceAtMost(layers.lastIndex)) }, enabled = index < layers.lastIndex) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down")
                                }
                                IconButton(onClick = {
                                    viewModel.session.mutate { doc ->
                                        doc.copy(layers = doc.layers.map { if (it.id == layer.id) toggleVisibility(it) else it })
                                    }
                                }) {
                                    Icon(if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, contentDescription = "Visibility")
                                }
                                IconButton(onClick = {
                                    viewModel.session.mutate { doc ->
                                        doc.copy(layers = doc.layers.map { if (it.id == layer.id) toggleLock(it) else it })
                                    }
                                }) {
                                    Icon(if (layer.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = "Lock")
                                }
                                IconButton(onClick = { viewModel.session.duplicateLayer(layer.id) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate")
                                }
                                IconButton(onClick = { viewModel.session.deleteLayer(layer.id) }, enabled = !layer.locked) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete")
                                }
                            }
                        }
                        Slider(
                            value = layer.opacity,
                            onValueChange = { v ->
                                viewModel.session.mutate { doc ->
                                    doc.copy(layers = doc.layers.map { if (it.id == layer.id) withOpacity(it, v) else it })
                                }
                            },
                            valueRange = 0.05f..1f,
                        )
                    }
                }
            }
        }
    }
}

private fun toggleVisibility(l: EditorLayer): EditorLayer = when (l) {
    is EditorLayer.ImageLayer -> l.copy(visible = !l.visible)
    is EditorLayer.TextLayer -> l.copy(visible = !l.visible)
    is EditorLayer.ShapeLayer -> l.copy(visible = !l.visible)
    is EditorLayer.StickerLayer -> l.copy(visible = !l.visible)
}

private fun toggleLock(l: EditorLayer): EditorLayer = when (l) {
    is EditorLayer.ImageLayer -> l.copy(locked = !l.locked)
    is EditorLayer.TextLayer -> l.copy(locked = !l.locked)
    is EditorLayer.ShapeLayer -> l.copy(locked = !l.locked)
    is EditorLayer.StickerLayer -> l.copy(locked = !l.locked)
}

private fun withOpacity(l: EditorLayer, v: Float): EditorLayer = when (l) {
    is EditorLayer.ImageLayer -> l.copy(opacity = v)
    is EditorLayer.TextLayer -> l.copy(opacity = v)
    is EditorLayer.ShapeLayer -> l.copy(opacity = v)
    is EditorLayer.StickerLayer -> l.copy(opacity = v)
}
