package com.flexiblesoftware.lumoraai.feature.filters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.model.FilterSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class FiltersViewModel @Inject constructor(
    val session: EditorSessionController,
) : ViewModel()

/** Screen 13: Filters and Effects */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiltersEffectsScreen(
    onBack: () -> Unit,
    viewModel: FiltersViewModel = hiltViewModel(),
) {
    val state by viewModel.session.state.collectAsStateWithLifecycle()
    val f = state.document?.globalFilters ?: FilterSettings()

    val presets = listOf(
        "None" to FilterSettings(),
        "Cinematic" to FilterSettings(contrast = 1.25f, saturation = 0.85f, temperature = -0.15f, vignette = 0.35f, presetName = "Cinematic"),
        "Vivid" to FilterSettings(contrast = 1.15f, saturation = 1.45f, brightness = 0.05f, presetName = "Vivid"),
        "Warm" to FilterSettings(temperature = 0.35f, saturation = 1.1f, presetName = "Warm"),
        "Cool" to FilterSettings(temperature = -0.35f, tint = 0.1f, presetName = "Cool"),
        "Noir" to FilterSettings(grayscale = true, contrast = 1.4f, vignette = 0.45f, presetName = "Noir"),
        "Vintage" to FilterSettings(sepia = true, contrast = 0.92f, vignette = 0.3f, presetName = "Vintage"),
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Filters & Effects") },
                actions = {
                    OutlinedButton(onClick = { viewModel.session.updateGlobalFilters(FilterSettings()) }) { Text("Reset") }
                },
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Preset Collections", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets) { (name, preset) ->
                    FilterChip(
                        selected = f.presetName == name,
                        onClick = { viewModel.session.updateGlobalFilters(preset) },
                        label = { Text(name) },
                    )
                }
            }

            FilterSlider("Brightness", f.brightness, -0.8f..0.8f) { viewModel.session.updateGlobalFilters(f.copy(brightness = it, presetName = "Custom")) }
            FilterSlider("Contrast", f.contrast, 0.3f..2.2f) { viewModel.session.updateGlobalFilters(f.copy(contrast = it, presetName = "Custom")) }
            FilterSlider("Saturation", f.saturation, 0f..2.2f) { viewModel.session.updateGlobalFilters(f.copy(saturation = it, presetName = "Custom")) }
            FilterSlider("Exposure", f.exposure, -0.8f..0.8f) { viewModel.session.updateGlobalFilters(f.copy(exposure = it, presetName = "Custom")) }
            FilterSlider("Temperature", f.temperature, -1f..1f) { viewModel.session.updateGlobalFilters(f.copy(temperature = it, presetName = "Custom")) }
            FilterSlider("Tint", f.tint, -1f..1f) { viewModel.session.updateGlobalFilters(f.copy(tint = it, presetName = "Custom")) }
            FilterSlider("Vignette", f.vignette, 0f..1f) { viewModel.session.updateGlobalFilters(f.copy(vignette = it, presetName = "Custom")) }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Grayscale")
                Switch(checked = f.grayscale, onCheckedChange = { viewModel.session.updateGlobalFilters(f.copy(grayscale = it)) })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Sepia Tone")
                Switch(checked = f.sepia, onCheckedChange = { viewModel.session.updateGlobalFilters(f.copy(sepia = it)) })
            }

            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Apply & Back") }
        }
    }
}

@Composable
private fun FilterSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text("$label: ${"%.2f".format(value)}", style = MaterialTheme.typography.bodyMedium)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
