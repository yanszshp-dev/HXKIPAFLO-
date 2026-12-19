package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemeMode(val label: String) {
    SYSTEM("Sistem"),
    DARK("Gelap"),
    LIGHT("Terang")
}

@Immutable
data class HxGlassPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val glassFill: Color,
    val glassElevated: Color,
    val glassBorder: Color,
    val glassSpecular: Color,
    val accent: Color,
    val accentSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val ok: Color,
    val warn: Color,
    val danger: Color,
    val orbCyan: Color,
    val orbIndigo: Color
)

private val DarkGlassPalette = HxGlassPalette(
    isDark = true,
    bgTop = ObsidianDeep,
    bgMid = ObsidianMid,
    bgBottom = ObsidianGlow,
    glassFill = DarkGlassFill,
    glassElevated = DarkGlassElevated,
    glassBorder = DarkGlassBorder,
    glassSpecular = DarkGlassSpecular,
    accent = ElectricCyan,
    accentSoft = ElectricCyan.copy(alpha = 0.16f),
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    ok = EmeraldOk,
    warn = AmberWarn,
    danger = RoseDanger,
    orbCyan = ElectricCyan.copy(alpha = 0.18f),
    orbIndigo = IndigoAura.copy(alpha = 0.18f)
)

private val LightGlassPalette = HxGlassPalette(
    isDark = false,
    bgTop = FrostDeep,
    bgMid = FrostMid,
    bgBottom = FrostGlow,
    glassFill = LightGlassFill,
    glassElevated = LightGlassElevated,
    glassBorder = LightGlassBorder,
    glassSpecular = LightGlassSpecular,
    accent = OceanCyan,
    accentSoft = OceanCyan.copy(alpha = 0.12f),
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    ok = Color(0xFF047857),
    warn = Color(0xFFB45309),
    danger = Color(0xFFBE123C),
    orbCyan = Color(0x3300A8CC),
    orbIndigo = Color(0x226366F1)
)

val LocalHxGlass = staticCompositionLocalOf { DarkGlassPalette }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianDeep,
    secondary = CyanMuted,
    onSecondary = ObsidianDeep,
    tertiary = IndigoAura,
    background = ObsidianDeep,
    onBackground = DarkTextPrimary,
    surface = ObsidianMid,
    onSurface = DarkTextPrimary,
    surfaceVariant = Color(0xFF15253A),
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkGlassBorder,
    error = RoseDanger
)

private val LightColorScheme = lightColorScheme(
    primary = OceanCyan,
    onPrimary = Color.White,
    secondary = OceanMuted,
    onSecondary = Color.White,
    tertiary = IndigoAura,
    background = FrostDeep,
    onBackground = LightTextPrimary,
    surface = Color.White,
    onSurface = LightTextPrimary,
    surfaceVariant = Color(0xFFE3ECF6),
    onSurfaceVariant = LightTextSecondary,
    outline = LightGlassBorder,
    error = Color(0xFFBE123C)
)

val HxShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HxTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }
    val glass = if (isDark) DarkGlassPalette else LightGlassPalette
    val colors = if (isDark) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalHxGlass provides glass) {
        MaterialTheme(
            colorScheme = colors,
            typography = AppTypography,
            shapes = HxShapes,
            content = content
        )
    }
}
