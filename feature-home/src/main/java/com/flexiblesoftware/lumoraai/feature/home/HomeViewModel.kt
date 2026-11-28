package com.flexiblesoftware.lumoraai.feature.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.database.ExportRecordDao
import com.flexiblesoftware.lumoraai.core.database.ExportRecordEntity
import com.flexiblesoftware.lumoraai.core.database.ProjectRepository
import com.flexiblesoftware.lumoraai.core.database.SettingsRepository
import com.flexiblesoftware.lumoraai.core.editor.BitmapMemoryManager
import com.flexiblesoftware.lumoraai.core.editor.EditorSessionController
import com.flexiblesoftware.lumoraai.core.model.ProjectMetadata
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    exportRecordDao: ExportRecordDao,
    private val settingsRepository: SettingsRepository,
    private val editorSession: EditorSessionController,
    private val bitmapMemoryManager: BitmapMemoryManager,
) : ViewModel() {

    val recentProjects: StateFlow<List<ProjectMetadata>> =
        projectRepository.observeProjects().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentExports: StateFlow<List<ExportRecordEntity>> =
        exportRecordDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(onboardingCompleted = true) }
        }
    }

    fun createProject(name: String, width: Int, height: Int, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val res = editorSession.createAndOpenProject(name.ifBlank { "Untitled Design" }, width, height)
            if (res is AppResult.Success) {
                onCreated(res.data.projectId)
            }
        }
    }

    fun openProject(projectId: String, onOpened: () -> Unit) {
        viewModelScope.launch {
            val res = editorSession.openProject(projectId)
            if (res is AppResult.Success) onOpened()
        }
    }

    fun importImageAsNewProject(uri: Uri, onReady: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val created = editorSession.createAndOpenProject("Photo Edit", 1080, 1080)
            if (created is AppResult.Success) {
                when (val imported = bitmapMemoryManager.importUriToProjectAsset(uri, created.data.projectId)) {
                    is AppResult.Success -> {
                        editorSession.addImageLayer(imported.data, "Imported Photo")
                        editorSession.save()
                        onReady()
                    }
                    is AppResult.Error -> onError(imported.message)
                }
            } else if (created is AppResult.Error) {
                onError(created.message)
            }
        }
    }
}
