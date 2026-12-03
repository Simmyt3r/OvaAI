package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.BatchStudioScreen
import com.example.ui.theme.BatchFilterStudioTheme
import com.example.ui.theme.StudioColors
import com.example.viewmodel.BatchFilterViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(StudioColors.Background.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(StudioColors.Background.toArgb())
        )

        setContent {
            BatchFilterStudioTheme {
                val viewModel: BatchFilterViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val listState = rememberLazyListState()

                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickMultipleVisualMedia(),
                    onResult = { uris ->
                        if (uris.isNotEmpty()) {
                            viewModel.addPhotos(uris)
                        }
                    }
                )

                LaunchedEffect(viewModel) {
                    launch {
                        viewModel.shareZipEvents.collect { zipUri ->
                            val readyCount = viewModel.uiState.value.readyCount
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/zip"
                                putExtra(Intent.EXTRA_STREAM, zipUri)
                                putExtra(Intent.EXTRA_SUBJECT, "BatchFilter Studio export")
                                putExtra(Intent.EXTRA_TEXT, "$readyCount edited photo(s)")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            val chooser = Intent.createChooser(
                                shareIntent,
                                getString(R.string.share_chooser_title)
                            )
                            startActivity(chooser)
                        }
                    }

                    launch {
                        viewModel.scrollToProgressEvents.collect {
                            kotlinx.coroutines.delay(50)
                            val idx = listState.layoutInfo.visibleItemsInfo
                                .firstOrNull { it.key == "progress_panel" }?.index
                            if (idx == null) {
                                listState.animateScrollToItem(3)
                            }
                        }
                    }

                    launch {
                        viewModel.scrollToExportEvents.collect {
                            kotlinx.coroutines.delay(50)
                            val targetIndex = if (viewModel.uiState.value.progress.visible) 4 else 3
                            listState.animateScrollToItem(targetIndex)
                        }
                    }
                }

                BatchStudioScreen(
                    uiState = uiState,
                    listState = listState,
                    onAddPhotosClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    onRemovePhoto = viewModel::removePhoto,
                    onClearBatch = viewModel::clearBatch,
                    onSelectFilter = viewModel::selectFilter,
                    onStrengthChange = viewModel::updateStrength,
                    onFullResolutionChange = viewModel::toggleFullResolution,
                    onApplyBatch = viewModel::applyBatch,
                    onCancelWork = viewModel::cancelActiveWork,
                    onSaveToGallery = viewModel::saveToGallery,
                    onExportZip = viewModel::exportZip,
                    onDismissToast = viewModel::dismissToast
                )
            }
        }
    }
}
