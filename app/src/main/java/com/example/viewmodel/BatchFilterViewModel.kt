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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    private val _scrollToProgressEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val scrollToProgressEvents: SharedFlow<Unit> = _scrollToProgressEvents.asSharedFlow()

    private val _scrollToExportEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val scrollToExportEvents: SharedFlow<Unit> = _scrollToExportEvents.asSharedFlow()

    private var toastJob: Job? = null
    private var activeWorkJob: Job? = null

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
        val targetFile = _uiState.value.photos.find { it.id == photoId }?.editedResult?.file
        _uiState.update { state ->
            state.copy(photos = state.photos.filterNot { it.id == photoId })
        }
        if (targetFile != null) {
            viewModelScope.launch(Dispatchers.IO) {
                targetFile.delete()
            }
        }
    }

    fun clearBatch() {
        if (_uiState.value.isBusy || _uiState.value.photos.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                photos = emptyList(),
                progress = ProgressState(visible = false)
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            deleteSessionFiles()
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

    fun toggleFullResolution(enabled: Boolean) {
        if (_uiState.value.isBusy || _uiState.value.fullResolution == enabled) return
        if (_uiState.value.photos.any { it.editedResult != null || it.errorMessage != null }) {
            clearAllEditedResults()
        }
        _uiState.update { it.copy(fullResolution = enabled) }
    }

    fun cancelActiveWork() {
        val job = activeWorkJob ?: return
        if (job.isActive) {
            job.cancel(CancellationException("Cancelled by user"))
        }
    }

    fun applyBatch() {
        val snapshot = _uiState.value
        if (snapshot.isBusy || snapshot.photos.isEmpty()) return

        clearAllEditedResults()
        val total = snapshot.photos.size
        val filter = snapshot.activeFilter
        val strength = snapshot.strength
        val fullResolution = snapshot.fullResolution

        activeWorkJob?.cancel()
        activeWorkJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progress = ProgressState(
                        visible = true,
                        title = "Applying ${filter.label} (1 / $total)",
                        done = 0,
                        total = total,
                        detail = if (fullResolution) {
                            "Full-resolution mode · processing one photo at a time."
                        } else {
                            "Fast high-res mode (up to 2560px) · processing locally."
                        },
                        cancellable = true
                    )
                )
            }
            _scrollToProgressEvents.tryEmit(Unit)

            var completed = 0
            var skipped = 0

            try {
                withContext(Dispatchers.IO) {
                    if (!sessionCacheDir.exists()) sessionCacheDir.mkdirs()
                }

                val currentPhotos = _uiState.value.photos.toMutableList()
                for (index in currentPhotos.indices) {
                    ensureActive()
                    val photo = currentPhotos[index]
                    _uiState.update { state ->
                        state.copy(
                            progress = state.progress.copy(
                                visible = true,
                                title = "Applying ${filter.label} (${index + 1} / $total)",
                                cancellable = true
                            )
                        )
                    }

                    val updatedPhoto = try {
                        val result = filterEngine.processPhoto(
                            photo = photo,
                            index = index,
                            filter = filter,
                            strength = strength,
                            fullResolution = fullResolution,
                            outputDir = sessionCacheDir
                        )
                        completed++
                        photo.copy(editedResult = result, errorMessage = null)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        skipped++
                        photo.copy(
                            editedResult = null,
                            errorMessage = t.message ?: "Could not process this image"
                        )
                    }

                    ensureActive()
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
                                title = "Applying ${filter.label} (${index + 1} / $total)",
                                done = index + 1,
                                total = total,
                                detail = detailText,
                                cancellable = true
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
                        isBusy = false,
                        progress = state.progress.copy(
                            visible = true,
                            title = "Batch processing complete",
                            detail = summaryDetail,
                            cancellable = false
                        )
                    )
                }
                if (completed > 0) {
                    showToast("$completed edited photo(s) ready for export.")
                    _scrollToExportEvents.tryEmit(Unit)
                } else {
                    showToast("No photos could be processed.")
                }
            } catch (_: CancellationException) {
                _uiState.update { state ->
                    state.copy(
                        isBusy = false,
                        progress = state.progress.copy(
                            visible = true,
                            title = "Processing cancelled",
                            detail = "$completed photo(s) completed before cancellation.",
                            cancellable = false
                        )
                    )
                }
                showToast("Processing cancelled.")
            } catch (t: Throwable) {
                _uiState.update { state ->
                    state.copy(
                        isBusy = false,
                        progress = state.progress.copy(cancellable = false)
                    )
                }
                showToast("Processing stopped: ${t.message ?: "Unexpected error"}")
            } finally {
                _uiState.update { state ->
                    state.copy(
                        isBusy = false,
                        progress = state.progress.copy(cancellable = false)
                    )
                }
            }
        }
    }

    fun saveToGallery() {
        val state = _uiState.value
        val readyResults = state.photos.mapNotNull { it.editedResult }
        if (state.isBusy || readyResults.isEmpty()) return

        activeWorkJob?.cancel()
        activeWorkJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progress = ProgressState(
                        visible = true,
                        title = "Saving to Gallery",
                        done = 0,
                        total = readyResults.size,
                        detail = "Saving edited copies to the BatchFilter Studio album.",
                        cancellable = true
                    )
                )
            }
            _scrollToProgressEvents.tryEmit(Unit)

            try {
                val summary = exportManager.saveToGallery(readyResults) { done, saved, failed ->
                    ensureActive()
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
                                detail = detail,
                                cancellable = true
                            )
                        )
                    }
                }
                if (summary.failed > 0) {
                    showToast("${summary.saved} saved; ${summary.failed} could not be saved.")
                } else {
                    showToast("${summary.saved} photo(s) saved to your Gallery.")
                }
            } catch (_: CancellationException) {
                _uiState.update { s ->
                    s.copy(
                        progress = s.progress.copy(
                            title = "Gallery export cancelled",
                            cancellable = false
                        )
                    )
                }
                showToast("Gallery save cancelled.")
            } catch (t: Throwable) {
                showToast("Gallery save failed: ${t.message ?: "Check photo access."}")
            } finally {
                _uiState.update { s ->
                    s.copy(
                        isBusy = false,
                        progress = s.progress.copy(cancellable = false)
                    )
                }
            }
        }
    }

    fun exportZip() {
        val state = _uiState.value
        val readyResults = state.photos.mapNotNull { it.editedResult }
        if (state.isBusy || readyResults.isEmpty()) return

        activeWorkJob?.cancel()
        activeWorkJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progress = ProgressState(
                        visible = true,
                        title = "Creating your ZIP",
                        done = 0,
                        total = readyResults.size,
                        detail = "Collecting the finished photos into one archive.",
                        cancellable = true
                    )
                )
            }
            _scrollToProgressEvents.tryEmit(Unit)

            try {
                val zipUri = exportManager.createZipShareUri(
                    results = readyResults,
                    outputDir = sessionCacheDir
                ) { done, total ->
                    ensureActive()
                    _uiState.update { s ->
                        s.copy(
                            progress = s.progress.copy(
                                visible = true,
                                title = "Creating your ZIP",
                                done = done,
                                total = total,
                                detail = "Added $done of $total photos.",
                                cancellable = true
                            )
                        )
                    }
                }
                _shareZipEvents.tryEmit(zipUri)
                showToast("ZIP archive is ready to share.")
            } catch (_: CancellationException) {
                _uiState.update { s ->
                    s.copy(
                        progress = s.progress.copy(
                            title = "ZIP export cancelled",
                            cancellable = false
                        )
                    )
                }
                showToast("ZIP export cancelled.")
            } catch (t: Throwable) {
                showToast("ZIP export failed: ${t.message ?: "Unexpected error"}")
            } finally {
                _uiState.update { s ->
                    s.copy(
                        isBusy = false,
                        progress = s.progress.copy(cancellable = false)
                    )
                }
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
        val filesToDelete = _uiState.value.photos.mapNotNull { it.editedResult?.file }
        _uiState.update { state ->
            state.copy(
                photos = state.photos.map { it.copy(editedResult = null, errorMessage = null) }
            )
        }
        if (filesToDelete.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                filesToDelete.forEach { it.delete() }
            }
        }
    }

    private fun deleteSessionFiles() {
        if (sessionCacheDir.exists()) {
            sessionCacheDir.deleteRecursively()
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeWorkJob?.cancel()
        deleteSessionFiles()
    }
}
