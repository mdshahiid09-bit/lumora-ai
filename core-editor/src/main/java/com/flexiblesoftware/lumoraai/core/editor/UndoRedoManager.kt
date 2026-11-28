package com.flexiblesoftware.lumoraai.core.editor

import com.flexiblesoftware.lumoraai.core.model.CanvasDocument

/**
 * Memory-bounded undo/redo history operating on immutable CanvasDocument models
 * (never retaining unlimited full-resolution bitmaps in memory).
 */
class UndoRedoManager(private val maxEntries: Int = 35) {
    private val undoStack = ArrayDeque<CanvasDocument>()
    private val redoStack = ArrayDeque<CanvasDocument>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoCount: Int get() = undoStack.size
    val redoCount: Int get() = redoStack.size

    fun recordSnapshot(previous: CanvasDocument) {
        if (undoStack.size >= maxEntries) {
            undoStack.removeFirst()
        }
        undoStack.addLast(previous)
        redoStack.clear()
    }

    fun undo(current: CanvasDocument): CanvasDocument? {
        val prev = undoStack.removeLastOrNull() ?: return null
        if (redoStack.size >= maxEntries) {
            redoStack.removeFirst()
        }
        redoStack.addLast(current)
        return prev
    }

    fun redo(current: CanvasDocument): CanvasDocument? {
        val next = redoStack.removeLastOrNull() ?: return null
        if (undoStack.size >= maxEntries) {
            undoStack.removeFirst()
        }
        undoStack.addLast(current)
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
