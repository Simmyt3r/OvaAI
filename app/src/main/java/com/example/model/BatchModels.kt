package com.example.model

import android.net.Uri
import java.io.File

enum class FilterPreset(
    val label: String,
    val swatchColors: List<Long>
) {
    Original("Original", listOf(0xFF617A60, 0xFFD6BD9B, 0xFF586F86)),
    Warm("Warm", listOf(0xFF80513A, 0xFFE9B979, 0xFF6C4938)),
    Cool("Cool", listOf(0xFF506C83, 0xFFA6C5CF, 0xFF394A67)),
    Mono("Mono", listOf(0xFF252525, 0xFFB8B8B8, 0xFF686868)),
    Vintage("Vintage", listOf(0xFF735B3D, 0xFFC6A67A, 0xFF5B4B3D)),
    Vivid("Vivid", listOf(0xFF15776A, 0xFFE2AD39, 0xFFA43D54)),
    Bright("Bright", listOf(0xFFA3B8A8, 0xFFF2E9D9, 0xFFD29B80))
}

data class EditedPhotoResult(
    val file: File,
    val fileName: String,
    val mimeType: String,
    val cacheBust: Long
)

data class BatchPhoto(
    val id: String,
    val sourceUri: Uri,
    val displayName: String,
    val mimeType: String,
    val editedResult: EditedPhotoResult? = null,
    val errorMessage: String? = null
)

data class ProgressState(
    val visible: Boolean = false,
    val title: String = "",
    val done: Int = 0,
    val total: Int = 0,
    val detail: String = "",
    val cancellable: Boolean = false
)

data class BatchUiState(
    val photos: List<BatchPhoto> = emptyList(),
    val activeFilter: FilterPreset = FilterPreset.Warm,
    val strength: Float = 0.72f,
    val fullResolution: Boolean = false,
    val isBusy: Boolean = false,
    val progress: ProgressState = ProgressState(),
    val toastMessage: String? = null
) {
    val totalCount: Int get() = photos.size
    val readyCount: Int get() = photos.count { it.editedResult != null }
    val allReady: Boolean get() = totalCount > 0 && readyCount == totalCount
}
