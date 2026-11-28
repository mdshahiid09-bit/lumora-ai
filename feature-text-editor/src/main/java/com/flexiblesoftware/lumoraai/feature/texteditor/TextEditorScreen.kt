package com.flexiblesoftware.lumoraai.feature.texteditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraGradientButton
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.model.DropShadowStyle
import com.flexiblesoftware.lumoraai.core.model.EditorLayer
import com.flexiblesoftware.lumoraai.core.model.TextAlignMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class TextEditorViewModel @Inject constructor(
    val session: EditorSessionController,
) : ViewModel()

/** Screen 11: Text Editor */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEditorScreen(
    onBack: () -> Unit,
    viewModel: TextEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.session.state.collectAsStateWithLifecycle()
    val activeText = state.document?.layers?.find { it.id == state.document?.activeLayerId } as? EditorLayer.TextLayer

    var text by remember(activeText?.id) { mutableStateOf(activeText?.text ?: "Lumora Studio") }
    var fontFamily by remember(activeText?.id) { mutableStateOf(activeText?.fontFamily ?: "sans-serif") }
    var fontSize by remember(activeText?.id) { mutableFloatStateOf(activeText?.fontSizeSp ?: 48f) }
    var colorArgb by remember(activeText?.id) { mutableLongStateOf(activeText?.colorArgb ?: 0xFFFFFFFF) }
    var useGradient by remember(activeText?.id) { mutableStateOf(activeText?.useGradient ?: false) }
    var outline by remember(activeText?.id) { mutableStateOf(activeText?.outlineEnabled ?: false) }
    var shadow by remember(activeText?.id) { mutableStateOf(activeText?.shadow?.enabled ?: true) }
    var backgroundPill by remember(activeText?.id) { mutableStateOf(activeText?.backgroundEnabled ?: false) }
    var curveRadius by remember(activeText?.id) { mutableFloatStateOf(activeText?.curveRadius ?: 0f) }
    var letterSpacing by remember(activeText?.id) { mutableFloatStateOf(activeText?.letterSpacingEm ?: 0f) }
    var rotation by remember(activeText?.id) { mutableFloatStateOf(activeText?.transform?.rotationDegrees ?: 0f) }
    var alignment by remember(activeText?.id) { mutableStateOf(activeText?.alignment ?: TextAlignMode.CENTER) }

    val colorSwatches = listOf(0xFFFFFFFFL, 0xFF00E5FFL, 0xFF7C4DFFL, 0xFFFFD740L, 0xFFFF5252L, 0xFF111622L)

    Scaffold(topBar = { TopAppBar(title = { Text("Text Editor") }) }) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Text Content") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )

            Text("Font Family", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("sans-serif", "serif", "monospace").forEach { fam ->
                    FilterChip(selected = fontFamily == fam, onClick = { fontFamily = fam }, label = { Text(fam) })
                }
            }

            Text("Alignment", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextAlignMode.entries.forEach { align ->
                    FilterChip(selected = alignment == align, onClick = { alignment = align }, label = { Text(align.name) })
                }
            }

            Text("Size: ${fontSize.toInt()} sp", style = MaterialTheme.typography.bodyMedium)
            Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 14f..140f)

            Text("Letter Spacing: ${"%.2f".format(letterSpacing)}", style = MaterialTheme.typography.bodyMedium)
            Slider(value = letterSpacing, onValueChange = { letterSpacing = it }, valueRange = -0.05f..0.4f)

            Text("Rotation: ${rotation.toInt()}°", style = MaterialTheme.typography.bodyMedium)
            Slider(value = rotation, onValueChange = { rotation = it }, valueRange = -180f..180f)

            Text("Curve Arch: ${curveRadius.toInt()}", style = MaterialTheme.typography.bodyMedium)
            Slider(value = curveRadius, onValueChange = { curveRadius = it }, valueRange = -500f..500f)

            Text("Text Color", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colorSwatches.forEach { argb ->
                    FilterChip(selected = colorArgb == argb, onClick = { colorArgb = argb; useGradient = false }, label = { Text("#%06X".format(argb and 0xFFFFFF)) })
                }
            }

            ToggleRow("Gradient Text Fill", useGradient) { useGradient = it }
            ToggleRow("Text Outline", outline) { outline = it }
            ToggleRow("Drop Shadow", shadow) { shadow = it }
            ToggleRow("Background Pill", backgroundPill) { backgroundPill = it }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Cancel") }
                LumoraGradientButton(
                    text = if (activeText != null) "Update Text" else "Add Text Layer",
                    onClick = {
                        if (activeText != null) {
                            viewModel.session.mutate { doc ->
                                doc.copy(
                                    layers = doc.layers.map { l ->
                                        if (l.id == activeText.id && l is EditorLayer.TextLayer) {
                                            l.copy(
                                                name = text.take(18).ifBlank { "Text" },
                                                text = text,
                                                fontFamily = fontFamily,
                                                fontSizeSp = fontSize,
                                                colorArgb = colorArgb,
                                                useGradient = useGradient,
                                                outlineEnabled = outline,
                                                shadow = DropShadowStyle(enabled = shadow),
                                                backgroundEnabled = backgroundPill,
                                                curveRadius = curveRadius,
                                                letterSpacingEm = letterSpacing,
                                                alignment = alignment,
                                                transform = l.transform.copy(rotationDegrees = rotation),
                                            )
                                        } else l
                                    }
                                )
                            }
                        } else {
                            viewModel.session.addTextLayer(text, fontSize, colorArgb)
                        }
                        onBack()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.padding(bottom = 16.dp))
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
