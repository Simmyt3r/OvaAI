package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.BatchHistoryEntry
import com.example.model.FilenameTemplate
import com.example.model.FilterPreset
import com.example.model.UiState
import com.example.ui.theme.StudioColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HistoryScreen(
    historyState: UiState<List<BatchHistoryEntry>>,
    thumbnailFileProvider: (String) -> File,
    onReuseLook: (BatchHistoryEntry) -> Unit,
    onShareRecipe: (BatchHistoryEntry) -> Unit,
    onDeleteEntry: (String) -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "history_header") {
                Column(modifier = Modifier.padding(bottom = 6.dp)) {
                    Text(
                        text = "ACTIVITY LOG",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextKicker
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Batch History",
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                        color = StudioColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Every processed batch is logged to your account so you can reuse or share any look.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = StudioColors.TextMuted
                    )
                }
            }

            when (historyState) {
                is UiState.Loading -> {
                    item(key = "history_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = StudioColors.Accent)
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "history_error") {
                        StudioPanelCard {
                            Text(
                                text = "Could not load history",
                                style = MaterialTheme.typography.titleSmall,
                                color = StudioColors.SkippedBg
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = historyState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextMuted
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    if (historyState.data.isEmpty()) {
                        item(key = "history_empty") {
                            StudioPanelCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = StudioColors.Accent.copy(alpha = 0.75f),
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.history_empty_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = StudioColors.TextPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.history_empty_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioColors.TextMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = historyState.data,
                            key = { it.id }
                        ) { entry ->
                            HistoryEntryCard(
                                entry = entry,
                                thumbnailFile = thumbnailFileProvider(entry.id),
                                onReuseLook = { onReuseLook(entry) },
                                onShareRecipe = { onShareRecipe(entry) },
                                onDelete = { onDeleteEntry(entry.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryEntryCard(
    entry: BatchHistoryEntry,
    thumbnailFile: File,
    onReuseLook: () -> Unit,
    onShareRecipe: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val preset = remember(entry.filterName) {
        FilterPreset.entries.firstOrNull { it.label == entry.filterName } ?: FilterPreset.Warm
    }
    val dateFormatter = remember { SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()) }
    val dateText = remember(entry.createdAt) {
        entry.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Just now"
    }
    val statusText = when (entry.exportAction) {
        "gallery" -> "Saved to Gallery"
        "zip" -> "Exported ZIP"
        else -> "Processed"
    }
    val hasThumbnail = remember(entry.id, thumbnailFile.lastModified()) {
        thumbnailFile.exists() && thumbnailFile.length() > 0L
    }
    val hasCustomTweaks = !entry.toAdjustments().isDefault
    val template = remember(entry.filenameTemplate) {
        FilenameTemplate.fromId(entry.filenameTemplate)
    }

    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (hasThumbnail) {
                    val thumbModel = remember(entry.id, thumbnailFile.lastModified()) {
                        ImageRequest.Builder(context)
                            .data(thumbnailFile)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = thumbModel,
                        contentDescription = "${entry.filterName} batch thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, StudioColors.AccentBorder, RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(preset.swatchColors.map { Color(it) })
                            )
                    )
                }

                Column {
                    Text(
                        text = "${entry.filterName} · ${entry.strengthPercent}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val resLabel = if (entry.fullResolution) "Full res" else "2560px"
                    val photoUnit = if (entry.photoCount == 1L) "photo" else "photos"
                    Text(
                        text = "${entry.photoCount} $photoUnit · $resLabel · $dateText",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextMuted
                    )
                    if (hasCustomTweaks || template != FilenameTemplate.NUMBERED || entry.watermarkEnabled) {
                        Spacer(modifier = Modifier.height(3.dp))
                        val extras = buildList {
                            if (hasCustomTweaks) add("Fine-tuned")
                            if (template != FilenameTemplate.NUMBERED) add(template.label)
                            if (entry.watermarkEnabled) add("Watermark")
                        }.joinToString(" · ")
                        Text(
                            text = extras,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                            color = StudioColors.Accent
                        )
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_history_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete history item",
                    tint = StudioColors.TextMuted
                )
            }
        }

        if (entry.photoNames.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = entry.photoNames.take(3).joinToString(", ") +
                    if (entry.photoNames.size > 3) " +${entry.photoNames.size - 3} more" else "",
                style = MaterialTheme.typography.bodySmall,
                color = StudioColors.TextSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (entry.exportAction == "processed") {
                    StudioColors.CountPillBg
                } else {
                    StudioColors.AccentTint
                }
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                    color = if (entry.exportAction == "processed") {
                        StudioColors.CountPillText
                    } else {
                        StudioColors.Accent
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onShareRecipe,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioColors.BorderLine),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("share_recipe_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = StudioColors.TextSoft,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.share_look_recipe),
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.TextSoft
                    )
                }

                OutlinedButton(
                    onClick = onReuseLook,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioColors.Accent.copy(alpha = 0.35f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reuse_look_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.reuse_look),
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.TextPrimary
                    )
                }
            }
        }
    }
}
