package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.example.model.BatchPhoto
import com.example.model.FilterPreset
import com.example.model.ProgressState
import com.example.model.formatMediaDuration
import com.example.ui.theme.LocalThemeController
import com.example.ui.theme.StudioColors
import kotlin.math.roundToInt

@Composable
fun ThemeToggleButton(
    modifier: Modifier = Modifier,
    showLabel: Boolean = false
) {
    val themeController = LocalThemeController.current
    val isDark = themeController.isDark
    val cd = if (isDark) "Switch to Light mode" else "Switch to Dark mode"

    Surface(
        shape = CircleShape,
        color = StudioColors.SurfaceInset,
        border = BorderStroke(1.dp, StudioColors.BorderLine),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = themeController.onToggle)
            .semantics { contentDescription = cd }
            .testTag("theme_toggle_button")
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (showLabel) 11.dp else 9.dp,
                vertical = 8.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                contentDescription = null,
                tint = if (isDark) StudioColors.ToolMidjourney else StudioColors.Accent,
                modifier = Modifier.size(17.dp)
            )
            if (showLabel) {
                Text(
                    text = if (isDark) "Light" else "Dark",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                    color = StudioColors.TextPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun StudioTopBar(
    canClear: Boolean,
    onClearClick: () -> Unit,
    quotaBadgeText: String? = null,
    onQuotaClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_ovaai_logo_1796459548282),
                contentDescription = stringResource(R.string.logo_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.5.dp,
                        color = StudioColors.AccentBorder,
                        shape = CircleShape
                    )
            )

            Column {
                Text(
                    text = buildAnnotatedString {
                        append(stringResource(R.string.brand_first))
                        withStyle(SpanStyle(color = StudioColors.Accent)) {
                            append(stringResource(R.string.brand_second))
                        }
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.brand_caption),
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.TextKicker,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (quotaBadgeText != null && onQuotaClick != null) {
                Surface(
                    shape = CircleShape,
                    color = StudioColors.AccentTint,
                    border = BorderStroke(1.dp, StudioColors.AccentBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onQuotaClick)
                        .testTag("quota_pill_button")
                ) {
                    Text(
                        text = quotaBadgeText,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                        color = StudioColors.Accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            if (canClear) {
                TextButton(
                    onClick = onClearClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clear_batch_button")
                ) {
                    Text(
                        text = stringResource(R.string.clear_batch),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        color = StudioColors.TextMuted
                    )
                }
            }

            ThemeToggleButton()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioHeroSection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 22.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                StudioColors.Accent,
                                StudioColors.Accent.copy(alpha = 0.15f)
                            )
                        ),
                        shape = CircleShape
                    )
            )
            Text(
                text = stringResource(R.string.eyebrow_privacy),
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.TextSoft
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = buildAnnotatedString {
                append(stringResource(R.string.hero_title_line1))
                append("\n")
                withStyle(SpanStyle(color = StudioColors.Accent)) {
                    append(stringResource(R.string.hero_title_line2))
                }
            },
            style = MaterialTheme.typography.displayLarge,
            color = StudioColors.TextPrimary
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.hero_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = StudioColors.TextMuted,
            modifier = Modifier.widthIn(max = 540.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeroFeaturePill(
                icon = Icons.Rounded.AutoFixHigh,
                label = stringResource(R.string.pill_remove_ai_label)
            )
            HeroFeaturePill(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.pill_full_res)
            )
            HeroFeaturePill(
                icon = Icons.Rounded.VerifiedUser,
                label = stringResource(R.string.pill_no_watermark)
            )
            HeroFeaturePill(
                icon = Icons.Rounded.OfflineBolt,
                label = stringResource(R.string.pill_offline)
            )
        }
    }
}

@Composable
private fun HeroFeaturePill(
    icon: ImageVector,
    label: String
) {
    Surface(
        shape = CircleShape,
        color = StudioColors.PillSurface,
        border = BorderStroke(1.dp, StudioColors.BorderLine)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = StudioColors.Accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                color = StudioColors.TextSoft
            )
        }
    }
}

