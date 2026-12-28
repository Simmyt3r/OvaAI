package com.example.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BatchPhoto
import com.example.model.FilenameTemplate
import com.example.model.FilterAdjustments
import com.example.model.FilterPreset
import com.example.model.SavedFilterPreset
import com.example.processing.PhotoFilterEngine
import com.example.ui.theme.StudioColors
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun LiveFilterPreviewCard(
    photos: List<BatchPhoto>,
    activePreviewPhoto: BatchPhoto?,
    previewBitmap: Bitmap?,
    activeFilter: FilterPreset,
    strength: Float,
    adjustments: FilterAdjustments,
    watermarkEnabled: Boolean,
    watermarkText: String,
    muteVideoAudio: Boolean,
    onMuteVideoAudioChange: (Boolean) -> Unit,
    onSelectPreviewPhoto: (String) -> Unit
) {
    if (photos.isEmpty()) return

    var splitFraction by remember { mutableFloatStateOf(0.55f) }
    var containerWidthPx by remember { mutableFloatStateOf(1f) }

    val isVideoPreview = activePreviewPhoto?.isVideo == true

    val androidMatrix = remember(activeFilter, strength, adjustments) {
        PhotoFilterEngine.buildBlendedFilterMatrix(activeFilter, strength, adjustments)
    }
    val composeColorFilter = remember(androidMatrix) {
        ColorFilter.colorMatrix(ColorMatrix(androidMatrix.array))
    }

    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isVideoPreview) Icons.Rounded.Videocam else Icons.Rounded.Compare,
                    contentDescription = null,
                    tint = StudioColors.Accent,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = if (isVideoPreview) {
                            stringResource(R.string.live_video_preview_title)
                        } else {
                            stringResource(R.string.live_preview_title)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = if (isVideoPreview) {
                            stringResource(R.string.live_video_preview_hint)
                        } else {
                            stringResource(R.string.live_preview_hint)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextMuted
                    )
                }
            }
            if (!isVideoPreview) {
                Text(
                    text = "${(splitFraction * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.Accent
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isVideoPreview && activePreviewPhoto != null) {
            LiveVideoPreviewContent(
                video = activePreviewPhoto,
                activeFilter = activeFilter,
                strength = strength,
                adjustments = adjustments,
                muteVideoAudio = muteVideoAudio,
                onMuteVideoAudioChange = onMuteVideoAudioChange
            )
        } else if (previewBitmap == null || previewBitmap.isRecycled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.CardBackground),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Preparing live preview…",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextMuted
                )
            }
        } else {
            val imageBitmap = remember(previewBitmap) { previewBitmap.asImageBitmap() }
            val aspect = (previewBitmap.width.toFloat() / previewBitmap.height.toFloat().coerceAtLeast(1f))
                .coerceIn(0.8f, 1.65f)
            val leftClipShape = remember(splitFraction) {
                GenericShape { size, _ ->
                    val rightX = size.width * splitFraction.coerceIn(0.05f, 0.95f)
                    moveTo(0f, 0f)
                    lineTo(rightX, 0f)
                    lineTo(rightX, size.height)
                    lineTo(0f, size.height)
                    close()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .aspectRatio(aspect)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(14.dp))
                    .onSizeChanged { containerWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            splitFraction = (change.position.x / containerWidthPx).coerceIn(0.05f, 0.95f)
                        }
                    }
                    .testTag("live_preview_canvas")
            ) {
                // Original photo (right side)
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Original preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Edited photo (left side clipped)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(leftClipShape)
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "Filtered preview",
                        colorFilter = composeColorFilter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (adjustments.vignette > 0.005f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val radius = max(size.width, size.height) * 0.78f
                            drawRect(
                                brush = Brush.radialGradient(
                                    0.0f to Color.Transparent,
                                    0.48f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = (adjustments.vignette * 0.85f).coerceIn(0f, 0.8f)),
                                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                                    radius = radius
                                )
                            )
                        }
                    }

                    if (watermarkEnabled && watermarkText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0x99070A18),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = watermarkText.trim(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = StudioColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Labels
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "AFTER",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = StudioColors.Accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "BEFORE",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Split divider handle
                val dividerX = (containerWidthPx * splitFraction).roundToInt()
                Box(
                    modifier = Modifier
                        .offset { IntOffset(dividerX - 1, 0) }
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(StudioColors.Accent)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset(dividerX - 14, 0) }
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(StudioColors.Accent)
                        .border(2.dp, StudioColors.AccentOn, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "‹›",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = StudioColors.AccentOn
                    )
                }
            }
        }

        if (photos.size > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(photos, key = { _, p -> p.id }) { idx, photo ->
                    val selected = photo.id == activePreviewPhoto?.id
                    Surface(
                        shape = CircleShape,
                        color = if (selected) StudioColors.AccentTint else StudioColors.CountPillBg,
                        border = BorderStroke(
                            1.dp,
                            if (selected) StudioColors.AccentActiveBorder else StudioColors.BorderLine
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onSelectPreviewPhoto(photo.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (photo.isVideo) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = if (selected) StudioColors.Accent else StudioColors.TextSoft,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = if (photo.isVideo) "Video #${idx + 1}" else "Photo #${idx + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                color = if (selected) StudioColors.Accent else StudioColors.TextSoft
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FineTuneAndSavedLooksCard(
    activeFilter: FilterPreset,
    strength: Float,
    adjustments: FilterAdjustments,
    savedPresets: List<SavedFilterPreset>,
    enabled: Boolean,
    onAdjustmentsChange: (FilterAdjustments) -> Unit,
    onResetAdjustments: () -> Unit,
    onSaveLook: (String) -> Unit,
    onApplySavedPreset: (SavedFilterPreset) -> Unit,
    onDeleteSavedPreset: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }

    if (showSaveDialog) {
        SaveCustomLookDialog(
            defaultName = "${activeFilter.label} ${(strength * 100f).roundToInt()}%",
            onDismiss = { showSaveDialog = false },
            onConfirm = { name ->
                showSaveDialog = false
                onSaveLook(name)
            }
        )
    }

    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = StudioColors.Accent,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.fine_tune_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = if (adjustments.isDefault) {
                            "Exposure, contrast, warmth, saturation & vignette"
                        } else {
                            "Custom tonal adjustments active"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextMuted
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse sliders" else "Expand sliders",
                    tint = StudioColors.TextSoft
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            OutlinedButton(
                onClick = { showSaveDialog = true },
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioColors.AccentBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("save_look_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdd,
                    contentDescription = null,
                    tint = StudioColors.Accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.save_look_cta),
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.TextPrimary
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AdjustmentSliderRow(
                    label = "Exposure",
                    value = adjustments.exposure,
                    range = -0.5f..0.5f,
                    displayValue = formatSignedPercent(adjustments.exposure * 200f),
                    enabled = enabled,
                    onValueChange = { onAdjustmentsChange(adjustments.copy(exposure = it)) }
                )
                AdjustmentSliderRow(
                    label = "Contrast",
                    value = adjustments.contrast,
                    range = -0.4f..0.4f,
                    displayValue = formatSignedPercent(adjustments.contrast * 250f),
                    enabled = enabled,
                    onValueChange = { onAdjustmentsChange(adjustments.copy(contrast = it)) }
                )
                AdjustmentSliderRow(
                    label = "Warmth",
                    value = adjustments.warmth,
                    range = -0.5f..0.5f,
                    displayValue = formatSignedPercent(adjustments.warmth * 200f),
                    enabled = enabled,
                    onValueChange = { onAdjustmentsChange(adjustments.copy(warmth = it)) }
                )
                AdjustmentSliderRow(
                    label = "Saturation",
                    value = adjustments.saturation,
                    range = -0.5f..0.5f,
                    displayValue = formatSignedPercent(adjustments.saturation * 200f),
                    enabled = enabled,
                    onValueChange = { onAdjustmentsChange(adjustments.copy(saturation = it)) }
                )
                AdjustmentSliderRow(
                    label = "Vignette",
                    value = adjustments.vignette,
                    range = 0f..0.8f,
                    displayValue = "${((adjustments.vignette / 0.8f) * 100f).roundToInt()}%",
                    enabled = enabled,
                    onValueChange = { onAdjustmentsChange(adjustments.copy(vignette = it)) }
                )

                if (!adjustments.isDefault) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onResetAdjustments,
                            enabled = enabled,
                            modifier = Modifier.testTag("reset_adjustments_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = StudioColors.Accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Reset sliders",
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioColors.Accent
                            )
                        }
                    }
                }
            }
        }

        if (savedPresets.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.saved_looks_title).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.TextKicker
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(savedPresets, key = { it.id }) { preset ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.SurfaceInset,
                        border = BorderStroke(1.dp, StudioColors.BorderLine),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = enabled) { onApplySavedPreset(preset) }
                            .testTag("saved_preset_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${preset.filterName} · ${preset.strengthPercent}%",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                    color = StudioColors.TextMuted
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = enabled) { onDeleteSavedPreset(preset.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Delete ${preset.name}",
                                    tint = StudioColors.TextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExportTemplateAndWatermarkCard(
    filenameTemplate: FilenameTemplate,
    customPrefix: String,
    watermarkEnabled: Boolean,
    watermarkText: String,
    hasVideos: Boolean,
    muteVideoAudio: Boolean,
    enabled: Boolean,
    onTemplateSelected: (FilenameTemplate) -> Unit,
    onCustomPrefixChange: (String) -> Unit,
    onWatermarkToggle: (Boolean) -> Unit,
    onWatermarkTextChange: (String) -> Unit,
    onMuteVideoAudioChange: (Boolean) -> Unit
) {
    StudioPanelCard {
        Text(
            text = stringResource(R.string.export_options_title),
            style = MaterialTheme.typography.titleSmall,
            color = StudioColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilenameTemplate.entries.forEach { template ->
                val selected = template == filenameTemplate
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) StudioColors.AccentTint else StudioColors.SurfaceInset,
                    border = BorderStroke(
                        1.dp,
                        if (selected) StudioColors.AccentActiveBorder else StudioColors.BorderLine
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled) { onTemplateSelected(template) }
                        .testTag("template_${template.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = template.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            color = if (selected) StudioColors.Accent else StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (filenameTemplate == FilenameTemplate.CUSTOM_PREFIX) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = customPrefix,
                onValueChange = onCustomPrefixChange,
                enabled = enabled,
                singleLine = true,
                label = { Text("Filename prefix") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = StudioColors.Accent,
                    unfocusedBorderColor = StudioColors.BorderLine,
                    focusedTextColor = StudioColors.TextPrimary,
                    unfocusedTextColor = StudioColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.SurfaceInset)
                .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(12.dp))
                .clickable(enabled = enabled) { onWatermarkToggle(!watermarkEnabled) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Creator signature watermark",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp),
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = if (watermarkEnabled) {
                        if (hasVideos) {
                            "Adds a subtle bottom-right tag to photos only"
                        } else {
                            "Adds a subtle bottom-right tag to each export"
                        }
                    } else {
                        "Off by default — exports stay watermark-free"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextMuted
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = watermarkEnabled,
                onCheckedChange = onWatermarkToggle,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = StudioColors.AccentOn,
                    checkedTrackColor = StudioColors.Accent,
                    uncheckedThumbColor = StudioColors.TextSoft,
                    uncheckedTrackColor = StudioColors.CountPillBg,
                    uncheckedBorderColor = StudioColors.BorderLine
                ),
                modifier = Modifier.testTag("watermark_switch")
            )
        }

        if (watermarkEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = watermarkText,
                onValueChange = onWatermarkTextChange,
                enabled = enabled,
                singleLine = true,
                label = { Text("Watermark text (photos only)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = StudioColors.Accent,
                    unfocusedBorderColor = StudioColors.BorderLine,
                    focusedTextColor = StudioColors.TextPrimary,
                    unfocusedTextColor = StudioColors.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("watermark_text_input")
            )
        }

        if (hasVideos) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.SurfaceInset)
                    .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(12.dp))
                    .clickable(enabled = enabled) { onMuteVideoAudioChange(!muteVideoAudio) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = null,
                        tint = if (muteVideoAudio) StudioColors.SkippedBg else StudioColors.Accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.mute_video_audio_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp),
                            color = StudioColors.TextPrimary
                        )
                        Text(
                            text = if (muteVideoAudio) {
                                stringResource(R.string.mute_video_audio_on_subtitle)
                            } else {
                                stringResource(R.string.mute_video_audio_off_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioColors.TextMuted
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = muteVideoAudio,
                    onCheckedChange = onMuteVideoAudioChange,
                    enabled = enabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioColors.AccentOn,
                        checkedTrackColor = StudioColors.Accent,
                        uncheckedThumbColor = StudioColors.TextSoft,
                        uncheckedTrackColor = StudioColors.CountPillBg,
                        uncheckedBorderColor = StudioColors.BorderLine
                    ),
                    modifier = Modifier.testTag("mute_video_audio_switch")
                )
            }
        }
    }
}

@Composable
private fun AdjustmentSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayValue: String,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = StudioColors.TextSoft
            )
            Text(
                text = displayValue,
                style = MaterialTheme.typography.labelMedium,
                color = StudioColors.Accent
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = StudioColors.Accent,
                activeTrackColor = StudioColors.Accent,
                inactiveTrackColor = StudioColors.ProgressTrack
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SaveCustomLookDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(defaultName.take(40)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.Panel,
        titleContentColor = StudioColors.TextPrimary,
        textContentColor = StudioColors.TextSoft,
        title = { Text("Save custom look") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Save your preset, strength, and manual sliders to reuse across future batches.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextMuted
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    singleLine = true,
                    label = { Text("Look name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StudioColors.Accent,
                        unfocusedBorderColor = StudioColors.BorderLine,
                        focusedTextColor = StudioColors.TextPrimary,
                        unfocusedTextColor = StudioColors.TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_look_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.Accent,
                    contentColor = StudioColors.AccentOn
                )
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = StudioColors.TextMuted)
            }
        }
    )
}

private fun formatSignedPercent(value: Float): String {
    val rounded = value.roundToInt()
    return if (rounded > 0) "+$rounded" else "$rounded"
}
