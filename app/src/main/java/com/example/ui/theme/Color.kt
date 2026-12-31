package com.example.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

// Audiophile Neon-Dark Palette
val CyanPrimary = Color(0xFF00E5FF)
val CyanPrimaryLight = Color(0xFF0284C7)
val CyanPrimaryVariant = Color(0xFF00B4D8)
val CyanDark = Color(0xFF0891B2)

val VioletSecondary = Color(0xFFA855F7)
val VioletSecondaryLight = Color(0xFF7C3AED)
val VioletSecondaryVariant = Color(0xFF7C3AED)

val AmberTertiary = Color(0xFFFBBF24)
val EmeraldSuccess = Color(0xFF10B981)
val RoseFavorite = Color(0xFFF43F5E)

val ObsidianBg = Color(0xFF080C14)
val MidnightSurface = Color(0xFF0F172A)
val SlateCard = Color(0xFF1E293B)
val SlateBorder = Color(0xFF334155)

val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

// Hi-Res Badge Colors
val HiResGold = Color(0xFFFFD700)
val HiResGoldDark = Color(0xFFB45309)
val FlacGreen = Color(0xFF10B981)
val WavBlue = Color(0xFF38BDF8)

data class AppThemeColors(
    val background: Color,
    val surface: Color,
    val card: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val primary: Color,
    val secondary: Color,
    val isDark: Boolean
)

val DarkAppColors = AppThemeColors(
    background = Color(0xFF080C14),
    surface = Color(0xFF0F172A),
    card = Color(0xFF1E293B),
    border = Color(0xFF334155),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    primary = CyanPrimary,
    secondary = VioletSecondary,
    isDark = true
)

val LightAppColors = AppThemeColors(
    background = Color(0xFFF1F5F9),
    surface = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF),
    border = Color(0xFFE2E8F0),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF94A3B8),
    primary = CyanPrimaryLight,
    secondary = VioletSecondaryLight,
    isDark = false
)

val LocalAppColors = staticCompositionLocalOf { DarkAppColors }
