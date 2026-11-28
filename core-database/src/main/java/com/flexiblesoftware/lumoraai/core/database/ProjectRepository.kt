package com.flexiblesoftware.lumoraai.core.database

import android.content.Context
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.common.DispatcherProvider
import com.flexiblesoftware.lumoraai.core.model.CanvasDocument
import com.flexiblesoftware.lumoraai.core.model.ProjectMetadata
import com.flexiblesoftware.lumoraai.core.model.ProjectSerializer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProjectRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projectDao: ProjectDao,
    private val dispatchers: DispatcherProvider,
) {
    private val projectsRoot: File
        get() = File(context.filesDir, "projects").apply { mkdirs() }

    fun observeProjects(): Flow<List<ProjectMetadata>> =
        projectDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun createProject(name: String, width: Int, height: Int): AppResult<CanvasDocument> =
        withContext(dispatchers.io) {
            runCatching {
                val id = UUID.randomUUID().toString()
                val dir = File(projectsRoot, id).apply { mkdirs() }
                val file = File(dir, "project.lumora.json")
                val doc = CanvasDocument(projectId = id, name = name, width = width, height = height)
                file.writeText(ProjectSerializer.encode(doc))
                val now = System.currentTimeMillis()
                projectDao.upsert(
                    ProjectEntity(
                        id = id,
                        name = name,
                        width = width,
                        height = height,
                        schemaVersion = doc.schemaVersion,
                        thumbnailPath = null,
                        projectFilePath = file.absolutePath,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now,
                        hasUnsavedChanges = false,
                        layerCount = 0,
                    )
                )
                doc
            }.fold(
                onSuccess = { AppResult.Success(it) },
                onFailure = { AppResult.Error("Failed to create project: ${it.message}", it) },
            )
        }

    suspend fun loadDocument(projectId: String): AppResult<CanvasDocument> =
        withContext(dispatchers.io) {
            runCatching {
                val entity = projectDao.getById(projectId)
                    ?: return@withContext AppResult.Error("Project not found")
                val recoveryFile = File(File(entity.projectFilePath).parentFile, "autosave_recovery.json")
                val targetFile = if (recoveryFile.exists() && recoveryFile.lastModified() > File(entity.projectFilePath).lastModified()) {
                    recoveryFile
                } else {
                    File(entity.projectFilePath)
                }
                ProjectSerializer.decode(targetFile.readText())
            }.fold(
                onSuccess = { AppResult.Success(it) },
                onFailure = { AppResult.Error("Failed to load project: ${it.message}", it) },
            )
        }

    suspend fun saveDocument(
        document: CanvasDocument,
        thumbnailPath: String? = null,
        isAutosaveRecovery: Boolean = false,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            val dir = File(projectsRoot, document.projectId).apply { mkdirs() }
            val mainFile = File(dir, "project.lumora.json")
            val target = if (isAutosaveRecovery) File(dir, "autosave_recovery.json") else mainFile
            target.writeText(ProjectSerializer.encode(document))
            if (!isAutosaveRecovery) {
                File(dir, "autosave_recovery.json").delete()
            }
            val existing = projectDao.getById(document.projectId)
            val now = System.currentTimeMillis()
            projectDao.upsert(
                ProjectEntity(
                    id = document.projectId,
                    name = document.name,
                    width = document.width,
                    height = document.height,
                    schemaVersion = document.schemaVersion,
                    thumbnailPath = thumbnailPath ?: existing?.thumbnailPath,
                    projectFilePath = mainFile.absolutePath,
                    createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                    updatedAtEpochMs = now,
                    hasUnsavedChanges = isAutosaveRecovery,
                    layerCount = document.layers.size,
                )
            )
        }.fold(
            onSuccess = { AppResult.Success(Unit) },
            onFailure = { AppResult.Error("Failed to save project: ${it.message}", it) },
        )
    }

    suspend fun renameProject(projectId: String, newName: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                projectDao.rename(projectId, newName.trim(), System.currentTimeMillis())
                val entity = projectDao.getById(projectId)
                if (entity != null) {
                    val file = File(entity.projectFilePath)
                    if (file.exists()) {
                        val doc = ProjectSerializer.decode(file.readText()).copy(name = newName.trim())
                        file.writeText(ProjectSerializer.encode(doc))
                    }
                }
            }.fold(
                onSuccess = { AppResult.Success(Unit) },
                onFailure = { AppResult.Error("Rename failed: ${it.message}", it) },
            )
        }

    suspend fun duplicateProject(projectId: String): AppResult<ProjectMetadata> =
        withContext(dispatchers.io) {
            runCatching {
                val orig = projectDao.getById(projectId)
                    ?: return@withContext AppResult.Error("Original project not found")
                val origDoc = ProjectSerializer.decode(File(orig.projectFilePath).readText())
                val newId = UUID.randomUUID().toString()
                val newDir = File(projectsRoot, newId).apply { mkdirs() }
                val newFile = File(newDir, "project.lumora.json")
                val copyDoc = origDoc.copy(projectId = newId, name = "${origDoc.name} (Copy)")
                newFile.writeText(ProjectSerializer.encode(copyDoc))
                val now = System.currentTimeMillis()
                val copyEntity = orig.copy(
                    id = newId,
                    name = copyDoc.name,
                    projectFilePath = newFile.absolutePath,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                    hasUnsavedChanges = false,
                )
                projectDao.upsert(copyEntity)
                copyEntity.toDomain()
            }.fold(
                onSuccess = { AppResult.Success(it) },
                onFailure = { AppResult.Error("Duplicate failed: ${it.message}", it) },
            )
        }

    suspend fun deleteProject(projectId: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                projectDao.deleteById(projectId)
                File(projectsRoot, projectId).deleteRecursively()
            }.fold(
                onSuccess = { AppResult.Success(Unit) },
                onFailure = { AppResult.Error("Delete failed: ${it.message}", it) },
            )
        }

    private fun ProjectEntity.toDomain() = ProjectMetadata(
        id = id,
        name = name,
        width = width,
        height = height,
        schemaVersion = schemaVersion,
        thumbnailPath = thumbnailPath,
        projectFilePath = projectFilePath,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
        hasUnsavedChanges = hasUnsavedChanges,
        layerCount = layerCount,
    )
}
