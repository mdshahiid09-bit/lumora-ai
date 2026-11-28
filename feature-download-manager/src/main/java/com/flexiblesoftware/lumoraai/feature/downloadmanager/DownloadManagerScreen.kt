package com.flexiblesoftware.lumoraai.feature.downloadmanager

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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.flexiblesoftware.lumoraai.core.database.DownloadEntity
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraEmptyState
import com.flexiblesoftware.lumoraai.core.download.DownloadManagerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class DownloadManagerViewModel @Inject constructor(
    private val repository: DownloadManagerRepository,
) : ViewModel() {
    val downloads: StateFlow<List<DownloadEntity>> =
        repository.observeDownloads().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun retry(item: DownloadEntity) {
        viewModelScope.launch {
            repository.downloadFile(
                title = item.title,
                url = item.url,
                destinationFile = File(item.destinationPath),
                isAppUpdate = item.isAppUpdate,
                expectedSha256 = item.expectedSha256,
                existingId = item.id,
            )
        }
    }

    fun remove(id: String) {
        viewModelScope.launch { repository.removeFromHistory(id) }
    }
}

/** Screen 20: Download Manager */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadManagerScreen(
    onBack: () -> Unit,
    viewModel: DownloadManagerViewModel = hiltViewModel(),
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("ALL") }

    val visible = when (filter) {
        "ACTIVE" -> downloads.filter { it.status in setOf("RUNNING", "PAUSED", "QUEUED") }
        "COMPLETED" -> downloads.filter { it.status == "COMPLETED" }
        "FAILED" -> downloads.filter { it.status == "FAILED" }
        else -> downloads
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Download Manager") },
                actions = { OutlinedButton(onClick = onBack) { Text("Back") } },
            )
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "ACTIVE", "COMPLETED", "FAILED").forEach { tab ->
                    FilterChip(selected = filter == tab, onClick = { filter = tab }, label = { Text(tab) })
                }
            }
            Spacer(Modifier.height(12.dp))
            if (visible.isEmpty()) {
                LumoraEmptyState(
                    icon = Icons.Rounded.Download,
                    title = "No Downloads",
                    subtitle = "App updates and downloaded assets will be tracked here with resumable progress.",
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(visible, key = { it.id }) { item ->
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (item.isAppUpdate) "[App Update] ${item.title}" else item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (item.isAppUpdate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    val dlMb = item.downloadedBytes / (1024f * 1024f)
                                    val totMb = item.totalBytes / (1024f * 1024f)
                                    val spdKb = item.speedBytesPerSec / 1024L
                                    Text("${item.status} • ${"%.1f".format(dlMb)} / ${"%.1f".format(totMb)} MB • $spdKb KB/s", style = MaterialTheme.typography.bodyMedium)
                                    item.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                                }
                                Row {
                                    if (item.status == "FAILED" || item.status == "PAUSED") {
                                        IconButton(onClick = { viewModel.retry(item) }) { Icon(Icons.Rounded.Refresh, contentDescription = "Retry") }
                                    }
                                    IconButton(onClick = { viewModel.remove(item.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Remove") }
                                }
                            }
                            if (item.totalBytes > 0) {
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (item.downloadedBytes.toFloat() / item.totalBytes).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
