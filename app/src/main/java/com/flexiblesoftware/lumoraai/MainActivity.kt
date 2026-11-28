package com.flexiblesoftware.lumoraai

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.flexiblesoftware.lumoraai.core.database.SettingsRepository
import com.flexiblesoftware.lumoraai.core.designsystem.theme.LumoraTheme
import com.flexiblesoftware.lumoraai.core.model.AppSettings
import com.flexiblesoftware.lumoraai.core.update.ResolvedUpdateInfo
import com.flexiblesoftware.lumoraai.core.update.UpdateCheckManager
import com.flexiblesoftware.lumoraai.core.update.UpdateCheckResult
import com.flexiblesoftware.lumoraai.feature.about.AboutScreen
import com.flexiblesoftware.lumoraai.feature.aiassistant.AiAssistantScreen
import com.flexiblesoftware.lumoraai.feature.aieditor.AiHistoryScreen
import com.flexiblesoftware.lumoraai.feature.aieditor.AiPhotoEditorScreen
import com.flexiblesoftware.lumoraai.feature.background.BackgroundEditorScreen
import com.flexiblesoftware.lumoraai.feature.downloadmanager.DownloadManagerScreen
import com.flexiblesoftware.lumoraai.feature.editor.ExportScreen
import com.flexiblesoftware.lumoraai.feature.editor.ManualEditorScreen
import com.flexiblesoftware.lumoraai.feature.filters.FiltersEffectsScreen
import com.flexiblesoftware.lumoraai.feature.home.HomeDashboardScreen
import com.flexiblesoftware.lumoraai.feature.home.ImagePickerScreen
import com.flexiblesoftware.lumoraai.feature.home.NewProjectScreen
import com.flexiblesoftware.lumoraai.feature.home.OnboardingScreen
import com.flexiblesoftware.lumoraai.feature.home.SplashScreen
import com.flexiblesoftware.lumoraai.feature.layers.LayerManagerScreen
import com.flexiblesoftware.lumoraai.feature.magiceditor.MagicEditorScreen
import com.flexiblesoftware.lumoraai.feature.magiceditor.ObjectSelectionWorkspaceScreen
import com.flexiblesoftware.lumoraai.feature.projects.ProjectDetailsScreen
import com.flexiblesoftware.lumoraai.feature.projects.ProjectLibraryScreen
import com.flexiblesoftware.lumoraai.feature.settings.MandatoryUpdateScreen
import com.flexiblesoftware.lumoraai.feature.settings.OptionalUpdateScreen
import com.flexiblesoftware.lumoraai.feature.settings.SettingsScreen
import com.flexiblesoftware.lumoraai.feature.settings.UpdateVerificationScreen
import com.flexiblesoftware.lumoraai.feature.stickers.StickersAssetsScreen
import com.flexiblesoftware.lumoraai.feature.texteditor.TextEditorScreen
import com.flexiblesoftware.lumoraai.navigation.LumoraRoutes
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var updateCheckManager: UpdateCheckManager

    private val mandatoryUpdateState = MutableStateFlow<ResolvedUpdateInfo?>(null)
    private val optionalUpdateState = MutableStateFlow<ResolvedUpdateInfo?>(null)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* handled gracefully */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        triggerUpdateCheck(force = true)

        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val mandatoryUpdate by mandatoryUpdateState.collectAsStateWithLifecycle()
            val optionalUpdate by optionalUpdateState.collectAsStateWithLifecycle()

            LumoraTheme(themeMode = settings.themeMode, accentPreset = settings.accentPreset) {
                LumoraAppRoot(
                    settings = settings,
                    mandatoryUpdate = mandatoryUpdate,
                    optionalUpdate = optionalUpdate,
                    onSetOptionalUpdate = { optionalUpdateState.value = it },
                    onRecheckUpdate = { triggerUpdateCheck(force = true) },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (mandatoryUpdateState.value != null || updateCheckManager.shouldRunForegroundCheck()) {
            triggerUpdateCheck(force = mandatoryUpdateState.value != null)
        }
    }

    private fun triggerUpdateCheck(force: Boolean) {
        if (!force && !updateCheckManager.shouldRunForegroundCheck()) return
        lifecycleScope.launch {
            when (val res = updateCheckManager.checkForUpdates(BuildConfig.VERSION_CODE)) {
                is UpdateCheckResult.MandatoryUpdateRequired -> mandatoryUpdateState.value = res.info
                is UpdateCheckResult.OptionalUpdateAvailable -> {
                    mandatoryUpdateState.value = null
                    optionalUpdateState.value = res.info
                }
                is UpdateCheckResult.UpToDate -> {
                    mandatoryUpdateState.value = null
                    optionalUpdateState.value = null
                }
                // Temporary network failure or service unavailable never permanently locks out users
                else -> Unit
            }
        }
    }
}

