package com.flexiblesoftware.lumoraai.feature.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.update.UpdateConfig

/** Screen 25: About */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    versionName: String,
    versionCode: Int,
    onBack: () -> Unit,
) {
    Scaffold(topBar = { TopAppBar(title = { Text("About Lumora AI") }) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GlassCard {
                Text("Lumora AI — Magic Photo Editor", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                Text("Version: $versionName ($versionCode)", style = MaterialTheme.typography.bodyMedium)
                Text("Package: ${UpdateConfig.EXPECTED_APPLICATION_ID}", style = MaterialTheme.typography.bodyMedium)
                Text("Developer: Flexible Software", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = if (UpdateConfig.isConfigured()) "GitHub: https://github.com/${UpdateConfig.GITHUB_OWNER}/${UpdateConfig.GITHUB_REPO}"
                    else "GitHub Repository: Configure UpdateConfig.kt before release",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            GlassCard {
                Text("Open-Source Libraries", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Jetpack Compose, Material 3, Room, DataStore, WorkManager, Hilt, Kotlinx Coroutines & Serialization, OkHttp, Coil, Google ML Kit Subject Segmentation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}
