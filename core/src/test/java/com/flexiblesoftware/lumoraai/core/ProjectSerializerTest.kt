package com.flexiblesoftware.lumoraai.core

import com.flexiblesoftware.lumoraai.core.model.CanvasBackground
import com.flexiblesoftware.lumoraai.core.model.CanvasDocument
import com.flexiblesoftware.lumoraai.core.model.EditorLayer
import com.flexiblesoftware.lumoraai.core.model.ProjectSerializer
import com.flexiblesoftware.lumoraai.core.model.ShapeType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProjectSerializerTest {
    @Test
    fun roundTripSerializationPreservesAllLayersAndBackground() {
        val doc = CanvasDocument(
            projectId = "proj-1",
            name = "Poster",
            width = 1080,
            height = 1350,
            background = CanvasBackground.Gradient(0xFF00E5FF, 0xFF7C4DFF),
            layers = listOf(
                EditorLayer.TextLayer(id = "t1", text = "Lumora AI", fontSizeSp = 56f),
                EditorLayer.ShapeLayer(id = "s1", shapeType = ShapeType.CIRCLE, fillColorArgb = 0xFF2979FF),
            ),
            activeLayerId = "t1",
        )
        val encoded = ProjectSerializer.encode(doc)
        val decoded = ProjectSerializer.decode(encoded)
        assertThat(decoded).isEqualTo(doc)
        assertThat(decoded.layers).hasSize(2)
    }
}
