package com.flexiblesoftware.lumoraai.feature.projects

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.database.ProjectRepository
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraEmptyState
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraGradientButton
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.model.ProjectMetadata
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProjectsViewModel @Inject constructor(
    private val repository: ProjectRepository,
    private val session: EditorSessionController,
) : ViewModel() {
    val projects: StateFlow<List<ProjectMetadata>> =
        repository.observeProjects().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun open(projectId: String, onOpened: () -> Unit) {
        viewModelScope.launch {
            if (session.openProject(projectId) is AppResult.Success) onOpened()
        }
    }

    fun rename(projectId: String, newName: String) {
        viewModelScope.launch { repository.renameProject(projectId, newName) }
    }

    fun duplicate(projectId: String) {
        viewModelScope.launch { repository.duplicateProject(projectId) }
    }

    fun delete(projectId: String) {
        viewModelScope.launch { repository.deleteProject(projectId) }
    }
}

/** Screen 17: Project Library */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectLibraryScreen(
    onCreateNew: () -> Unit,
    onOpenDetails: (String) -> Unit,
    onOpenEditor: () -> Unit,
    onBack: () -> Unit,
    viewModel: ProjectsViewModel = hiltViewModel(),
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val filtered = projects.filter { it.name.contains(query, ignoreCase = true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Project Library") },
                actions = {
                    IconButton(onClick = onCreateNew) { Icon(Icons.Rounded.Add, contentDescription = "New") }
                    OutlinedButton(onClick = onBack) { Text("Back") }
                },
            )
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search projects") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Spacer(Modifier.height(12.dp))
            if (filtered.isEmpty()) {
                LumoraEmptyState(
                    icon = Icons.Rounded.FolderOpen,
                    title = "No Projects Found",
                    subtitle = "Create a new Lumora project to start designing.",
                    actionLabel = "New Project",
                    onAction = onCreateNew,
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { proj ->
                        GlassCard(onClick = { onOpenDetails(proj.id) }) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${proj.width}x${proj.height} • ${proj.layerCount} layers • v${proj.schemaVersion}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (proj.hasUnsavedChanges) {
                                        Text("Autosave recovery available", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Row {
                                    IconButton(onClick = { viewModel.duplicate(proj.id) }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate") }
                                    IconButton(onClick = { viewModel.delete(proj.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete") }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { viewModel.open(proj.id, onOpenEditor) }) { Text("Open in Editor") }
                        }
                    }
                }
            }
        }
    }
}

/** Screen 18: Project Details */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailsScreen(
    projectId: String,
    onOpenEditor: () -> Unit,
    onBack: () -> Unit,
    viewModel: ProjectsViewModel = hiltViewModel(),
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val project = projects.find { it.id == projectId }
    var renameText by remember(project?.name) { mutableStateOf(project?.name ?: "") }

    Scaffold(topBar = { TopAppBar(title = { Text("Project Details") }) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (project == null) {
                Text("Project not found.", color = MaterialTheme.colorScheme.error)
            } else {
                GlassCard {
                    Text(project.name, style = MaterialTheme.typography.headlineMedium)
                    Text("Dimensions: ${project.width} x ${project.height} px", style = MaterialTheme.typography.bodyMedium)
                    Text("Layers: ${project.layerCount}", style = MaterialTheme.typography.bodyMedium)
                    Text("Schema Version: v${project.schemaVersion}", style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Rename Project") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedButton(
                    onClick = { if (renameText.isNotBlank()) viewModel.rename(project.id, renameText) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save Name") }
                LumoraGradientButton(
                    text = "Open in Manual Editor",
                    onClick = { viewModel.open(project.id, onOpenEditor) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}
