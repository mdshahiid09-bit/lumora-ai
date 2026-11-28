package com.flexiblesoftware.lumoraai.core.ai

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test

class AssistantToolRegistryTest {
    @Test
    fun rejectsDisallowedArbitraryTools() {
        val result = AssistantToolRegistry.validate("execute_shell", buildJsonObject { put("cmd", "rm -rf /") })
        assertThat(result.isFailure).isTrue()
    }

    @Test
    fun validatesWhitelistedAddTextAndClampsFontSize() {
        val result = AssistantToolRegistry.validate(
            "add_text",
            buildJsonObject {
                put("text", "Summer Sale")
                put("fontSizeSp", 999f)
                put("colorHex", "#00E5FF")
            },
        )
        assertThat(result.isSuccess).isTrue()
        val call = result.getOrThrow() as ValidatedEditorToolCall.AddText
        assertThat(call.text).isEqualTo("Summer Sale")
        assertThat(call.fontSizeSp).isEqualTo(220f)
        assertThat(call.isDestructive).isFalse()
    }

    @Test
    fun deleteLayerIsFlaggedAsDestructive() {
        val call = AssistantToolRegistry.validate("delete_layer", buildJsonObject {}).getOrThrow()
        assertThat(call.isDestructive).isTrue()
    }

    @Test
    fun modelCatalogDistinguishesTextModelsFromImageEditingModels() {
        assertThat(AiModelCatalog.isKnownImageModel("gemini-3.6-flash")).isFalse()
        assertThat(AiModelCatalog.isKnownImageModel("gemini-nano-banana-2.1")).isTrue()
        assertThat(AiModelCatalog.isKnownImageModel("gemini-3-pro-image")).isTrue()
    }
}
