package com.flexiblesoftware.lumoraai.core.ai

import com.flexiblesoftware.lumoraai.core.network.GeminiFunctionDeclaration
import com.flexiblesoftware.lumoraai.core.network.GeminiToolDeclaration
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Controlled tool-calling architecture for the Gemini AI Assistant.
 * Only explicitly whitelisted editor actions are permitted; arbitrary code or shell execution is impossible.
 */
sealed interface ValidatedEditorToolCall {
    val toolName: String
    val isDestructive: Boolean
    val summary: String

    data class AddText(val text: String, val fontSizeSp: Float, val colorHex: String) : ValidatedEditorToolCall {
        override val toolName = "add_text"
        override val isDestructive = false
        override val summary = "Add text layer: "$text""
    }

    data class UpdateText(val text: String) : ValidatedEditorToolCall {
        override val toolName = "update_text"
        override val isDestructive = false
        override val summary = "Update selected text to "$text""
    }

    data class DeleteLayer(val layerId: String?) : ValidatedEditorToolCall {
        override val toolName = "delete_layer"
        override val isDestructive = true
        override val summary = "Delete ${layerId?.let { "layer $it" } ?: "selected layer"}"
    }

    data class DuplicateLayer(val layerId: String?) : ValidatedEditorToolCall {
        override val toolName = "duplicate_layer"
        override val isDestructive = false
        override val summary = "Duplicate ${layerId?.let { "layer $it" } ?: "selected layer"}"
    }

    data class ChangeBackground(val colorHex: String) : ValidatedEditorToolCall {
        override val toolName = "change_background"
        override val isDestructive = false
        override val summary = "Change canvas background to $colorHex"
    }

    data class ApplyFilter(val preset: String, val intensity: Float) : ValidatedEditorToolCall {
        override val toolName = "apply_filter"
        override val isDestructive = false
        override val summary = "Apply '$preset' filter"
    }

    data class ApplyShadow(val enabled: Boolean, val radius: Float) : ValidatedEditorToolCall {
        override val toolName = "apply_shadow"
        override val isDestructive = false
        override val summary = if (enabled) "Enable drop shadow (radius $radius)" else "Disable drop shadow"
    }

    data class CreateShape(val shapeType: String, val colorHex: String) : ValidatedEditorToolCall {
        override val toolName = "create_shape"
        override val isDestructive = false
        override val summary = "Create $shapeType shape ($colorHex)"
    }

    data class ResizeImage(val width: Int, val height: Int) : ValidatedEditorToolCall {
        override val toolName = "resize_image"
        override val isDestructive = false
        override val summary = "Resize canvas to ${width}x${height}"
    }

    data class CropImage(val aspectRatio: String) : ValidatedEditorToolCall {
        override val toolName = "crop_image"
        override val isDestructive = true
        override val summary = "Crop active image to $aspectRatio"
    }

    data class CreateLayer(val name: String) : ValidatedEditorToolCall {
        override val toolName = "create_layer"
        override val isDestructive = false
        override val summary = "Create layer '$name'"
    }

    data class SelectObject(val targetDescription: String) : ValidatedEditorToolCall {
        override val toolName = "select_object"
        override val isDestructive = false
        override val summary = "Open Magic Editor to select '$targetDescription'"
    }

    data object RemoveBackground : ValidatedEditorToolCall {
        override val toolName = "remove_background"
        override val isDestructive = true
        override val summary = "Remove background using on-device ML Kit segmentation"
    }

    data class StartAiEdit(val prompt: String) : ValidatedEditorToolCall {
        override val toolName = "start_ai_edit"
        override val isDestructive = false
        override val summary = "Start AI Edit with prompt: "$prompt""
    }

    data class ExportDesign(val format: String) : ValidatedEditorToolCall {
        override val toolName = "export_design"
        override val isDestructive = false
        override val summary = "Export current design as $format"
    }
}

object AssistantToolRegistry {
    val allowedToolNames = setOf(
        "add_text", "update_text", "delete_layer", "duplicate_layer",
        "change_background", "apply_filter", "apply_shadow", "create_shape",
        "resize_image", "crop_image", "create_layer", "select_object",
        "remove_background", "start_ai_edit", "export_design",
    )

    fun declarations(): List<GeminiToolDeclaration> = listOf(
        GeminiToolDeclaration(
            functionDeclarations = listOf(
                decl("add_text", "Add a new text layer to the canvas.", mapOf("text" to "string", "fontSizeSp" to "number", "colorHex" to "string"), listOf("text")),
                decl("update_text", "Update the text content of the currently selected text layer.", mapOf("text" to "string"), listOf("text")),
                decl("delete_layer", "Delete the active layer or specified layerId (requires confirmation).", mapOf("layerId" to "string")),
                decl("duplicate_layer", "Duplicate the active layer or specified layerId.", mapOf("layerId" to "string")),
                decl("change_background", "Change the canvas solid background color using hex #RRGGBB.", mapOf("colorHex" to "string"), listOf("colorHex")),
                decl("apply_filter", "Apply a filter preset (Cinematic, Vivid, Warm, Cool, Noir, Vintage, None).", mapOf("preset" to "string", "intensity" to "number"), listOf("preset")),
                decl("apply_shadow", "Enable or disable a drop shadow on the active layer.", mapOf("enabled" to "boolean", "radius" to "number"), listOf("enabled")),
                decl("create_shape", "Add a shape layer (RECTANGLE, CIRCLE, LINE, ARROW).", mapOf("shapeType" to "string", "colorHex" to "string"), listOf("shapeType")),
                decl("resize_image", "Resize the project canvas width and height in pixels (256..4096).", mapOf("width" to "integer", "height" to "integer"), listOf("width", "height")),
                decl("crop_image", "Crop the active image layer to an aspect ratio (1:1, 4:5, 16:9, 9:16).", mapOf("aspectRatio" to "string"), listOf("aspectRatio")),
                decl("create_layer", "Create a new named layer.", mapOf("name" to "string"), listOf("name")),
                decl("select_object", "Launch Magic Editor subject selection for an object.", mapOf("targetDescription" to "string"), listOf("targetDescription")),
                decl("remove_background", "Remove the background of the active image layer.", emptyMap()),
                decl("start_ai_edit", "Launch AI Photo Editor with a pre-filled editing prompt.", mapOf("prompt" to "string"), listOf("prompt")),
                decl("export_design", "Export the current design (PNG, JPEG, WEBP).", mapOf("format" to "string"), listOf("format")),
            )
        )
    )

