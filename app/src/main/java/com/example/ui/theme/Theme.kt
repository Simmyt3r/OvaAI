package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class StudioColorPalette(
    val isDark: Boolean,
    val Background: Color,
    val Panel: Color,
    val PanelElevated: Color,
    val CardBackground: Color,
    val SurfaceInset: Color,
    val BorderLine: Color,
    val Accent: Color,
    val AccentBright: Color,
    val AccentMid: Color,
    val AccentOn: Color,
    val AccentTint: Color,
    val AccentTintSoft: Color,
    val AccentBorder: Color,
    val AccentActiveBorder: Color,
    val TextPrimary: Color,
    val TextSoft: Color,
    val TextMuted: Color,
    val TextKicker: Color,
    val TextDim: Color,
    val CountPillBg: Color,
    val CountPillText: Color,
    val ProgressTrack: Color,
    val DisabledButtonBg: Color,
    val DisabledButtonText: Color,
    val SkippedBg: Color,
    val SkippedText: Color,
    val ToastBg: Color,
    val ToastText: Color,
    val Scrim: Color,
    val TopGlow: Color,
    val PanelSheenTop: Color,
    val PanelSheenBottom: Color,
    val PillSurface: Color,
    val SuccessAccent: Color,
    val SuccessTint: Color,
    val ToolGemini: Color,
    val ToolChatGpt: Color,
    val ToolMidjourney: Color,
    val ToolFirefly: Color,
    val ToolIdeogram: Color
)

val DarkStudioPalette = StudioColorPalette(
    isDark = true,
    Background = Color(0xFF070A18),
    Panel = Color(0xFF0E1428),
    PanelElevated = Color(0xFF151E3B),
    CardBackground = Color(0xFF0A0F20),
    SurfaceInset = Color(0xFF111830),
    BorderLine = Color(0x229DB4FF),
    Accent = Color(0xFF7B9AFF),
    AccentBright = Color(0xFFA7BCFF),
    AccentMid = Color(0xFF3B3CE0),
    AccentOn = Color(0xFF060B24),
    AccentTint = Color(0x1F5B7CFA),
    AccentTintSoft = Color(0x0E5B7CFA),
    AccentBorder = Color(0x597B9AFF),
    AccentActiveBorder = Color(0xBF7B9AFF),
    TextPrimary = Color(0xFFF4F6FC),
    TextSoft = Color(0xFFC5CCE2),
    TextMuted = Color(0xFF919CBF),
    TextKicker = Color(0xFF7E8BB3),
    TextDim = Color(0xFF6B779C),
    CountPillBg = Color(0xFF192242),
    CountPillText = Color(0xFFDCE4FA),
    ProgressTrack = Color(0xFF1E284D),
    DisabledButtonBg = Color(0xFF1E2642),
    DisabledButtonText = Color(0xFF737FA6),
    SkippedBg = Color(0xFFF0A48E),
    SkippedText = Color(0xFF30160F),
    ToastBg = Color(0xFF151E3B),
    ToastText = Color(0xFFEEF2FF),
    Scrim = Color(0x8C000000),
    TopGlow = Color(0x2B3B3CE0),
    PanelSheenTop = Color(0x09FFFFFF),
    PanelSheenBottom = Color(0x03FFFFFF),
    PillSurface = Color(0x08FFFFFF),
    SuccessAccent = Color(0xFF34D399),
    SuccessTint = Color(0x1F34D399),
    ToolGemini = Color(0xFF7B9AFF),
    ToolChatGpt = Color(0xFF34D399),
    ToolMidjourney = Color(0xFFFBBF24),
    ToolFirefly = Color(0xFFFB7185),
    ToolIdeogram = Color(0xFFC084FC)
)

val LightStudioPalette = StudioColorPalette(
    isDark = false,
    Background = Color(0xFFF4F6FC),
    Panel = Color(0xFFFFFFFF),
    PanelElevated = Color(0xFFF8FAFF),
    CardBackground = Color(0xFFF0F4FC),
    SurfaceInset = Color(0xFFEAF0FB),
    BorderLine = Color(0x242A3E7A),
    Accent = Color(0xFF3554E8),
    AccentBright = Color(0xFF233EC4),
    AccentMid = Color(0xFF4C68F5),
    AccentOn = Color(0xFFFFFFFF),
    AccentTint = Color(0x183554E8),
    AccentTintSoft = Color(0x0D3554E8),
    AccentBorder = Color(0x4D3554E8),
    AccentActiveBorder = Color(0xCC3554E8),
    TextPrimary = Color(0xFF0E152B),
    TextSoft = Color(0xFF323E5E),
    TextMuted = Color(0xFF566384),
    TextKicker = Color(0xFF4B587C),
    TextDim = Color(0xFF667396),
    CountPillBg = Color(0xFFE4EBFA),
    CountPillText = Color(0xFF1E3266),
    ProgressTrack = Color(0xFFD8E1F5),
    DisabledButtonBg = Color(0xFFE2E8F5),
    DisabledButtonText = Color(0xFF8390B0),
    SkippedBg = Color(0xFFB91C1C),
    SkippedText = Color(0xFFFFFFFF),
    ToastBg = Color(0xFF141D38),
    ToastText = Color(0xFFF8FAFF),
    Scrim = Color(0x660A1024),
    TopGlow = Color(0x183554E8),
    PanelSheenTop = Color(0xFFFFFFFF),
    PanelSheenBottom = Color(0xFFF9FBFF),
    PillSurface = Color(0xFFEFF3FC),
    SuccessAccent = Color(0xFF059669),
    SuccessTint = Color(0x1A059669),
    ToolGemini = Color(0xFF3554E8),
    ToolChatGpt = Color(0xFF059669),
    ToolMidjourney = Color(0xFFD97706),
    ToolFirefly = Color(0xFFE11D48),
    ToolIdeogram = Color(0xFF7C3AED)
)

