package com.example.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BatchUiState
import com.example.model.FilenameTemplate
import com.example.model.FilterAdjustments
import com.example.model.FilterPreset
import com.example.model.SavedFilterPreset
import com.example.model.StudioGlobalConfig
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.theme.StudioColors

@Composable
fun BatchStudioScreen(
    uiState: BatchUiState,
    accountState: UiState<UserAccount>,
    globalConfig: StudioGlobalConfig,
    previewBitmap: Bitmap?,
    savedPresetsState: UiState<List<SavedFilterPreset>>,
    listState: LazyListState,
    onQuotaClick: () -> Unit,
    onAddPhotosClick: () -> Unit,
    onSelectPreviewPhoto: (String) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onClearBatch: () -> Unit,
    onSelectFilter: (FilterPreset) -> Unit,
    onStrengthChange: (Float) -> Unit,
    onFullResolutionChange: (Boolean) -> Unit,
    onAdjustmentsChange: (FilterAdjustments) -> Unit,
    onResetAdjustments: () -> Unit,
    onSaveLook: (String) -> Unit,
    onApplySavedPreset: (SavedFilterPreset) -> Unit,
    onDeleteSavedPreset: (String) -> Unit,
    onTemplateSelected: (FilenameTemplate) -> Unit,
    onCustomPrefixChange: (String) -> Unit,
    onWatermarkToggle: (Boolean) -> Unit,
    onWatermarkTextChange: (String) -> Unit,
    onMuteVideoAudioChange: (Boolean) -> Unit,
    onApplyBatch: () -> Unit,
    onCancelWork: () -> Unit,
    onSaveToGallery: () -> Unit,
    onExportZip: () -> Unit
) {
    val activeAccount = (accountState as? UiState.Success)?.data
    val isSuspended = activeAccount?.isSuspended == true
    val isMaintenance = globalConfig.maintenanceMode
    val quotaBadgeText = remember(accountState) {
        when (accountState) {
            is UiState.Success -> {
                val account = accountState.data
                val remaining = account.remainingWeeklyQuota()
                when {
                    account.hasLifetimeAccess -> "Lifetime Access"
                    remaining == null -> "Unlimited · ${account.subscriptionTier.displayName}"
                    else -> "$remaining left · ${account.subscriptionTier.displayName}"
                }
            }
            is UiState.Loading -> "Syncing…"
            is UiState.Error -> null
        }
    }
    val savedPresets = (savedPresetsState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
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
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "topbar_and_hero") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    StudioTopBar(
                        canClear = !uiState.isBusy && uiState.photos.isNotEmpty(),
                        onClearClick = onClearBatch,
                        quotaBadgeText = quotaBadgeText,
                        onQuotaClick = onQuotaClick
                    )
                    StudioHeroSection()
                    if (isSuspended) {
                        StudioNoticeBanner(
                            text = stringResource(R.string.account_suspended_banner),
                            isWarning = true
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    } else if (isMaintenance) {
                        StudioNoticeBanner(
                            text = stringResource(R.string.maintenance_mode_banner),
                            isWarning = true
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    if (globalConfig.announcementText.isNotBlank()) {
                        StudioNoticeBanner(
                            text = globalConfig.announcementText,
                            isWarning = false
                        )
                    }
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
                        val activePreviewId = uiState.activePreviewPhoto?.id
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
                                            isSelectedPreview = photo.id == activePreviewId,
                                            onSelectPreview = { onSelectPreviewPhoto(photo.id) },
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

            if (uiState.photos.isNotEmpty()) {
                item(key = "live_preview") {
                    LiveFilterPreviewCard(
                        photos = uiState.photos,
                        activePreviewPhoto = uiState.activePreviewPhoto,
                        previewBitmap = previewBitmap,
                        activeFilter = uiState.activeFilter,
                        strength = uiState.strength,
                        adjustments = uiState.adjustments,
                        watermarkEnabled = uiState.watermarkEnabled,
                        watermarkText = uiState.watermarkText,
                        muteVideoAudio = uiState.muteVideoAudio,
                        onMuteVideoAudioChange = onMuteVideoAudioChange,
                        onSelectPreviewPhoto = onSelectPreviewPhoto
                    )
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

            item(key = "fine_tune_saved_looks") {
                FineTuneAndSavedLooksCard(
                    activeFilter = uiState.activeFilter,
                    strength = uiState.strength,
                    adjustments = uiState.adjustments,
                    savedPresets = savedPresets,
                    enabled = !uiState.isBusy,
                    onAdjustmentsChange = onAdjustmentsChange,
                    onResetAdjustments = onResetAdjustments,
                    onSaveLook = onSaveLook,
                    onApplySavedPreset = onApplySavedPreset,
                    onDeleteSavedPreset = onDeleteSavedPreset
                )
            }

            item(key = "export_template_watermark") {
                ExportTemplateAndWatermarkCard(
                    filenameTemplate = uiState.filenameTemplate,
                    customPrefix = uiState.customPrefix,
                    watermarkEnabled = uiState.watermarkEnabled,
                    watermarkText = uiState.watermarkText,
                    hasVideos = uiState.hasVideos,
                    muteVideoAudio = uiState.muteVideoAudio,
                    enabled = !uiState.isBusy,
                    onTemplateSelected = onTemplateSelected,
                    onCustomPrefixChange = onCustomPrefixChange,
                    onWatermarkToggle = onWatermarkToggle,
                    onWatermarkTextChange = onWatermarkTextChange,
                    onMuteVideoAudioChange = onMuteVideoAudioChange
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
                        enabled = !uiState.isBusy && uiState.totalCount > 0 && !isSuspended && !isMaintenance,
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

                    Spacer(modifier = Modifier.height(8.dp))

                    ParentCompanyBadge()
                }
            }
        }
    }
}

@Composable
private fun StudioNoticeBanner(
    text: String,
    isWarning: Boolean
) {
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        color = if (isWarning) StudioColors.SkippedBg.copy(alpha = 0.14f) else StudioColors.AccentTint,
        border = BorderStroke(
            1.dp,
            if (isWarning) StudioColors.SkippedBg.copy(alpha = 0.45f) else StudioColors.AccentBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (isWarning) StudioColors.SkippedBg else StudioColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
        )
    }
}

