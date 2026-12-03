package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.BatchPhoto
import com.example.model.BatchUiState
import com.example.model.FilterPreset
import com.example.model.ProgressState
import com.example.processing.BatchExportManager
import com.example.processing.PhotoFilterEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class BatchFilterViewModel(application: Application) : AndroidViewModel(application) {

    private val filterEngine = PhotoFilterEngine(application)
    private val exportManager = BatchExportManager(application)
    private val sessionCacheDir = File(
        application.cacheDir,
        "batch-filter-studio/session-${System.currentTimeMillis()}"
    )

    private val _uiState = MutableStateFlow(BatchUiState())
    val uiState: StateFlow<BatchUiState> = _uiState.asStateFlow()

    private val _shareZipEvents = MutableSharedFlow<Uri>(extraBufferCapacity = 1)
    val shareZipEvents: SharedFlow<Uri> = _shareZipEvents.asSharedFlow()

    private var toastJob: Job? = null

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty() || _uiState.value.isBusy) return
        viewModelScope.launch {
            var addedCount = 0
            var rejectedCount = 0
            val additions = mutableListOf<BatchPhoto>()

            for (uri in uris) {
                val (name, mime) = filterEngine.inspectPhotoMetadata(uri)
                if (mime.startsWith("image/") || mime == "application/octet-stream") {
                    additions.add(
                        BatchPhoto(
                            id = UUID.randomUUID().toString(),
                            sourceUri = uri,
                            displayName = name,
                            mimeType = if (mime.startsWith("image/")) mime else "image/jpeg"
                        )
                    )
                    addedCount++
                } else {
                    rejectedCount++
                }
            }

            if (additions.isNotEmpty()) {
                _uiState.update { state ->
                    state.copy(photos = state.photos + additions)
                }
                showToast(
                    if (addedCount == 1) "1 photo added." else "$addedCount photos added."
                )
            }
            if (rejectedCount > 0) {
                showToast("Some selected files were not recognized as images.")
            }
        }
    }

    fun removePhoto(photoId: String) {
        if (_uiState.value.isBusy) return
        _uiState.update { state ->
            val target = state.photos.find { it.id == photoId }
            target?.editedResult?.file?.delete()
            state.copy(photos = state.photos.filterNot { it.id == photoId })
        }
    }

    fun clearBatch() {
        if (_uiState.value.isBusy || _uiState.value.photos.isEmpty()) return
        deleteSessionFiles()
        _uiState.update { state ->
            state.copy(
                photos = emptyList(),
                progress = ProgressState(visible = false)
            )
        }
        showToast("Batch cleared.")
    }

    fun selectFilter(preset: FilterPreset) {
        if (_uiState.value.isBusy || _uiState.value.activeFilter == preset) return
        clearAllEditedResults()
        _uiState.update { it.copy(activeFilter = preset) }
    }

    fun updateStrength(strength: Float) {
        if (_uiState.value.isBusy) return
        val clamped = strength.coerceIn(0f, 1f)
        if (_uiState.value.photos.any { it.editedResult != null || it.errorMessage != null }) {
            clearAllEditedResults()
        }
        _uiState.update { it.copy(strength = clamped) }
    }

    fun applyBatch() {
        val snapshot = _uiState.value
        if (snapshot.isBusy || snapshot.photos.isEmpty()) return

        clearAllEditedResults()
        val total = snapshot.photos.size
        val filter = snapshot.activeFilter
        val strength = snapshot.strength

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyLabel = "Preparing photo batch…",
                    progress = ProgressState(
                        visible = true,
                        title = "Applying ${filter.label}",
                        done = 0,
                        total = total,
                        detail = "Working locally on your phone. Keep the app open until the batch finishes."
                    )
                )
            }

            var completed = 0
            var skipped = 0

            try {
                if (!sessionCacheDir.exists()) sessionCacheDir.mkdirs()

                val currentPhotos = _uiState.value.photos.toMutableList()
                for (index in currentPhotos.indices) {
                    val photo = currentPhotos[index]
                    _uiState.update {
                        it.copy(busyLabel = "Editing photo ${index + 1} of $total")
                    }

                    val updatedPhoto = try {
                        val result = filterEngine.processPhoto(
                            photo = photo,
                            index = index,
                            filter = filter,
                            strength = strength,
                            outputDir = sessionCacheDir
                        )
                        completed++
                        photo.copy(editedResult = result, errorMessage = null)
                    } catch (t: Throwable) {
                        skipped++
                        photo.copy(
                            editedResult = null,
                            errorMessage = t.message ?: "Could not process this image"
                        )
                    }

                    currentPhotos[index] = updatedPhoto
                    val detailText = buildString {
                        append("$completed ready")
                        if (skipped > 0) append(", $skipped skipped")
                        append(".")
                    }
                    _uiState.update { state ->
                        state.copy(
                            photos = currentPhotos.toList(),
                            progress = ProgressState(
                                visible = true,
                                title = "Applying ${filter.label}",
                                done = index + 1,
                                total = total,
                                detail = detailText
                            )
                        )
                    }
                }

                val summaryDetail = buildString {
                    append("$completed photo(s) ready")
                    if (skipped > 0) append("; $skipped could not be processed.") else append(".")
                }
                _uiState.update { state ->
                    state.copy(
                        progress = state.progress.copy(
                            visible = true,
                            title = "Batch processing complete",
                            detail = summaryDetail
                        )
                    )
                }
                showToast("$completed edited photo(s) ready for export.")
            } catch (t: Throwable) {
                showToast("Processing stopped: ${t.message ?: "Unexpected error"}")
            } finally {
                _uiState.update { it.copy(isBusy = false, busyLabel = "") }
            }
        }
    }

    fun saveToGallery() {
        val state = _uiState.value
        val readyResults = state.photos.mapNotNull { it.editedResult }
        if (state.isBusy || readyResults.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyLabel = "Preparing Gallery export…",
                    progress = ProgressState(
                        visible = true,
                        title = "Saving to Gallery",
                        done = 0,
                        total = readyResults.size,
                        detail = "Saving edited copies to the BatchFilter Studio album."
                    )
                )
            }

            try {
                val summary = exportManager.saveToGallery(readyResults) { done, saved, failed ->
                    val detail = buildString {
                        append("$saved saved")
                        if (failed > 0) append(", $failed failed")
                        append(".")
                    }
                    _uiState.update { s ->
                        s.copy(
                            progress = s.progress.copy(
                                visible = true,
                                title = "Saving to Gallery",
                                done = done,
                                total = readyResults.size,
                                detail = detail
                            )
                        )
                    }
                }
                if (summary.failed > 0) {
                    showToast("${summary.saved} saved; ${summary.failed} could not be saved.")
                } else {
                    showToast("${summary.saved} photo(s) saved to your Gallery.")
                }
            } catch (t: Throwable) {
                showToast("Gallery save failed: ${t.message ?: "Check photo access."}")
            } finally {
                _uiState.update { it.copy(isBusy = false, busyLabel = "") }
            }
        }
    }

    fun exportZip() {
        val state = _uiState.value
        val readyResults = state.photos.mapNotNull { it.editedResult }
        if (state.isBusy || readyResults.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyLabel = "Preparing ZIP archive…",
                    progress = ProgressState(
                        visible = true,
                        title = "Creating your ZIP",
                        done = 0,
                        total = readyResults.size,
                        detail = "Collecting the finished photos into one archive."
                    )
                )
            }

            try {
                val zipUri = exportManager.createZipShareUri(
                    results = readyResults,
                    outputDir = sessionCacheDir
                ) { done, total ->
                    _uiState.update { s ->
                        s.copy(
                            progress = s.progress.copy(
                                visible = true,
                                title = "Creating your ZIP",
                                done = done,
                                total = total,
                                detail = "Added $done of $total photos."
                            )
                        )
                    }
                }
                _shareZipEvents.tryEmit(zipUri)
                showToast("ZIP archive is ready to share.")
            } catch (t: Throwable) {
                showToast("ZIP export failed: ${t.message ?: "Unexpected error"}")
            } finally {
                _uiState.update { it.copy(isBusy = false, busyLabel = "") }
            }
        }
    }

    fun dismissToast() {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(3000)
            _uiState.update { current ->
                if (current.toastMessage == message) current.copy(toastMessage = null) else current
            }
        }
    }

    private fun clearAllEditedResults() {
        _uiState.update { state ->
            state.photos.forEach { it.editedResult?.file?.delete() }
            state.copy(
                photos = state.photos.map { it.copy(editedResult = null, errorMessage = null) }
            )
        }
    }

    private fun deleteSessionFiles() {
        if (sessionCacheDir.exists()) {
            sessionCacheDir.deleteRecursively()
        }
    }

    override fun onCleared() {
        super.onCleared()
        deleteSessionFiles()
    }
}
