package com.flexiblesoftware.lumoraai.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.flexiblesoftware.lumoraai.core.model.AccentPreset
import com.flexiblesoftware.lumoraai.core.model.ThemeMode

object LumoraPalette {
    val MidnightBg = Color(0xFF090C12)
    val CharcoalSurface = Color(0xFF111622)
    val ElevatedSurface = Color(0xFF182030)
    val GlassBorder = Color(0x2EFFFFFF)
    val CyanAccent = Color(0xFF00E5FF)
    val VioletAccent = Color(0xFF7C4DFF)
    val ElectricBlue = Color(0xFF2979FF)
    val SuccessGreen = Color(0xFF00E676)
    val WarningAmber = Color(0xFFFFB300)
    val ErrorCoral = Color(0xFFFF5252)
    val OnDarkPrimary = Color(0xFFF4F7FB)
    val OnDarkSecondary = Color(0xFF9AA7BD)

    val LightBg = Color(0xFFF5F7FB)
    val LightSurface = Color(0xFFFFFFFF)
    val LightElevated = Color(0xFFEBF0F7)
    val OnLightPrimary = Color(0xFF0E1420)
    val OnLightSecondary = Color(0xFF526075)
}

@Immutable
data class LumoraExtendedColors(
    val glassSurface: Color,
    val glassBorder: Color,
    val accentGradient: Brush,
    val subtleGlow: Color,
    val success: Color,
    val warning: Color,
)

val LocalLumoraColors = staticCompositionLocalOf {
    LumoraExtendedColors(
        glassSurface = Color(0xB8161E2E),
        glassBorder = LumoraPalette.GlassBorder,
        accentGradient = Brush.linearGradient(listOf(LumoraPalette.CyanAccent, LumoraPalette.VioletAccent)),
        subtleGlow = Color(0x3300E5FF),
        success = LumoraPalette.SuccessGreen,
        warning = LumoraPalette.WarningAmber,
    )
}

private val LumoraTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun LumoraTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPreset: AccentPreset = AccentPreset.CYAN_VIOLET,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val primary = Color(accentPreset.primaryArgb)
    val secondary = Color(accentPreset.secondaryArgb)

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF041016),
            secondary = secondary,
            onSecondary = Color.White,
            tertiary = LumoraPalette.ElectricBlue,
            background = LumoraPalette.MidnightBg,
            onBackground = LumoraPalette.OnDarkPrimary,
            surface = LumoraPalette.CharcoalSurface,
            onSurface = LumoraPalette.OnDarkPrimary,
            surfaceVariant = LumoraPalette.ElevatedSurface,
            onSurfaceVariant = LumoraPalette.OnDarkSecondary,
            error = LumoraPalette.ErrorCoral,
            outline = Color(0xFF283449),
        )
    } else {
        lightColorScheme(
            primary = secondary,
            onPrimary = Color.White,
            secondary = LumoraPalette.ElectricBlue,
            onSecondary = Color.White,
            tertiary = primary,
            background = LumoraPalette.LightBg,
            onBackground = LumoraPalette.OnLightPrimary,
            surface = LumoraPalette.LightSurface,
            onSurface = LumoraPalette.OnLightPrimary,
            surfaceVariant = LumoraPalette.LightElevated,
            onSurfaceVariant = LumoraPalette.OnLightSecondary,
            error = Color(0xFFD32F2F),
            outline = Color(0xFFD0D8E6),
        )
    }

    val extended = LumoraExtendedColors(
        glassSurface = if (useDark) Color(0xC2141B29) else Color(0xD9FFFFFF),
        glassBorder = if (useDark) Color(0x2BFFFFFF) else Color(0x220E1420),
        accentGradient = Brush.linearGradient(listOf(primary, secondary)),
        subtleGlow = primary.copy(alpha = if (useDark) 0.22f else 0.14f),
        success = LumoraPalette.SuccessGreen,
        warning = LumoraPalette.WarningAmber,
    )

    CompositionLocalProvider(LocalLumoraColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LumoraTypography,
            content = content,
        )
    }
}
