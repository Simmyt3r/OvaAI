package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object StudioColors {
    val Background = Color(0xFF0B100D)
    val Panel = Color(0xFF121914)
    val PanelElevated = Color(0xFF17211A)
    val CardBackground = Color(0xFF0D130F)
    val BorderLine = Color(0x17E0EFDC)
    val Accent = Color(0xFFB9F36E)
    val AccentBright = Color(0xFFD0FF8D)
    val AccentMid = Color(0xFF8FCB4E)
    val AccentOn = Color(0xFF182411)
    val AccentTint = Color(0x1AB9F36E)
    val AccentTintSoft = Color(0x0CB9F36E)
    val AccentBorder = Color(0x52B9F36E)
    val AccentActiveBorder = Color(0xB3B9F36E)
    val TextPrimary = Color(0xFFF3F5EF)
    val TextSoft = Color(0xFFC2CBBF)
    val TextMuted = Color(0xFF94A095)
    val TextKicker = Color(0xFF829184)
    val TextDim = Color(0xFF6F7A70)
    val CountPillBg = Color(0xFF202B23)
    val CountPillText = Color(0xFFDCE6D5)
    val ProgressTrack = Color(0xFF263128)
    val DisabledButtonBg = Color(0xFF283329)
    val DisabledButtonText = Color(0xFF7E897C)
    val SkippedBg = Color(0xFFF0A48E)
    val SkippedText = Color(0xFF30160F)
    val ToastBg = Color(0xFF1A241C)
    val ToastText = Color(0xFFEAF4E3)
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
