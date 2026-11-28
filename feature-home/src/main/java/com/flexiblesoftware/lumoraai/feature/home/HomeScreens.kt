package com.flexiblesoftware.lumoraai.feature.home

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flexiblesoftware.lumoraai.core.designsystem.component.GlassCard
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraEmptyState
import com.flexiblesoftware.lumoraai.core.designsystem.component.LumoraGradientButton
import com.flexiblesoftware.lumoraai.core.designsystem.theme.LocalLumoraColors
import kotlinx.coroutines.delay

/** Screen 1: Splash Screen */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    val extended = LocalLumoraColors.current
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, tween(650))
        delay(650)
        onFinished()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.alpha(alpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(extended.accentGradient),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = "Lumora AI", modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onPrimary)
            }
            Spacer(Modifier.height(18.dp))
            Text("Lumora AI", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(6.dp))
            Text("Magic Photo Editor & Design Studio", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Screen 2: Onboarding */
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    var step by remember { mutableIntStateOf(0) }
    val slides = listOf(
        Triple(Icons.Rounded.AutoAwesome, "Gemini AI Photo Editing", "Transform skies, relight portraits, remove objects, and generate studio backgrounds with user-configurable Gemini models."),
        Triple(Icons.Rounded.AutoFixHigh, "Magic Editor & Smart Selection", "Isolate subjects on-device with ML Kit Subject Segmentation, refine masks with brush and lasso tools, and keep originals intact."),
        Triple(Icons.Rounded.Layers, "Manual Graphic Design Studio", "Combine AI outputs with multi-layer typography, shapes, filters, blend modes, and high-resolution PNG/JPEG/WebP export."),
    )
    val current = slides[step]

    Scaffold { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(LocalLumoraColors.current.subtleGlow),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(current.first, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(28.dp))
                Text(current.second, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                Text(current.third, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                LumoraGradientButton(
                    text = if (step < slides.lastIndex) "Next" else "Get Started",
                    onClick = {
                        if (step < slides.lastIndex) step++
                        else {
                            viewModel.completeOnboarding()
                            onFinished()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.completeOnboarding()
                        onFinished()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Skip") }
            }
        }
    }
}

/** Screen 3: Home Dashboard */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    onNewProject: () -> Unit,
    onOpenImagePicker: () -> Unit,
    onOpenAiEditor: () -> Unit,
    onOpenMagicEditor: () -> Unit,
    onOpenManualEditor: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenBackgroundEditor: () -> Unit,
    onOpenTextEditor: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val projects by viewModel.recentProjects.collectAsStateWithLifecycle()
    val exports by viewModel.recentExports.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Lumora AI", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Magic Photo Editor", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = {
                    IconButton(onClick = onOpenDownloads) { Icon(Icons.Rounded.Download, contentDescription = "Downloads") }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, contentDescription = "Settings") }
                },
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                GlassCard {
                    Text("Create Something Extraordinary", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text("Start from a blank canvas or import a photo for AI & manual editing.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LumoraGradientButton(text = "New Project", icon = Icons.Rounded.Add, onClick = onNewProject, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = onOpenImagePicker, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import Photo")
                        }
                    }
                }
            }

            item {
                Text("Studios", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioTile("AI Edit", Icons.Rounded.AutoAwesome, onOpenAiEditor, Modifier.weight(1f))
                    StudioTile("Magic Editor", Icons.Rounded.AutoFixHigh, onOpenMagicEditor, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioTile("Manual Editor", Icons.Rounded.Brush, onOpenManualEditor, Modifier.weight(1f))
                    StudioTile("AI Assistant", Icons.Rounded.SmartToy, onOpenAssistant, Modifier.weight(1f))
                }
            }

            item {
                Text("Quick Tools", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { QuickToolChip("BG Remover", Icons.Rounded.ContentCut, onOpenBackgroundEditor) }
                    item { QuickToolChip("Object Remover", Icons.Rounded.AutoFixHigh, onOpenMagicEditor) }
                    item { QuickToolChip("Image Enhancer", Icons.Rounded.HighQuality, onOpenAiEditor) }
                    item { QuickToolChip("Text Design", Icons.Rounded.TextFields, onOpenTextEditor) }
                    item { QuickToolChip("All Projects", Icons.Rounded.FolderOpen, onOpenProjects) }
                }
            }

            item {
                Text("Templates", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val templates = listOf(
                        Triple("Instagram Post", 1080, 1080),
                        Triple("Story / Reel", 1080, 1920),
                        Triple("YouTube Thumb", 1280, 720),
                        Triple("Portrait 4:5", 1080, 1350),
                    )
                    items(templates) { (title, w, h) ->
                        GlassCard(
                            onClick = { viewModel.createProject(title, w, h) { onOpenManualEditor() } },
                            modifier = Modifier.width(156.dp),
                        ) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text("${w}x$h", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Recent Projects", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = onOpenProjects) { Text("Library") }
                }
                Spacer(Modifier.height(8.dp))
                if (projects.isEmpty()) {
                    LumoraEmptyState(
                        icon = Icons.Rounded.Collections,
                        title = "No Projects Yet",
                        subtitle = "Create a new canvas or import a photo to start designing.",
                        actionLabel = "Create Project",
                        onAction = onNewProject,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        projects.take(4).forEach { proj ->
                            GlassCard(onClick = { viewModel.openProject(proj.id) { onOpenManualEditor() } }) {
                                Text(proj.name, style = MaterialTheme.typography.titleMedium)
                                Text("${proj.width}x${proj.height} • ${proj.layerCount} layers", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            if (exports.isNotEmpty()) {
                item {
                    Text("Recent Exports (${exports.size})", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    exports.take(3).forEach { exp ->
                        GlassCard(modifier = Modifier.padding(bottom = 8.dp)) {
                            Text(exp.fileName, style = MaterialTheme.typography.titleMedium)
                            Text("${exp.format} • ${exp.width}x${exp.height} • ${exp.sizeBytes / 1024} KB", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTile(title: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassCard(onClick = onClick, modifier = modifier) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun QuickToolChip(title: String, icon: ImageVector, onClick: () -> Unit) {
    GlassCard(onClick = onClick, cornerRadius = 14.dp, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Screen 4: New Project */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewProjectScreen(
    onBack: () -> Unit,
    onCreated: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    var name by remember { mutableStateOf("Lumora Design") }
    var width by remember { mutableStateOf("1080") }
    var height by remember { mutableStateOf("1080") }

    val presets = listOf(
        Triple("Square 1:1", 1080, 1080),
        Triple("Portrait 4:5", 1080, 1350),
        Triple("Story 9:16", 1080, 1920),
        Triple("Landscape 16:9", 1920, 1080),
        Triple("HD Poster", 1600, 2000),
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text("New Project") }) }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Project Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = width,
                    onValueChange = { width = it.filter(Char::isDigit) },
                    label = { Text("Width (px)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = height,
                    onValueChange = { height = it.filter(Char::isDigit) },
                    label = { Text("Height (px)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }
            Text("Aspect Ratio Presets", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets) { (label, w, h) ->
                    FilterChip(
                        selected = width == w.toString() && height == h.toString(),
                        onClick = { width = w.toString(); height = h.toString() },
                        label = { Text(label) },
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Cancel") }
                LumoraGradientButton(
                    text = "Create Canvas",
                    onClick = {
                        val w = (width.toIntOrNull() ?: 1080).coerceIn(256, 4096)
                        val h = (height.toIntOrNull() ?: 1080).coerceIn(256, 4096)
                        viewModel.createProject(name, w, h) { onCreated() }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Screen 5: Image Picker (Android Photo Picker + SAF) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImagePickerScreen(
    onBack: () -> Unit,
    onImageImported: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val handleUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            viewModel.importImageAsNewProject(uri, onReady = onImageImported, onError = { errorMessage = it })
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handleUri,
    )
    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = handleUri,
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text("Import Image") }) }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlassCard {
                Text("Select a Photo", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text("Uses Android's privacy-preserving Photo Picker or Storage Access Framework without requesting broad storage permissions.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                LumoraGradientButton(
                    text = "Open Android Photo Picker",
                    icon = Icons.Rounded.PhotoLibrary,
                    onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { safLauncher.launch(arrayOf("image/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Browse Files (Storage Access Framework)")
                }
            }
            if (errorMessage != null) {
                Text(errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}
