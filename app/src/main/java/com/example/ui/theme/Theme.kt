package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object StudioColors {
    val Background = Color(0xFF070A18)
    val Panel = Color(0xFF0E1428)
    val PanelElevated = Color(0xFF151E3B)
    val CardBackground = Color(0xFF0A0F20)
    val SurfaceInset = Color(0xFF111830)
    val BorderLine = Color(0x229DB4FF)
    val Accent = Color(0xFF7B9AFF)
    val AccentBright = Color(0xFFA7BCFF)
    val AccentMid = Color(0xFF3B3CE0)
    val AccentOn = Color(0xFF060B24)
    val AccentTint = Color(0x1F5B7CFA)
    val AccentTintSoft = Color(0x0E5B7CFA)
    val AccentBorder = Color(0x597B9AFF)
    val AccentActiveBorder = Color(0xBF7B9AFF)
    val TextPrimary = Color(0xFFF4F6FC)
    val TextSoft = Color(0xFFC5CCE2)
    val TextMuted = Color(0xFF919CBF)
    val TextKicker = Color(0xFF7E8BB3)
    val TextDim = Color(0xFF6B779C)
    val CountPillBg = Color(0xFF192242)
    val CountPillText = Color(0xFFDCE4FA)
    val ProgressTrack = Color(0xFF1E284D)
    val DisabledButtonBg = Color(0xFF1E2642)
    val DisabledButtonText = Color(0xFF737FA6)
    val SkippedBg = Color(0xFFF0A48E)
    val SkippedText = Color(0xFF30160F)
    val ToastBg = Color(0xFF151E3B)
    val ToastText = Color(0xFFEEF2FF)
    val Scrim = Color(0x8C000000)
}

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioColors.Accent,
    onPrimary = StudioColors.AccentOn,
    primaryContainer = StudioColors.AccentTint,
    onPrimaryContainer = StudioColors.Accent,
    secondary = StudioColors.CountPillBg,
    onSecondary = StudioColors.CountPillText,
    background = StudioColors.Background,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.Panel,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.PanelElevated,
    onSurfaceVariant = StudioColors.TextMuted,
    outline = StudioColors.BorderLine,
    error = StudioColors.SkippedBg,
    onError = StudioColors.SkippedText
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun BatchFilterStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = BatchFilterTypography,
        shapes = StudioShapes,
        content = content
    )
}
