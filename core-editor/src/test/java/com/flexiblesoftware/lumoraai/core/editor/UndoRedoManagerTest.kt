package com.flexiblesoftware.lumoraai.core.editor

import com.flexiblesoftware.lumoraai.core.model.CanvasDocument
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UndoRedoManagerTest {
    @Test
    fun undoAndRedoRestoreDocumentStatesAccurately() {
        val manager = UndoRedoManager(maxEntries = 3)
        val v1 = CanvasDocument(projectId = "p1", name = "v1")
        val v2 = v1.copy(name = "v2")
        val v3 = v1.copy(name = "v3")

        manager.recordSnapshot(v1)
        manager.recordSnapshot(v2)
        assertThat(manager.canUndo).isTrue()
        assertThat(manager.canRedo).isFalse()

        val undone1 = manager.undo(v3)
        assertThat(undone1?.name).isEqualTo("v2")
        assertThat(manager.canRedo).isTrue()

        val redone1 = manager.redo(undone1!!)
        assertThat(redone1?.name).isEqualTo("v3")
    }

    @Test
    fun undoStackRespectsMemoryBoundMaxEntries() {
        val manager = UndoRedoManager(maxEntries = 2)
        val base = CanvasDocument(projectId = "p1", name = "0")
        manager.recordSnapshot(base.copy(name = "1"))
        manager.recordSnapshot(base.copy(name = "2"))
        manager.recordSnapshot(base.copy(name = "3"))
        assertThat(manager.undoCount).isEqualTo(2)
    }
}
