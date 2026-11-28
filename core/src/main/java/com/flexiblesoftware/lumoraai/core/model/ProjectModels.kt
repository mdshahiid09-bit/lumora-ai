package com.flexiblesoftware.lumoraai.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

const val CURRENT_PROJECT_SCHEMA_VERSION = 1

@Serializable
data class ProjectMetadata(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val width: Int = 1080,
    val height: Int = 1080,
    val schemaVersion: Int = CURRENT_PROJECT_SCHEMA_VERSION,
    val thumbnailPath: String? = null,
    val projectFilePath: String,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val hasUnsavedChanges: Boolean = false,
    val layerCount: Int = 0,
)

@Serializable
data class CanvasDocument(
    val schemaVersion: Int = CURRENT_PROJECT_SCHEMA_VERSION,
    val projectId: String,
    val name: String,
    val width: Int = 1080,
    val height: Int = 1080,
    val background: CanvasBackground = CanvasBackground.Solid(0xFF0E1117),
    val layers: List<EditorLayer> = emptyList(),
    val activeLayerId: String? = null,
    val globalFilters: FilterSettings = FilterSettings(),
    val showGrid: Boolean = false,
    val snapToGuides: Boolean = true,
    val showSafeArea: Boolean = false,
)

@Serializable
sealed interface CanvasBackground {
    @Serializable
    @SerialName("transparent")
    data object Transparent : CanvasBackground

    @Serializable
    @SerialName("solid")
    data class Solid(val colorArgb: Long) : CanvasBackground

    @Serializable
    @SerialName("gradient")
    data class Gradient(
        val startColorArgb: Long,
        val endColorArgb: Long,
        val angleDegrees: Float = 135f,
    ) : CanvasBackground

    @Serializable
    @SerialName("image")
    data class Image(val filePath: String) : CanvasBackground
}

@Serializable
data class LayerTransform(
    val x: Float = 0f,
    val y: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
)

@Serializable
enum class LayerBlendMode {
    NORMAL,
    MULTIPLY,
    SCREEN,
    OVERLAY,
    DARKEN,
    LIGHTEN,
    SOFT_LIGHT,
    HARD_LIGHT,
    DIFFERENCE,
}

@Serializable
data class FilterSettings(
    val brightness: Float = 0f,      // -1f..1f
    val contrast: Float = 1f,        // 0.2f..2.5f
    val saturation: Float = 1f,      // 0f..2.5f
    val exposure: Float = 0f,        // -1f..1f
    val temperature: Float = 0f,     // -1f..1f
    val tint: Float = 0f,            // -1f..1f
    val highlights: Float = 0f,      // -1f..1f
    val shadows: Float = 0f,         // -1f..1f
    val sharpness: Float = 0f,       // 0f..1f
    val blurRadius: Float = 0f,      // 0f..25f
    val vignette: Float = 0f,        // 0f..1f
    val grayscale: Boolean = false,
    val sepia: Boolean = false,
    val presetName: String = "None",
)

@Serializable
data class DropShadowStyle(
    val enabled: Boolean = false,
    val colorArgb: Long = 0xAA000000,
    val radius: Float = 12f,
    val dx: Float = 4f,
    val dy: Float = 6f,
)

@Serializable
sealed interface EditorLayer {
    val id: String
    val name: String
    val visible: Boolean
    val locked: Boolean
    val opacity: Float
    val blendMode: LayerBlendMode
    val transform: LayerTransform
    val shadow: DropShadowStyle
    val groupId: String?

    @Serializable
    @SerialName("image")
    data class ImageLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String = "Image Layer",
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
        override val transform: LayerTransform = LayerTransform(),
        override val shadow: DropShadowStyle = DropShadowStyle(),
        override val groupId: String? = null,
        val imagePath: String,
        val originalImagePath: String = imagePath,
        val cropLeftFraction: Float = 0f,
        val cropTopFraction: Float = 0f,
        val cropRightFraction: Float = 1f,
        val cropBottomFraction: Float = 1f,
        val filters: FilterSettings = FilterSettings(),
        val maskPath: String? = null,
    ) : EditorLayer

    @Serializable
    @SerialName("text")
    data class TextLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String = "Text Layer",
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
        override val transform: LayerTransform = LayerTransform(),
        override val shadow: DropShadowStyle = DropShadowStyle(),
        override val groupId: String? = null,
        val text: String = "Lumora AI",
        val fontFamily: String = "sans-serif",
        val customFontPath: String? = null,
        val fontSizeSp: Float = 42f,
        val fontWeight: Int = 700,
        val colorArgb: Long = 0xFFFFFFFF,
        val useGradient: Boolean = false,
        val gradientStartArgb: Long = 0xFF00E5FF,
        val gradientEndArgb: Long = 0xFF7C4DFF,
        val letterSpacingEm: Float = 0f,
        val lineSpacingMultiplier: Float = 1.2f,
        val alignment: TextAlignMode = TextAlignMode.CENTER,
        val outlineEnabled: Boolean = false,
        val outlineColorArgb: Long = 0xFF000000,
        val outlineWidthPx: Float = 4f,
        val backgroundEnabled: Boolean = false,
        val backgroundColorArgb: Long = 0x88000000,
        val backgroundCornerRadiusPx: Float = 12f,
        val curveRadius: Float = 0f, // 0 = flat, >0 = arch up, <0 = arch down
    ) : EditorLayer

    @Serializable
    @SerialName("shape")
    data class ShapeLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String = "Shape Layer",
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
        override val transform: LayerTransform = LayerTransform(),
        override val shadow: DropShadowStyle = DropShadowStyle(),
        override val groupId: String? = null,
        val shapeType: ShapeType = ShapeType.RECTANGLE,
        val widthPx: Float = 320f,
        val heightPx: Float = 220f,
        val fillColorArgb: Long = 0xFF2979FF,
        val useGradientFill: Boolean = false,
        val gradientEndArgb: Long = 0xFF7C4DFF,
        val strokeColorArgb: Long = 0xFFFFFFFF,
        val strokeWidthPx: Float = 0f,
        val cornerRadiusPx: Float = 24f,
        val blurRadius: Float = 0f,
    ) : EditorLayer

    @Serializable
    @SerialName("sticker")
    data class StickerLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String = "Sticker",
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
        override val transform: LayerTransform = LayerTransform(),
        override val shadow: DropShadowStyle = DropShadowStyle(),
        override val groupId: String? = null,
        val stickerKey: String, // built-in vector asset key or custom image path
        val isCustomImage: Boolean = false,
        val tintColorArgb: Long? = null,
        val sizePx: Float = 240f,
    ) : EditorLayer
}

@Serializable
enum class TextAlignMode { LEFT, CENTER, RIGHT }

@Serializable
enum class ShapeType { RECTANGLE, CIRCLE, LINE, ARROW }

@Serializable
enum class ExportFormat { PNG, JPEG, WEBP }

@Serializable
data class ExportConfig(
    val format: ExportFormat = ExportFormat.PNG,
    val quality: Int = 95,
    val width: Int = 1080,
    val height: Int = 1080,
    val transparentBackground: Boolean = false,
    val fileName: String = "lumora_export",
)

@Serializable
data class ExportRecord(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val fileName: String,
    val filePath: String,
    val format: ExportFormat,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
data class AiEditHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String?,
    val prompt: String,
    val modelId: String,
    val operationType: String,
    val inputImagePath: String?,
    val outputImagePath: String?,
    val status: String,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
)