    fun validate(name: String, args: JsonObject?): Result<ValidatedEditorToolCall> {
        if (name !in allowedToolNames) {
            return Result.failure(IllegalArgumentException("Disallowed tool requested: $name"))
        }
        val a = args ?: buildJsonObject {}
        fun str(key: String) = a[key]?.jsonPrimitive?.contentOrNull?.trim()
        return runCatching {
            when (name) {
                "add_text" -> {
                    val text = str("text")?.takeIf { it.isNotBlank() } ?: error("text is required")
                    val size = (a["fontSizeSp"]?.jsonPrimitive?.floatOrNull ?: 44f).coerceIn(10f, 220f)
                    val hex = sanitizeHex(str("colorHex") ?: "#FFFFFF")
                    ValidatedEditorToolCall.AddText(text.take(500), size, hex)
                }
                "update_text" -> {
                    val text = str("text")?.takeIf { it.isNotBlank() } ?: error("text is required")
                    ValidatedEditorToolCall.UpdateText(text.take(500))
                }
                "delete_layer" -> ValidatedEditorToolCall.DeleteLayer(str("layerId"))
                "duplicate_layer" -> ValidatedEditorToolCall.DuplicateLayer(str("layerId"))
                "change_background" -> ValidatedEditorToolCall.ChangeBackground(sanitizeHex(str("colorHex") ?: "#0E1117"))
                "apply_filter" -> {
                    val preset = str("preset")?.takeIf { it.isNotBlank() } ?: "Cinematic"
                    val intensity = (a["intensity"]?.jsonPrimitive?.floatOrNull ?: 1f).coerceIn(0f, 1f)
                    ValidatedEditorToolCall.ApplyFilter(preset, intensity)
                }
                "apply_shadow" -> {
                    val enabled = a["enabled"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: true
                    val radius = (a["radius"]?.jsonPrimitive?.floatOrNull ?: 12f).coerceIn(1f, 40f)
                    ValidatedEditorToolCall.ApplyShadow(enabled, radius)
                }
                "create_shape" -> {
                    val shape = (str("shapeType") ?: "RECTANGLE").uppercase()
                    require(shape in setOf("RECTANGLE", "CIRCLE", "LINE", "ARROW")) { "Unsupported shapeType: $shape" }
                    ValidatedEditorToolCall.CreateShape(shape, sanitizeHex(str("colorHex") ?: "#2979FF"))
                }
                "resize_image" -> {
                    val w = (a["width"]?.jsonPrimitive?.intOrNull ?: 1080).coerceIn(256, 4096)
                    val h = (a["height"]?.jsonPrimitive?.intOrNull ?: 1080).coerceIn(256, 4096)
                    ValidatedEditorToolCall.ResizeImage(w, h)
                }
                "crop_image" -> ValidatedEditorToolCall.CropImage(str("aspectRatio") ?: "1:1")
                "create_layer" -> ValidatedEditorToolCall.CreateLayer(str("name")?.takeIf { it.isNotBlank() } ?: "New Layer")
                "select_object" -> ValidatedEditorToolCall.SelectObject(str("targetDescription") ?: "subject")
                "remove_background" -> ValidatedEditorToolCall.RemoveBackground
                "start_ai_edit" -> {
                    val prompt = str("prompt")?.takeIf { it.isNotBlank() } ?: error("prompt is required")
                    ValidatedEditorToolCall.StartAiEdit(prompt.take(1000))
                }
                "export_design" -> {
                    val fmt = (str("format") ?: "PNG").uppercase()
                    require(fmt in setOf("PNG", "JPEG", "WEBP")) { "Unsupported export format: $fmt" }
                    ValidatedEditorToolCall.ExportDesign(fmt)
                }
                else -> error("Unknown tool: $name")
            }
        }
    }

    private fun sanitizeHex(raw: String): String {
        val cleaned = raw.trim().removePrefix("#")
        return if (cleaned.matches(Regex("^[0-9A-Fa-f]{6}$")) || cleaned.matches(Regex("^[0-9A-Fa-f]{8}$"))) {
            "#$cleaned"
        } else {
            "#FFFFFF"
        }
    }

    private fun decl(
        name: String,
        description: String,
        props: Map<String, String>,
        required: List<String> = emptyList(),
    ) = GeminiFunctionDeclaration(
        name = name,
        description = description,
        parameters = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                props.forEach { (k, t) ->
                    put(k, buildJsonObject { put("type", t) })
                }
            })
            if (required.isNotEmpty()) {
                put("required", buildJsonArray { required.forEach { add(JsonPrimitive(it)) } })
            }
        },
    )
}
