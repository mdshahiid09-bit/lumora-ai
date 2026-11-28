package com.flexiblesoftware.lumoraai.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.flexiblesoftware.lumoraai.core.model.AccentPreset
import com.flexiblesoftware.lumoraai.core.model.AppSettings
import com.flexiblesoftware.lumoraai.core.model.ExportFormat
import com.flexiblesoftware.lumoraai.core.model.ThemeMode
import com.flexiblesoftware.lumoraai.core.model.UpdateChannel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "lumora_settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_preset")
        val ANIMATIONS = booleanPreferencesKey("animations_enabled")
        val ONBOARDING = booleanPreferencesKey("onboarding_completed")
        val ASSISTANT_MODEL = stringPreferencesKey("assistant_model_id")
        val UNDERSTANDING_MODEL = stringPreferencesKey("understanding_model_id")
        val IMAGE_EDIT_MODEL = stringPreferencesKey("image_edit_model_id")
        val AI_RESOLUTION = stringPreferencesKey("ai_image_resolution")
        val COST_WARNING = booleanPreferencesKey("paid_api_cost_warning")
        val CANVAS_W = intPreferencesKey("default_canvas_w")
        val CANVAS_H = intPreferencesKey("default_canvas_h")
        val AUTOSAVE = booleanPreferencesKey("autosave_enabled")
        val EXPORT_FORMAT = stringPreferencesKey("export_format")
        val EXPORT_QUALITY = intPreferencesKey("export_quality")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val SNAP_GUIDES = booleanPreferencesKey("snap_guides")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val DOWNLOAD_NOTIF = booleanPreferencesKey("download_notifications")
        val UPDATE_CHANNEL = stringPreferencesKey("update_channel")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
            accentPreset = prefs[Keys.ACCENT]?.let { runCatching { AccentPreset.valueOf(it) }.getOrNull() } ?: AccentPreset.CYAN_VIOLET,
            animationsEnabled = prefs[Keys.ANIMATIONS] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING] ?: false,
            assistantModelId = prefs[Keys.ASSISTANT_MODEL] ?: AppSettings.DEFAULT_ASSISTANT_MODEL,
            imageUnderstandingModelId = prefs[Keys.UNDERSTANDING_MODEL] ?: AppSettings.DEFAULT_IMAGE_UNDERSTANDING_MODEL,
            imageEditingModelId = prefs[Keys.IMAGE_EDIT_MODEL] ?: AppSettings.DEFAULT_IMAGE_EDITING_MODEL,
            aiImageResolution = prefs[Keys.AI_RESOLUTION] ?: "1K",
            showPaidApiCostWarning = prefs[Keys.COST_WARNING] ?: true,
            defaultCanvasWidth = prefs[Keys.CANVAS_W] ?: 1080,
            defaultCanvasHeight = prefs[Keys.CANVAS_H] ?: 1080,
            autosaveEnabled = prefs[Keys.AUTOSAVE] ?: true,
            defaultExportFormat = prefs[Keys.EXPORT_FORMAT]?.let { runCatching { ExportFormat.valueOf(it) }.getOrNull() } ?: ExportFormat.PNG,
            defaultExportQuality = prefs[Keys.EXPORT_QUALITY] ?: 95,
            showGridByDefault = prefs[Keys.SHOW_GRID] ?: false,
            snapToGuidesByDefault = prefs[Keys.SNAP_GUIDES] ?: true,
            hapticFeedbackEnabled = prefs[Keys.HAPTICS] ?: true,
            downloadNotificationsEnabled = prefs[Keys.DOWNLOAD_NOTIF] ?: true,
            updateChannel = prefs[Keys.UPDATE_CHANNEL]?.let { runCatching { UpdateChannel.valueOf(it) }.getOrNull() } ?: UpdateChannel.STABLE,
        )
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = AppSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
                accentPreset = prefs[Keys.ACCENT]?.let { runCatching { AccentPreset.valueOf(it) }.getOrNull() } ?: AccentPreset.CYAN_VIOLET,
                animationsEnabled = prefs[Keys.ANIMATIONS] ?: true,
                onboardingCompleted = prefs[Keys.ONBOARDING] ?: false,
                assistantModelId = prefs[Keys.ASSISTANT_MODEL] ?: AppSettings.DEFAULT_ASSISTANT_MODEL,
                imageUnderstandingModelId = prefs[Keys.UNDERSTANDING_MODEL] ?: AppSettings.DEFAULT_IMAGE_UNDERSTANDING_MODEL,
                imageEditingModelId = prefs[Keys.IMAGE_EDIT_MODEL] ?: AppSettings.DEFAULT_IMAGE_EDITING_MODEL,
                aiImageResolution = prefs[Keys.AI_RESOLUTION] ?: "1K",
                showPaidApiCostWarning = prefs[Keys.COST_WARNING] ?: true,
                defaultCanvasWidth = prefs[Keys.CANVAS_W] ?: 1080,
                defaultCanvasHeight = prefs[Keys.CANVAS_H] ?: 1080,
                autosaveEnabled = prefs[Keys.AUTOSAVE] ?: true,
                defaultExportFormat = prefs[Keys.EXPORT_FORMAT]?.let { runCatching { ExportFormat.valueOf(it) }.getOrNull() } ?: ExportFormat.PNG,
                defaultExportQuality = prefs[Keys.EXPORT_QUALITY] ?: 95,
                showGridByDefault = prefs[Keys.SHOW_GRID] ?: false,
                snapToGuidesByDefault = prefs[Keys.SNAP_GUIDES] ?: true,
                hapticFeedbackEnabled = prefs[Keys.HAPTICS] ?: true,
                downloadNotificationsEnabled = prefs[Keys.DOWNLOAD_NOTIF] ?: true,
                updateChannel = prefs[Keys.UPDATE_CHANNEL]?.let { runCatching { UpdateChannel.valueOf(it) }.getOrNull() } ?: UpdateChannel.STABLE,
            )
            val next = transform(current)
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.ACCENT] = next.accentPreset.name
            prefs[Keys.ANIMATIONS] = next.animationsEnabled
            prefs[Keys.ONBOARDING] = next.onboardingCompleted
            prefs[Keys.ASSISTANT_MODEL] = next.assistantModelId.trim()
            prefs[Keys.UNDERSTANDING_MODEL] = next.imageUnderstandingModelId.trim()
            prefs[Keys.IMAGE_EDIT_MODEL] = next.imageEditingModelId.trim()
            prefs[Keys.AI_RESOLUTION] = next.aiImageResolution
            prefs[Keys.COST_WARNING] = next.showPaidApiCostWarning
            prefs[Keys.CANVAS_W] = next.defaultCanvasWidth
            prefs[Keys.CANVAS_H] = next.defaultCanvasHeight
            prefs[Keys.AUTOSAVE] = next.autosaveEnabled
            prefs[Keys.EXPORT_FORMAT] = next.defaultExportFormat.name
            prefs[Keys.EXPORT_QUALITY] = next.defaultExportQuality.coerceIn(10, 100)
            prefs[Keys.SHOW_GRID] = next.showGridByDefault
            prefs[Keys.SNAP_GUIDES] = next.snapToGuidesByDefault
            prefs[Keys.HAPTICS] = next.hapticFeedbackEnabled
            prefs[Keys.DOWNLOAD_NOTIF] = next.downloadNotificationsEnabled
            prefs[Keys.UPDATE_CHANNEL] = next.updateChannel.name
        }
    }
}

@Singleton
class SecureApiKeyStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "lumora_secure_keys",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun getGeminiApiKey(): String = prefs.getString(KEY_GEMINI_API, "") ?: ""

    fun saveGeminiApiKey(apiKey: String) {
        prefs.edit().putString(KEY_GEMINI_API, apiKey.trim()).apply()
    }

    fun clearGeminiApiKey() {
        prefs.edit().remove(KEY_GEMINI_API).apply()
    }

    fun hasApiKey(): Boolean = getGeminiApiKey().isNotBlank()

    companion object {
        private const val KEY_GEMINI_API = "gemini_api_key"
    }
}