@Composable
fun SectionHeader(
    kicker: String,
    title: String,
    badgeText: String,
    isAccentBadge: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = kicker,
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.TextKicker
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = StudioColors.TextPrimary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Surface(
            shape = CircleShape,
            color = if (isAccentBadge) StudioColors.AccentTint else StudioColors.CountPillBg
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                color = if (isAccentBadge) StudioColors.Accent else StudioColors.CountPillText,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
fun AddPhotosPickerButton(
    enabled: Boolean,
    onClick: () -> Unit
) {
    val dashColor = StudioColors.AccentBorder
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(15.dp))
            .background(StudioColors.AccentTintSoft)
            .drawBehind {
                drawRoundRect(
                    color = dashColor,
                    cornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx()),
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                )
            }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(13.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .testTag("add_photos_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.Accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = StudioColors.AccentOn,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = stringResource(R.string.add_photos_title),
                style = MaterialTheme.typography.titleSmall,
                color = StudioColors.TextPrimary
            )
            Text(
                text = stringResource(R.string.add_photos_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = StudioColors.TextMuted
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = StudioColors.Accent,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun EmptyBatchCard() {
    val dashColor = StudioColors.BorderLine
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(14.dp))
            .drawBehind {
                drawRoundRect(
                    color = dashColor,
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )
            }
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Collections,
            contentDescription = null,
            tint = StudioColors.Accent.copy(alpha = 0.78f),
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_title),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp),
            color = StudioColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.empty_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.TextMuted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun BatchPhotoCard(
    photo: BatchPhoto,
    index: Int,
    canRemove: Boolean,
    onRemove: () -> Unit,
    isSelectedPreview: Boolean = false,
    onSelectPreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val imageModel = remember(photo.id, photo.editedResult?.cacheBust, photo.sourceUri, photo.isVideo) {
        val data: Any = photo.editedResult?.file ?: photo.sourceUri
        ImageRequest.Builder(context)
            .data(data)
            .apply {
                if (photo.isVideo) {
                    decoderFactory(VideoFrameDecoder.Factory())
                    videoFrameMillis(0L)
                }
            }
            .size(360)
            .crossfade(true)
            .build()
    }

    Box(
        modifier = modifier
            .aspectRatio(1f / 1.12f)
            .clip(RoundedCornerShape(12.dp))
            .background(StudioColors.CardBackground)
            .border(
                width = if (isSelectedPreview) 1.8.dp else 1.dp,
                color = if (isSelectedPreview) StudioColors.AccentActiveBorder else StudioColors.BorderLine,
                shape = RoundedCornerShape(12.dp)
            )
            .then(
                if (onSelectPreview != null) {
                    Modifier.clickable(onClick = onSelectPreview)
                } else {
                    Modifier
                }
            )
            .testTag("photo_card_${index + 1}")
    ) {
        AsyncImage(
            model = imageModel,
            contentDescription = photo.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (photo.editedResult != null) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = StudioColors.Accent,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
            ) {
                Text(
                    text = stringResource(R.string.badge_edited).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = StudioColors.AccentOn,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        } else if (photo.errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = StudioColors.SkippedBg,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
            ) {
                Text(
                    text = stringResource(R.string.badge_skipped).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = StudioColors.SkippedText,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(7.dp),
            color = Color.Black.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(7.dp)
        ) {
            Text(
                text = (index + 1).toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 0.2.sp
                ),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }

        if (photo.isVideo) {
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(7.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Video",
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = photo.durationMs?.let { formatMediaDuration(it) } ?: "VID",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            letterSpacing = 0.2.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }

        val removeCd = stringResource(R.string.remove_photo_cd, photo.displayName)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(48.dp)
                .clickable(
                    enabled = canRemove,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onRemove
                )
                .semantics { contentDescription = removeCd }
                .testTag("remove_photo_${index + 1}"),
            contentAlignment = Alignment.TopEnd
        ) {
            Box(
                modifier = Modifier
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
fun FilterPresetSection(
    activeFilter: FilterPreset,
    strength: Float,
    fullResolution: Boolean,
    columns: Int,
    enabled: Boolean,
    onSelectFilter: (FilterPreset) -> Unit,
    onStrengthChange: (Float) -> Unit,
    onFullResolutionChange: (Boolean) -> Unit
) {
    StudioPanelCard {
        SectionHeader(
            kicker = stringResource(R.string.step_02),
            title = stringResource(R.string.section_filter_title),
            badgeText = activeFilter.label,
            isAccentBadge = true
        )

        Spacer(modifier = Modifier.height(15.dp))

        val rows = remember(columns) { FilterPreset.entries.chunked(columns) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { rowPresets ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowPresets.forEach { preset ->
                        FilterChipCard(
                            preset = preset,
                            selected = preset == activeFilter,
                            enabled = enabled,
                            onClick = { onSelectFilter(preset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowPresets.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.filter_strength_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp),
                    color = StudioColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.filter_strength_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextMuted
                )
            }
            Text(
                text = stringResource(R.string.percent_format, (strength * 100f).roundToInt()),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = StudioColors.Accent
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Slider(
            value = strength,
            onValueChange = onStrengthChange,
            enabled = enabled,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = StudioColors.Accent,
                activeTrackColor = StudioColors.Accent,
                inactiveTrackColor = StudioColors.ProgressTrack,
                disabledThumbColor = StudioColors.DisabledButtonText,
                disabledActiveTrackColor = StudioColors.DisabledButtonText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("strength_slider")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.SurfaceInset)
                .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(12.dp))
                .clickable(enabled = enabled) { onFullResolutionChange(!fullResolution) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.output_quality_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp),
                    color = StudioColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (fullResolution) {
                        stringResource(R.string.output_quality_full_subtitle)
                    } else {
                        stringResource(R.string.output_quality_fast_subtitle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextMuted
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = fullResolution,
                onCheckedChange = onFullResolutionChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = StudioColors.AccentOn,
                    checkedTrackColor = StudioColors.Accent,
                    uncheckedThumbColor = StudioColors.TextSoft,
                    uncheckedTrackColor = StudioColors.CountPillBg,
                    uncheckedBorderColor = StudioColors.BorderLine
                ),
                modifier = Modifier.testTag("full_resolution_switch")
            )
        }
    }
}

@Composable
private fun FilterChipCard(
    preset: FilterPreset,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (selected) StudioColors.AccentTint else StudioColors.SurfaceInset
    val borderColor = if (selected) StudioColors.AccentActiveBorder else StudioColors.BorderLine
    val textColor = if (selected) StudioColors.TextPrimary else StudioColors.TextSoft

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(9.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .testTag("filter_chip_${preset.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    Brush.linearGradient(
                        colors = preset.swatchColors.map { Color(it) }
                    )
                )
        )
        Text(
            text = preset.label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ProgressPanelCard(
    progress: ProgressState,
    isBusy: Boolean,
    onCancel: () -> Unit
) {
    val targetFraction = if (progress.total > 0) {
        (progress.done.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        label = "progress_fraction"
    )

    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = progress.title,
                style = MaterialTheme.typography.titleSmall,
                color = StudioColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${progress.done} / ${progress.total}",
                style = MaterialTheme.typography.labelMedium,
                color = StudioColors.Accent
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(StudioColors.ProgressTrack)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(StudioColors.AccentMid, StudioColors.AccentBright)
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = progress.detail.ifBlank { stringResource(R.string.progress_default_detail) },
                style = MaterialTheme.typography.bodySmall,
                color = StudioColors.TextMuted,
                modifier = Modifier.weight(1f)
            )

            if (isBusy && progress.cancellable) {
                Spacer(modifier = Modifier.width(12.dp))
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioColors.SkippedBg.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = StudioColors.SkippedBg.copy(alpha = 0.1f),
                        contentColor = StudioColors.SkippedBg
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cancel_processing_button")
                ) {
                    Text(
                        text = stringResource(R.string.cancel_processing),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
fun ExportPanelCard(
    readyCount: Int,
    enabled: Boolean,
    onSaveToGallery: () -> Unit,
    onExportZip: () -> Unit
) {
    StudioPanelCard {
        SectionHeader(
            kicker = stringResource(R.string.step_03),
            title = stringResource(R.string.section_export_title),
            badgeText = stringResource(R.string.ready_count_format, readyCount),
            isAccentBadge = true
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            OutlinedButton(
                onClick = onSaveToGallery,
                enabled = enabled,
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(1.dp, StudioColors.Accent.copy(alpha = 0.28f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = StudioColors.Accent.copy(alpha = 0.08f),
                    contentColor = StudioColors.TextPrimary
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("save_gallery_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.save_to_gallery),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onExportZip,
                enabled = enabled,
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.Accent,
                    contentColor = StudioColors.AccentOn
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("export_zip_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderZip,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.export_zip),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.export_note),
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.TextMuted
        )
    }
}

@Composable
fun ApplyBatchButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = StudioColors.Accent,
            contentColor = StudioColors.AccentOn,
            disabledContainerColor = StudioColors.DisabledButtonBg,
            disabledContentColor = StudioColors.DisabledButtonText
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .testTag("apply_batch_button")
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun StudioPanelCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = StudioColors.Panel,
        border = BorderStroke(1.dp, StudioColors.BorderLine),
        tonalElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            StudioColors.PanelSheenTop,
                            StudioColors.PanelSheenBottom
                        )
                    )
                )
                .padding(17.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
fun ParentCompanyBadge(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.silabs_logo),
            contentDescription = stringResource(R.string.parent_logo_cd),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(1.dp, StudioColors.BorderLine, CircleShape)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.parent_company_label),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = StudioColors.TextDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StudioToastBanner(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StudioColors.ToastBg,
            border = BorderStroke(1.dp, StudioColors.Accent.copy(alpha = 0.25f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .clickable(onClick = onDismiss)
                .testTag("studio_toast")
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = StudioColors.ToastText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}
