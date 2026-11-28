package com.flexiblesoftware.lumoraai.core.ai

enum class AiCapability {
    TEXT_GENERATION,
    IMAGE_UNDERSTANDING,
    IMAGE_GENERATION,
    IMAGE_EDITING,
}

data class GeminiModelDescriptor(
    val id: String,
    val displayName: String,
    val capabilities: Set<AiCapability>,
    val mayIncurPaidImageQuota: Boolean,
    val notes: String,
)

/**
 * Centralized Gemini API model registry verified against Google AI Studio docs (Nov 2026).
 * Users can override any model ID in Settings -> AI Settings.
 */
object AiModelCatalog {
    val recommendedModels: List<GeminiModelDescriptor> = listOf(
        GeminiModelDescriptor(
            id = "gemini-3.6-flash",
            displayName = "Gemini 3.6 Flash",
            capabilities = setOf(AiCapability.TEXT_GENERATION, AiCapability.IMAGE_UNDERSTANDING),
            mayIncurPaidImageQuota = false,
            notes = "Recommended for AI Assistant, tool calling, and image understanding.",
        ),
        GeminiModelDescriptor(
            id = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            capabilities = setOf(AiCapability.TEXT_GENERATION, AiCapability.IMAGE_UNDERSTANDING),
            mayIncurPaidImageQuota = false,
            notes = "Low-cost, high-speed model for free-tier text and vision workflows.",
        ),
        GeminiModelDescriptor(
            id = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            capabilities = setOf(AiCapability.TEXT_GENERATION, AiCapability.IMAGE_UNDERSTANDING),
            mayIncurPaidImageQuota = false,
            notes = "Higher-reasoning assistant model for complex design planning.",
        ),
        GeminiModelDescriptor(
            id = "gemini-nano-banana-2.1",
            displayName = "Nano Banana 2.1 (Image)",
            capabilities = setOf(
                AiCapability.TEXT_GENERATION,
                AiCapability.IMAGE_UNDERSTANDING,
                AiCapability.IMAGE_GENERATION,
                AiCapability.IMAGE_EDITING,
            ),
            mayIncurPaidImageQuota = true,
            notes = "Recommended primary model for native image generation and conversational editing (1K/2K/4K).",
        ),
        GeminiModelDescriptor(
            id = "gemini-3.1-flash-image",
            displayName = "Gemini 3.1 Flash Image (Nano Banana 2)",
            capabilities = setOf(
                AiCapability.TEXT_GENERATION,
                AiCapability.IMAGE_UNDERSTANDING,
                AiCapability.IMAGE_GENERATION,
                AiCapability.IMAGE_EDITING,
            ),
            mayIncurPaidImageQuota = true,
            notes = "Fast image generation and multi-reference editing (0.5K–4K).",
        ),
        GeminiModelDescriptor(
            id = "gemini-3.1-flash-lite-image",
            displayName = "Gemini 3.1 Flash-Lite Image",
            capabilities = setOf(
                AiCapability.TEXT_GENERATION,
                AiCapability.IMAGE_UNDERSTANDING,
                AiCapability.IMAGE_GENERATION,
                AiCapability.IMAGE_EDITING,
            ),
            mayIncurPaidImageQuota = true,
            notes = "Fastest and lowest-cost Gemini image generation model.",
        ),
        GeminiModelDescriptor(
            id = "gemini-3-pro-image",
            displayName = "Gemini 3 Pro Image (Nano Banana Pro)",
            capabilities = setOf(
                AiCapability.TEXT_GENERATION,
                AiCapability.IMAGE_UNDERSTANDING,
                AiCapability.IMAGE_GENERATION,
                AiCapability.IMAGE_EDITING,
            ),
            mayIncurPaidImageQuota = true,
            notes = "High-fidelity reasoning image model for complex edits and legible typography.",
        ),
    )

    fun isKnownImageModel(modelId: String): Boolean {
        val clean = modelId.trim().lowercase()
        val listed = recommendedModels.find { it.id.equals(clean, ignoreCase = true) }
        if (listed != null) {
            return AiCapability.IMAGE_EDITING in listed.capabilities
        }
        // Heuristic guard so text-only models are not silently treated as image generators
        return clean.contains("image") || clean.contains("nano-banana") || clean.contains("imagen")
    }

    fun fallbackImageModel(): String = "gemini-3.1-flash-image"
    fun fallbackAssistantModel(): String = "gemini-3.5-flash-lite"
}