@Immutable
data class ThemeController(
    val isDark: Boolean,
    val onToggle: () -> Unit
)

val LocalStudioColors = staticCompositionLocalOf { DarkStudioPalette }
val LocalThemeController = staticCompositionLocalOf {
    ThemeController(isDark = true, onToggle = {})
}

object StudioColors {
    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.isDark
    val Background: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.Background
    val Panel: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.Panel
    val PanelElevated: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.PanelElevated
    val CardBackground: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.CardBackground
    val SurfaceInset: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.SurfaceInset
    val BorderLine: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.BorderLine
    val Accent: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.Accent
    val AccentBright: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.AccentBright
    val AccentMid: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.AccentMid
    val AccentOn: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.AccentOn
    val AccentTint: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.AccentTint
    val AccentTintSoft: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.AccentTintSoft
    val AccentBorder: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.AccentBorder
    val AccentActiveBorder: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.AccentActiveBorder
    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.TextPrimary
    val TextSoft: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.TextSoft
    val TextMuted: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.TextMuted
    val TextKicker: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.TextKicker
    val TextDim: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.TextDim
    val CountPillBg: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.CountPillBg
    val CountPillText: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.CountPillText
    val ProgressTrack: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.ProgressTrack
    val DisabledButtonBg: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.DisabledButtonBg
    val DisabledButtonText: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.DisabledButtonText
    val SkippedBg: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.SkippedBg
    val SkippedText: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.SkippedText
    val ToastBg: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.ToastBg
    val ToastText: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.ToastText
    val Scrim: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.Scrim
    val TopGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.TopGlow
    val PanelSheenTop: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.PanelSheenTop
    val PanelSheenBottom: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.PanelSheenBottom
    val PillSurface: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.PillSurface
    val SuccessAccent: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.SuccessAccent
    val SuccessTint: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.SuccessTint
    val ToolGemini: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.ToolGemini
    val ToolChatGpt: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.ToolChatGpt
    val ToolMidjourney: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.ToolMidjourney
    val ToolFirefly: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.ToolFirefly
    val ToolIdeogram: Color
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current.ToolIdeogram
}

private val StudioDarkColorScheme = darkColorScheme(
    primary = DarkStudioPalette.Accent,
    onPrimary = DarkStudioPalette.AccentOn,
    primaryContainer = DarkStudioPalette.AccentTint,
    onPrimaryContainer = DarkStudioPalette.Accent,
    secondary = DarkStudioPalette.CountPillBg,
    onSecondary = DarkStudioPalette.CountPillText,
    background = DarkStudioPalette.Background,
    onBackground = DarkStudioPalette.TextPrimary,
    surface = DarkStudioPalette.Panel,
    onSurface = DarkStudioPalette.TextPrimary,
    surfaceVariant = DarkStudioPalette.PanelElevated,
    onSurfaceVariant = DarkStudioPalette.TextMuted,
    outline = DarkStudioPalette.BorderLine,
    error = DarkStudioPalette.SkippedBg,
    onError = DarkStudioPalette.SkippedText
)

private val StudioLightColorScheme = lightColorScheme(
    primary = LightStudioPalette.Accent,
    onPrimary = LightStudioPalette.AccentOn,
    primaryContainer = LightStudioPalette.AccentTint,
    onPrimaryContainer = LightStudioPalette.Accent,
    secondary = LightStudioPalette.CountPillBg,
    onSecondary = LightStudioPalette.CountPillText,
    background = LightStudioPalette.Background,
    onBackground = LightStudioPalette.TextPrimary,
    surface = LightStudioPalette.Panel,
    onSurface = LightStudioPalette.TextPrimary,
    surfaceVariant = LightStudioPalette.PanelElevated,
    onSurfaceVariant = LightStudioPalette.TextMuted,
    outline = LightStudioPalette.BorderLine,
    error = LightStudioPalette.SkippedBg,
    onError = LightStudioPalette.SkippedText
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun BatchFilterStudioTheme(
    darkTheme: Boolean = true,
    onToggleTheme: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkStudioPalette else LightStudioPalette
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    val controller = ThemeController(isDark = darkTheme, onToggle = onToggleTheme)

    CompositionLocalProvider(
        LocalStudioColors provides palette,
        LocalThemeController provides controller
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BatchFilterTypography,
            shapes = StudioShapes,
            content = content
        )
    }
}
