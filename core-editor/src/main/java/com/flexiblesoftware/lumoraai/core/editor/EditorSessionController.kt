package com.flexiblesoftware.lumoraai.core.editor

import android.graphics.Bitmap
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.database.ProjectRepository
import com.flexiblesoftware.lumoraai.core.model.CanvasBackground
import com.flexiblesoftware.lumoraai.core.model.CanvasDocument
import com.flexiblesoftware.lumoraai.core.model.EditorLayer
import com.flexiblesoftware.lumoraai.core.model.FilterSettings
import com.flexiblesoftware.lumoraai.core.model.ShapeType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

enum class SaveStatus { SAVED, UNSAVED, SAVING, ERROR }

data class EditorSessionState(
    val document: CanvasDocument? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val saveStatus: SaveStatus = SaveStatus.SAVED,
    val lastError: String? = null,
)

@Singleton
class EditorSessionController @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val renderer: CanvasRenderer,
    private val bitmapMemoryManager: BitmapMemoryManager,
) {
    private val undoRedo = UndoRedoManager()
    private val _state = MutableStateFlow(EditorSessionState())
    val state: StateFlow<EditorSessionState> = _state.asStateFlow()

    suspend fun openProject(projectId: String): AppResult<CanvasDocument> {
        return when (val res = projectRepository.loadDocument(projectId)) {
            is AppResult.Success -> {
                undoRedo.clear()
                _state.value = EditorSessionState(document = res.data, saveStatus = SaveStatus.SAVED)
                res
            }
            is AppResult.Error -> {
                _state.value = _state.value.copy(lastError = res.message)
                res
            }
        }
    }

    suspend fun createAndOpenProject(name: String, width: Int, height: Int): AppResult<CanvasDocument> {
        return when (val res = projectRepository.createProject(name, width, height)) {
            is AppResult.Success -> {
                undoRedo.clear()
                _state.value = EditorSessionState(document = res.data, saveStatus = SaveStatus.SAVED)
                res
            }
            is AppResult.Error -> res
        }
    }

    fun mutate(transform: (CanvasDocument) -> CanvasDocument) {
        val current = _state.value.document ?: return
        val next = transform(current)
        if (next == current) return
        undoRedo.recordSnapshot(current)
        _state.value = _state.value.copy(
            document = next,
            canUndo = undoRedo.canUndo,
            canRedo = undoRedo.canRedo,
            saveStatus = SaveStatus.UNSAVED,
        )
    }

    fun undo() {
        val current = _state.value.document ?: return
        val prev = undoRedo.undo(current) ?: return
        _state.value = _state.value.copy(
            document = prev,
            canUndo = undoRedo.canUndo,
            canRedo = undoRedo.canRedo,
            saveStatus = SaveStatus.UNSAVED,
        )
    }

    fun redo() {
        val current = _state.value.document ?: return
        val next = undoRedo.redo(current) ?: return
        _state.value = _state.value.copy(
            document = next,
            canUndo = undoRedo.canUndo,
            canRedo = undoRedo.canRedo,
            saveStatus = SaveStatus.UNSAVED,
        )
    }

    suspend fun save(isAutosaveRecovery: Boolean = false): AppResult<Unit> {
        val doc = _state.value.document ?: return AppResult.Error("No active project")
        _state.value = _state.value.copy(saveStatus = SaveStatus.SAVING)
        val thumbPath = runCatching {
            val thumb = renderer.render(doc, targetWidth = 360, targetHeight = (360 * doc.height / doc.width.coerceAtLeast(1)).coerceIn(180, 640))
            val saved = bitmapMemoryManager.saveBitmapToProjectAsset(thumb, doc.projectId, prefix = "thumb")
            thumb.recycle()
            (saved as? AppResult.Success)?.data
        }.getOrNull()

        val result = projectRepository.saveDocument(doc, thumbnailPath = thumbPath, isAutosaveRecovery = isAutosaveRecovery)
        _state.value = _state.value.copy(
            saveStatus = if (result is AppResult.Success) SaveStatus.SAVED else SaveStatus.ERROR,
            lastError = (result as? AppResult.Error)?.message,
        )
        return result
    }

    fun addTextLayer(text: String, fontSizeSp: Float = 44f, colorArgb: Long = 0xFFFFFFFF) {
        val layer = EditorLayer.TextLayer(
            id = UUID.randomUUID().toString(),
            name = text.take(18).ifBlank { "Text" },
            text = text,
            fontSizeSp = fontSizeSp,
            colorArgb = colorArgb,
        )
        mutate { doc -> doc.copy(layers = doc.layers + layer, activeLayerId = layer.id) }
    }

    fun addShapeLayer(shapeType: ShapeType, colorArgb: Long = 0xFF2979FF) {
        val layer = EditorLayer.ShapeLayer(
            id = UUID.randomUUID().toString(),
            name = shapeType.name.lowercase().replaceFirstChar { it.uppercase() },
            shapeType = shapeType,
            fillColorArgb = colorArgb,
        )
        mutate { doc -> doc.copy(layers = doc.layers + layer, activeLayerId = layer.id) }
    }

    fun addImageLayer(imagePath: String, name: String = "Image Layer") {
        val layer = EditorLayer.ImageLayer(
            id = UUID.randomUUID().toString(),
            name = name,
            imagePath = imagePath,
            originalImagePath = imagePath,
        )
        mutate { doc -> doc.copy(layers = doc.layers + layer, activeLayerId = layer.id) }
    }

    fun addStickerLayer(stickerKey: String, isCustomImage: Boolean = false, name: String = "Sticker") {
        val layer = EditorLayer.StickerLayer(
            id = UUID.randomUUID().toString(),
            name = name,
            stickerKey = stickerKey,
            isCustomImage = isCustomImage,
        )
        mutate { doc -> doc.copy(layers = doc.layers + layer, activeLayerId = layer.id) }
    }

    fun deleteLayer(layerId: String) {
        mutate { doc ->
            val updated = doc.layers.filterNot { it.id == layerId }
            doc.copy(
                layers = updated,
                activeLayerId = if (doc.activeLayerId == layerId) updated.lastOrNull()?.id else doc.activeLayerId,
            )
        }
    }

    fun duplicateLayer(layerId: String) {
        mutate { doc ->
            val orig = doc.layers.find { it.id == layerId } ?: return@mutate doc
            val newId = UUID.randomUUID().toString()
            val copy = when (orig) {
                is EditorLayer.ImageLayer -> orig.copy(id = newId, name = "${orig.name} Copy", transform = orig.transform.copy(x = orig.transform.x + 24f, y = orig.transform.y + 24f))
                is EditorLayer.TextLayer -> orig.copy(id = newId, name = "${orig.name} Copy", transform = orig.transform.copy(x = orig.transform.x + 24f, y = orig.transform.y + 24f))
                is EditorLayer.ShapeLayer -> orig.copy(id = newId, name = "${orig.name} Copy", transform = orig.transform.copy(x = orig.transform.x + 24f, y = orig.transform.y + 24f))
                is EditorLayer.StickerLayer -> orig.copy(id = newId, name = "${orig.name} Copy", transform = orig.transform.copy(x = orig.transform.x + 24f, y = orig.transform.y + 24f))
            }
            doc.copy(layers = doc.layers + copy, activeLayerId = newId)
        }
    }

    fun reorderLayer(fromIndex: Int, toIndex: Int) {
        mutate { doc ->
            if (fromIndex !in doc.layers.indices || toIndex !in doc.layers.indices) return@mutate doc
            val mutable = doc.layers.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            doc.copy(layers = mutable)
        }
    }

    fun setBackground(background: CanvasBackground) {
        mutate { it.copy(background = background) }
    }

    fun updateGlobalFilters(filters: FilterSettings) {
        mutate { it.copy(globalFilters = filters) }
    }

    fun renderPreviewBitmap(maxDim: Int = 1080): Bitmap? {
        val doc = _state.value.document ?: return null
        val scale = minOf(1f, maxDim.toFloat() / maxOf(doc.width, doc.height).coerceAtLeast(1))
        return renderer.render(
            document = doc,
            targetWidth = (doc.width * scale).toInt().coerceAtLeast(64),
            targetHeight = (doc.height * scale).toInt().coerceAtLeast(64),
            includeGuides = true,
        )
    }
}
