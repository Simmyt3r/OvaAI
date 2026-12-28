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

data class FilterAdjustments(
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val warmth: Float = 0f,
    val saturation: Float = 0f,
    val vignette: Float = 0f
) {
    val isDefault: Boolean
        get() = kotlin.math.abs(exposure) < 0.005f &&
            kotlin.math.abs(contrast) < 0.005f &&
            kotlin.math.abs(warmth) < 0.005f &&
            kotlin.math.abs(saturation) < 0.005f &&
            vignette < 0.005f
}

enum class FilenameTemplate(
    val id: String,
    val label: String,
    val previewSample: String
) {
    NUMBERED("numbered", "001_name", "001_photo_warm.jpg"),
    DATED("dated", "Date_001", "20261204_001_photo.jpg"),
    CUSTOM_PREFIX("custom_prefix", "Prefix_001", "OvaAI_001_photo.jpg");

    companion object {
        fun fromId(raw: String?): FilenameTemplate =
            entries.firstOrNull { it.id == raw } ?: NUMBERED
    }
}

enum class MediaType {
    PHOTO,
    VIDEO
}

data class EditedPhotoResult(
    val file: File,
    val fileName: String,
    val mimeType: String,
    val cacheBust: Long,
    val mediaType: MediaType = MediaType.PHOTO
) {
    val isVideo: Boolean get() = mediaType == MediaType.VIDEO
}

data class BatchPhoto(
    val id: String,
    val sourceUri: Uri,
    val displayName: String,
    val mimeType: String,
    val mediaType: MediaType = MediaType.PHOTO,
    val durationMs: Long? = null,
    val editedResult: EditedPhotoResult? = null,
    val errorMessage: String? = null
) {
    val isVideo: Boolean get() = mediaType == MediaType.VIDEO
}

fun formatMediaDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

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
    val selectedPreviewPhotoId: String? = null,
    val activeFilter: FilterPreset = FilterPreset.Warm,
    val strength: Float = 0.72f,
    val adjustments: FilterAdjustments = FilterAdjustments(),
    val fullResolution: Boolean = false,
    val muteVideoAudio: Boolean = false,
    val filenameTemplate: FilenameTemplate = FilenameTemplate.NUMBERED,
    val customPrefix: String = "OvaAI",
    val watermarkEnabled: Boolean = false,
    val watermarkText: String = "© silabs.com.ng",
    val isBusy: Boolean = false,
    val progress: ProgressState = ProgressState(),
    val toastMessage: String? = null
) {
    val totalCount: Int get() = photos.size
    val photoCount: Int get() = photos.count { !it.isVideo }
    val videoCount: Int get() = photos.count { it.isVideo }
    val hasVideos: Boolean get() = videoCount > 0
    val readyCount: Int get() = photos.count { it.editedResult != null }
    val allReady: Boolean get() = totalCount > 0 && readyCount == totalCount
    val activePreviewPhoto: BatchPhoto?
        get() = photos.firstOrNull { it.id == selectedPreviewPhotoId } ?: photos.firstOrNull()
}
