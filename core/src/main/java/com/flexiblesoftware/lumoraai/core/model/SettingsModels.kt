package com.flexiblesoftware.lumoraai.core.model

import kotlinx.serialization.Serializable

enum class ThemeMode { DARK, LIGHT, SYSTEM }

enum class AccentPreset(val displayName: String, val primaryArgb: Long, val secondaryArgb: Long) {
    CYAN_VIOLET("Cyan & Violet", 0xFF00E5FF, 0xFF7C4DFF),
    ELECTRIC_BLUE("Electric Blue", 0xFF2979FF, 0xFF00B0FF),
    AURORA_MINT("Aurora Mint", 0xFF00E676, 0xFF00B8D4),
    ROYAL_INDIGO("Royal Indigo", 0xFF651FFF, 0xFF3D5AFE),
}

enum class UpdateChannel { STABLE, BETA }

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPreset: AccentPreset = AccentPreset.CYAN_VIOLET,
    val animationsEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    // AI model IDs — verified against Google AI Studio Gemini API docs (Nov 2026)
    val assistantModelId: String = DEFAULT_ASSISTANT_MODEL,
    val imageUnderstandingModelId: String = DEFAULT_IMAGE_UNDERSTANDING_MODEL,
    val imageEditingModelId: String = DEFAULT_IMAGE_EDITING_MODEL,
    val aiImageResolution: String = "1K", // "1K", "2K", "4K"
    val showPaidApiCostWarning: Boolean = true,
    // Editor defaults
    val defaultCanvasWidth: Int = 1080,
    val defaultCanvasHeight: Int = 1080,
    val autosaveEnabled: Boolean = true,
    val defaultExportFormat: ExportFormat = ExportFormat.PNG,
    val defaultExportQuality: Int = 95,
    val showGridByDefault: Boolean = false,
    val snapToGuidesByDefault: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    // Downloads & Updates
    val downloadNotificationsEnabled: Boolean = true,
    val updateChannel: UpdateChannel = UpdateChannel.STABLE,
) {
    companion object {
        const val DEFAULT_ASSISTANT_MODEL = "gemini-3.6-flash"
        const val DEFAULT_IMAGE_UNDERSTANDING_MODEL = "gemini-3.6-flash"
        const val DEFAULT_IMAGE_EDITING_MODEL = "gemini-nano-banana-2.1"
    }
}