@Composable
private fun LumoraAppRoot(
    settings: AppSettings,
    mandatoryUpdate: ResolvedUpdateInfo?,
    optionalUpdate: ResolvedUpdateInfo?,
    onSetOptionalUpdate: (ResolvedUpdateInfo?) -> Unit,
    onRecheckUpdate: () -> Unit,
) {
    val navController = rememberNavController()
    var showVerificationOverlay by remember { mutableStateOf(false) }

    // Hard gate: mandatory update blocks access to editing features until installed & rechecked
    if (mandatoryUpdate != null) {
        if (showVerificationOverlay) {
            UpdateVerificationScreen(
                onRecheckInstalledVersion = {
                    showVerificationOverlay = false
                    onRecheckUpdate()
                },
                onBack = { showVerificationOverlay = false },
            )
        } else {
            MandatoryUpdateScreen(
                info = mandatoryUpdate,
                currentVersionCode = BuildConfig.VERSION_CODE,
                onOpenVerification = { showVerificationOverlay = true },
            )
        }
        return
    }

    NavHost(navController = navController, startDestination = LumoraRoutes.SPLASH) {
        composable(LumoraRoutes.SPLASH) {
            SplashScreen(
                onFinished = {
                    val dest = if (settings.onboardingCompleted) LumoraRoutes.HOME else LumoraRoutes.ONBOARDING
                    navController.navigate(dest) {
                        popUpTo(LumoraRoutes.SPLASH) { inclusive = true }
                    }
                }
            )
        }
        composable(LumoraRoutes.ONBOARDING) {
            OnboardingScreen(
                onFinished = {
                    navController.navigate(LumoraRoutes.HOME) {
                        popUpTo(LumoraRoutes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }
        composable(LumoraRoutes.HOME) {
            HomeDashboardScreen(
                onNewProject = { navController.navigate(LumoraRoutes.NEW_PROJECT) },
                onOpenImagePicker = { navController.navigate(LumoraRoutes.IMAGE_PICKER) },
                onOpenAiEditor = { navController.navigate(LumoraRoutes.AI_EDITOR) },
                onOpenMagicEditor = { navController.navigate(LumoraRoutes.MAGIC_EDITOR) },
                onOpenManualEditor = { navController.navigate(LumoraRoutes.MANUAL_EDITOR) },
                onOpenAssistant = { navController.navigate(LumoraRoutes.AI_ASSISTANT) },
                onOpenProjects = { navController.navigate(LumoraRoutes.PROJECT_LIBRARY) },
                onOpenBackgroundEditor = { navController.navigate(LumoraRoutes.BACKGROUND_EDITOR) },
                onOpenTextEditor = { navController.navigate(LumoraRoutes.TEXT_EDITOR) },
                onOpenDownloads = { navController.navigate(LumoraRoutes.DOWNLOAD_MANAGER) },
                onOpenSettings = { navController.navigate(LumoraRoutes.SETTINGS) },
            )
        }
        composable(LumoraRoutes.NEW_PROJECT) {
            NewProjectScreen(
                onBack = { navController.popBackStack() },
                onCreated = {
                    navController.navigate(LumoraRoutes.MANUAL_EDITOR) {
                        popUpTo(LumoraRoutes.NEW_PROJECT) { inclusive = true }
                    }
                },
            )
        }
        composable(LumoraRoutes.IMAGE_PICKER) {
            ImagePickerScreen(
                onBack = { navController.popBackStack() },
                onImageImported = {
                    navController.navigate(LumoraRoutes.MANUAL_EDITOR) {
                        popUpTo(LumoraRoutes.IMAGE_PICKER) { inclusive = true }
                    }
                },
            )
        }
        composable(LumoraRoutes.MANUAL_EDITOR) {
            ManualEditorScreen(
                onOpenTextEditor = { navController.navigate(LumoraRoutes.TEXT_EDITOR) },
                onOpenLayers = { navController.navigate(LumoraRoutes.LAYER_MANAGER) },
                onOpenBackground = { navController.navigate(LumoraRoutes.BACKGROUND_EDITOR) },
                onOpenFilters = { navController.navigate(LumoraRoutes.FILTERS_EFFECTS) },
                onOpenStickers = { navController.navigate(LumoraRoutes.STICKERS_ASSETS) },
                onOpenAiEditor = { navController.navigate(LumoraRoutes.AI_EDITOR) },
                onOpenMagicEditor = { navController.navigate(LumoraRoutes.MAGIC_EDITOR) },
                onOpenAssistant = { navController.navigate(LumoraRoutes.AI_ASSISTANT) },
                onOpenExport = { navController.navigate(LumoraRoutes.EXPORT) },
            )
        }
        composable(LumoraRoutes.AI_EDITOR) {
            AiPhotoEditorScreen(
                onOpenHistory = { navController.navigate(LumoraRoutes.AI_HISTORY) },
                onAppliedToManualEditor = { navController.navigate(LumoraRoutes.MANUAL_EDITOR) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(LumoraRoutes.AI_HISTORY) {
            AiHistoryScreen(onBack = { navController.popBackStack() })
        }
        composable(LumoraRoutes.MAGIC_EDITOR) {
            MagicEditorScreen(
                onOpenSelectionWorkspace = { navController.navigate(LumoraRoutes.OBJECT_SELECTION) },
                onDone = { navController.navigate(LumoraRoutes.MANUAL_EDITOR) },
            )
        }
        composable(LumoraRoutes.OBJECT_SELECTION) {
            ObjectSelectionWorkspaceScreen(onBack = { navController.popBackStack() })
        }
        composable(LumoraRoutes.BACKGROUND_EDITOR) {
            BackgroundEditorScreen(
                onOpenAiBackground = { navController.navigate(LumoraRoutes.AI_EDITOR) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(LumoraRoutes.TEXT_EDITOR) {
            TextEditorScreen(onBack = { navController.popBackStack() })
        }
        composable(LumoraRoutes.LAYER_MANAGER) {
            LayerManagerScreen(onBack = { navController.popBackStack() })
        }
        composable(LumoraRoutes.FILTERS_EFFECTS) {
            FiltersEffectsScreen(onBack = { navController.popBackStack() })
        }
        composable(LumoraRoutes.STICKERS_ASSETS) {
            StickersAssetsScreen(onBack = { navController.popBackStack() })
        }
        composable(LumoraRoutes.AI_ASSISTANT) {
            AiAssistantScreen(
                onOpenAiEditor = { navController.navigate(LumoraRoutes.AI_EDITOR) },
                onOpenExport = { navController.navigate(LumoraRoutes.EXPORT) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(LumoraRoutes.PROJECT_LIBRARY) {
            ProjectLibraryScreen(
                onCreateNew = { navController.navigate(LumoraRoutes.NEW_PROJECT) },
                onOpenDetails = { id -> navController.navigate(LumoraRoutes.projectDetails(id)) },
                onOpenEditor = { navController.navigate(LumoraRoutes.MANUAL_EDITOR) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = LumoraRoutes.PROJECT_DETAILS,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { backStack ->
            val id = backStack.arguments?.getString("projectId").orEmpty()
            ProjectDetailsScreen(
                projectId = id,
                onOpenEditor = { navController.navigate(LumoraRoutes.MANUAL_EDITOR) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(LumoraRoutes.EXPORT) {
            ExportScreen(onBack = { navController.popBackStack() })
        }
        composable(LumoraRoutes.DOWNLOAD_MANAGER) {
            DownloadManagerScreen(onBack = { navController.popBackStack() })
        }
        composable(LumoraRoutes.OPTIONAL_UPDATE) {
            optionalUpdate?.let { info ->
                OptionalUpdateScreen(
                    info = info,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    onOpenVerification = { navController.navigate(LumoraRoutes.UPDATE_VERIFICATION) },
                    onDismiss = { navController.popBackStack() },
                )
            } ?: LaunchedEffect(Unit) { navController.popBackStack() }
        }
        composable(LumoraRoutes.UPDATE_VERIFICATION) {
            UpdateVerificationScreen(
                onRecheckInstalledVersion = onRecheckUpdate,
                onBack = { navController.popBackStack() },
            )
        }
        composable(LumoraRoutes.SETTINGS) {
            SettingsScreen(
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE,
                onOpenAbout = { navController.navigate(LumoraRoutes.ABOUT) },
                onOpenDownloads = { navController.navigate(LumoraRoutes.DOWNLOAD_MANAGER) },
                onOpenOptionalUpdate = { info ->
                    onSetOptionalUpdate(info)
                    navController.navigate(LumoraRoutes.OPTIONAL_UPDATE)
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable(LumoraRoutes.ABOUT) {
            AboutScreen(
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
