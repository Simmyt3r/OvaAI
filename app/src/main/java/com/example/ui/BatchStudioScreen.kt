package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BatchUiState
import com.example.model.FilterPreset
import com.example.ui.theme.StudioColors

@Composable
fun BatchStudioScreen(
    uiState: BatchUiState,
    listState: LazyListState,
    onAddPhotosClick: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onClearBatch: () -> Unit,
    onSelectFilter: (FilterPreset) -> Unit,
    onStrengthChange: (Float) -> Unit,
    onFullResolutionChange: (Boolean) -> Unit,
    onApplyBatch: () -> Unit,
    onCancelWork: () -> Unit,
    onSaveToGallery: () -> Unit,
    onExportZip: () -> Unit,
    onDismissToast: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.Background)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0x1F7DB548),
                        StudioColors.Background.copy(alpha = 0f)
                    ),
                    endY = 700f
                )
            )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            val horizontalPadding = when {
                maxWidth >= 600.dp -> 28.dp
                maxWidth < 360.dp -> 13.dp
                else -> 18.dp
            }
            val photoColumns = if (maxWidth >= 600.dp) 5 else 3
            val filterColumns = when {
                maxWidth >= 600.dp -> 7
                maxWidth < 360.dp -> 3
                else -> 4
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 8.dp,
                    bottom = 36.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "topbar_and_hero") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        StudioTopBar(
                            canClear = !uiState.isBusy && uiState.photos.isNotEmpty(),
                            onClearClick = onClearBatch
                        )
                        StudioHeroSection()
                    }
                }

                item(key = "step_01_batch") {
                    StudioPanelCard {
                        SectionHeader(
                            kicker = stringResource(R.string.step_01),
                            title = stringResource(R.string.section_batch_title),
                            badgeText = stringResource(R.string.selected_count_format, uiState.totalCount),
                            isAccentBadge = false
                        )

                        Spacer(modifier = Modifier.height(15.dp))

                        AddPhotosPickerButton(
                            enabled = !uiState.isBusy,
                            onClick = onAddPhotosClick
                        )

                        Spacer(modifier = Modifier.height(13.dp))

                        if (uiState.photos.isEmpty()) {
                            EmptyBatchCard()
                        } else {
                            val photoRows = remember(uiState.photos, photoColumns) {
                                uiState.photos.chunked(photoColumns)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                var runningIndex = 0
                                photoRows.forEach { rowPhotos ->
                                    val rowStartIndex = runningIndex
                                    runningIndex += rowPhotos.size
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        rowPhotos.forEachIndexed { colIdx, photo ->
                                            BatchPhotoCard(
                                                photo = photo,
                                                index = rowStartIndex + colIdx,
                                                canRemove = !uiState.isBusy,
                                                onRemove = { onRemovePhoto(photo.id) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(photoColumns - rowPhotos.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "step_02_filter") {
                    FilterPresetSection(
                        activeFilter = uiState.activeFilter,
                        strength = uiState.strength,
                        fullResolution = uiState.fullResolution,
                        columns = filterColumns,
                        enabled = !uiState.isBusy,
                        onSelectFilter = onSelectFilter,
                        onStrengthChange = onStrengthChange,
                        onFullResolutionChange = onFullResolutionChange
                    )
                }

                if (uiState.progress.visible) {
                    item(key = "progress_panel") {
                        ProgressPanelCard(
                            progress = uiState.progress,
                            isBusy = uiState.isBusy,
                            onCancel = onCancelWork
                        )
                    }
                }

                if (uiState.readyCount > 0) {
                    item(key = "step_03_export") {
                        AnimatedVisibility(visible = uiState.readyCount > 0) {
                            ExportPanelCard(
                                readyCount = uiState.readyCount,
                                enabled = !uiState.isBusy,
                                onSaveToGallery = onSaveToGallery,
                                onExportZip = onExportZip
                            )
                        }
                    }
                }

                item(key = "apply_and_privacy") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val applyLabel = if (uiState.allReady) {
                            stringResource(
                                R.string.reapply_button_format,
                                uiState.activeFilter.label,
                                uiState.totalCount
                            )
                        } else {
                            stringResource(
                                R.string.apply_button_format,
                                uiState.activeFilter.label,
                                uiState.totalCount
                            )
                        }

                        ApplyBatchButton(
                            label = applyLabel,
                            enabled = !uiState.isBusy && uiState.totalCount > 0,
                            onClick = onApplyBatch
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = stringResource(R.string.privacy_note),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            color = StudioColors.TextDim,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 470.dp)
                        )
                    }
                }
            }
        }

        StudioToastBanner(
            message = uiState.toastMessage,
            onDismiss = onDismissToast,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
