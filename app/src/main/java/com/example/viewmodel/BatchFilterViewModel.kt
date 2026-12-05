package com.example.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StudioRepository
import com.example.model.BatchHistoryEntry
import com.example.model.BatchPhoto
import com.example.model.BatchUiState
import com.example.model.BillingCycle
import com.example.model.FilenameTemplate
import com.example.model.FilterAdjustments
import com.example.model.FilterPreset
import com.example.model.PaystackCheckoutState
import com.example.model.PaystackPaymentReceipt
import com.example.model.ProgressState
import com.example.model.ReferralClaim
import com.example.model.SavedFilterPreset
import com.example.model.StudioGlobalConfig
import com.example.model.SubscriptionTier
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.paystack.PaystackRepository
import com.example.processing.BatchExportManager
import com.example.processing.PhotoFilterEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

class BatchFilterViewModel(
    private val filterEngine: PhotoFilterEngine,
    private val exportManager: BatchExportManager,
    private val repository: StudioRepository,
    private val paystackRepository: PaystackRepository,
    cacheRootDir: File,
    private val currentUserId: String,
    private val userEmail: String
) : ViewModel() {

    private val sessionCacheDir = File(
        cacheRootDir,
        "batch-filter-studio/user-${currentUserId.take(12)}-${System.currentTimeMillis()}"
    )

    val isPaystackConfigured: Boolean
        get() = paystackRepository.isConfigured()

    val isUsingBackendProxy: Boolean
        get() = paystackRepository.isUsingBackendProxy

    private val _uiState = MutableStateFlow(BatchUiState())
    val uiState: StateFlow<BatchUiState> = _uiState.asStateFlow()

    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

    val accountState: StateFlow<UiState<UserAccount>> = repository.observeUserAccount(currentUserId)
        .map<UserAccount?, UiState<UserAccount>> { account ->
            if (account != null) UiState.Success(account) else UiState.Loading
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing account", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load account"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val historyState: StateFlow<UiState<List<BatchHistoryEntry>>> = repository.observeHistory(currentUserId)
        .map<List<BatchHistoryEntry>, UiState<List<BatchHistoryEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing history", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val savedPresetsState: StateFlow<UiState<List<SavedFilterPreset>>> = repository.observeSavedPresets(currentUserId)
        .map<List<SavedFilterPreset>, UiState<List<SavedFilterPreset>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing saved presets", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load saved looks"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val paymentsState: StateFlow<UiState<List<PaystackPaymentReceipt>>> = repository.observePayments(currentUserId)
        .map<List<PaystackPaymentReceipt>, UiState<List<PaystackPaymentReceipt>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing payments", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load payments"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val globalConfigState: StateFlow<StudioGlobalConfig> = repository.observeGlobalConfig()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = StudioGlobalConfig()
        )

    val referralsState: StateFlow<UiState<List<ReferralClaim>>> = repository.observeMyReferrals(currentUserId)
        .map<List<ReferralClaim>, UiState<List<ReferralClaim>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing referrals", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load referrals"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _isClaimingReferral = MutableStateFlow(false)
    val isClaimingReferral: StateFlow<Boolean> = _isClaimingReferral.asStateFlow()

    private var lifetimeSyncAttempted = false
    private var referralQualifyAttempted = false

    private val _paystackCheckoutState = MutableStateFlow<PaystackCheckoutState>(PaystackCheckoutState.Idle)
    val paystackCheckoutState: StateFlow<PaystackCheckoutState> = _paystackCheckoutState.asStateFlow()

    private val _shareZipEvents = MutableSharedFlow<Uri>(extraBufferCapacity = 1)
    val shareZipEvents: SharedFlow<Uri> = _shareZipEvents.asSharedFlow()

    private val _shareRecipeEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val shareRecipeEvents: SharedFlow<String> = _shareRecipeEvents.asSharedFlow()

    private val _scrollToProgressEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val scrollToProgressEvents: SharedFlow<Unit> = _scrollToProgressEvents.asSharedFlow()

    private val _scrollToExportEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val scrollToExportEvents: SharedFlow<Unit> = _scrollToExportEvents.asSharedFlow()

    private val _upgradePromptEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val upgradePromptEvents: SharedFlow<String> = _upgradePromptEvents.asSharedFlow()

    private var toastJob: Job? = null
    private var activeWorkJob: Job? = null
    private var lastRecordedHistoryId: String? = null

    init {
        viewModelScope.launch {
            _uiState
                .map { it.activePreviewPhoto?.let { photo -> photo.id to photo.sourceUri } }
                .distinctUntilChanged()
                .collect { pair ->
                    val decoded = pair?.let { (_, uri) ->
                        filterEngine.decodePreviewBitmap(uri)
                    }
                    val previous = _previewBitmap.value
                    _previewBitmap.value = decoded
                    if (previous != null && previous !== decoded && !previous.isRecycled) {
                        previous.recycle()
                    }
                }
        }

        viewModelScope.launch {
            accountState.collect { state ->
                val account = (state as? UiState.Success)?.data ?: return@collect
                if (!referralQualifyAttempted &&
                    account.isPaidPlan &&
                    account.subscriptionStatus == "active" &&
                    !account.referredByUid.isNullOrBlank() &&
                    !account.referralQualified &&
                    !account.isSuspended
                ) {
                    referralQualifyAttempted = true
                    repository.qualifyPendingReferralIfSubscribed(currentUserId, account)
                        .onFailure { referralQualifyAttempted = false }
                }
                if (!lifetimeSyncAttempted &&
                    account.referralCount >= UserAccount.LIFETIME_REFERRAL_GOAL &&
                    !account.lifetimeAccess &&
                    !account.isSuspended
                ) {
                    lifetimeSyncAttempted = true
                    repository.syncReferralLifetimeUnlock(currentUserId)
                        .onSuccess { showToast("100 subscribed referrals reached! Lifetime Unlimited Access unlocked!") }
                        .onFailure { lifetimeSyncAttempted = false }
                }
            }
        }
    }

    fun historyThumbnailFile(historyId: String): File = exportManager.historyThumbnailFile(historyId)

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
                    val updatedPhotos = state.photos + additions
                    val nextPreviewId = state.selectedPreviewPhotoId
                        ?.takeIf { id -> updatedPhotos.any { it.id == id } }
                        ?: updatedPhotos.firstOrNull()?.id
                    state.copy(
                        photos = updatedPhotos,
                        selectedPreviewPhotoId = nextPreviewId
                    )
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

    fun selectPreviewPhoto(photoId: String) {
        if (_uiState.value.selectedPreviewPhotoId == photoId) return
        _uiState.update { it.copy(selectedPreviewPhotoId = photoId) }
    }

    fun removePhoto(photoId: String) {
        if (_uiState.value.isBusy) return
        val targetFile = _uiState.value.photos.find { it.id == photoId }?.editedResult?.file
        _uiState.update { state ->
            val remaining = state.photos.filterNot { it.id == photoId }
            val nextPreviewId = state.selectedPreviewPhotoId
                ?.takeIf { id -> remaining.any { it.id == id } }
                ?: remaining.firstOrNull()?.id
            state.copy(
                photos = remaining,
                selectedPreviewPhotoId = nextPreviewId
            )
        }
        if (targetFile != null) {
            viewModelScope.launch(Dispatchers.IO) {
                targetFile.delete()
            }
        }
    }

    fun clearBatch() {
        if (_uiState.value.isBusy || _uiState.value.photos.isEmpty()) return
        lastRecordedHistoryId = null
        _uiState.update { state ->
            state.copy(
                photos = emptyList(),
                selectedPreviewPhotoId = null,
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

    fun updateAdjustments(adjustments: FilterAdjustments) {
        if (_uiState.value.isBusy) return
        if (_uiState.value.photos.any { it.editedResult != null || it.errorMessage != null }) {
            clearAllEditedResults()
        }
        _uiState.update { it.copy(adjustments = adjustments) }
    }

    fun resetAdjustments() {
        updateAdjustments(FilterAdjustments())
        showToast("Fine-tune sliders reset.")
    }

    fun updateFilenameTemplate(template: FilenameTemplate) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(filenameTemplate = template) }
    }

    fun updateCustomPrefix(prefix: String) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(customPrefix = prefix.take(24)) }
    }

    fun toggleWatermark(enabled: Boolean) {
        if (_uiState.value.isBusy) return
        if (_uiState.value.photos.any { it.editedResult != null || it.errorMessage != null }) {
            clearAllEditedResults()
        }
        _uiState.update { it.copy(watermarkEnabled = enabled) }
    }

    fun updateWatermarkText(text: String) {
        if (_uiState.value.isBusy) return
        if (_uiState.value.photos.any { it.editedResult != null || it.errorMessage != null }) {
            clearAllEditedResults()
        }
        _uiState.update { it.copy(watermarkText = text.take(36)) }
    }

    fun toggleFullResolution(enabled: Boolean) {
        if (_uiState.value.isBusy || _uiState.value.fullResolution == enabled) return
        if (_uiState.value.photos.any { it.editedResult != null || it.errorMessage != null }) {
            clearAllEditedResults()
        }
        _uiState.update { it.copy(fullResolution = enabled) }
    }

    fun saveCustomLook(name: String) {
        val state = _uiState.value
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            showToast("Enter a name for your look.")
            return
        }
        viewModelScope.launch {
            val result = repository.saveCustomPreset(
                userId = currentUserId,
                name = trimmed,
                filter = state.activeFilter,
                strengthPercent = (state.strength * 100f).roundToInt(),
                adjustments = state.adjustments
            )
            result.onSuccess {
                showToast("Saved \"$trimmed\" to your looks.")
            }.onFailure { err ->
                showToast("Could not save look: ${err.localizedMessage ?: "Try again."}")
            }
        }
    }

    fun applyCustomPreset(preset: SavedFilterPreset) {
        if (_uiState.value.isBusy) return
        val basePreset = FilterPreset.entries.firstOrNull { it.label == preset.filterName }
            ?: FilterPreset.Warm
        val strength = (preset.strengthPercent.toFloat() / 100f).coerceIn(0f, 1f)
        if (_uiState.value.photos.any { it.editedResult != null || it.errorMessage != null }) {
            clearAllEditedResults()
        }
        _uiState.update { state ->
            state.copy(
                activeFilter = basePreset,
                strength = strength,
                adjustments = preset.toAdjustments()
            )
        }
        showToast("Applied saved look \"${preset.name}\".")
    }

    fun deleteCustomPreset(presetId: String) {
        viewModelScope.launch {
            repository.deleteCustomPreset(currentUserId, presetId)
                .onSuccess { showToast("Saved look removed.") }
                .onFailure { err -> showToast("Remove failed: ${err.localizedMessage ?: "Try again."}") }
        }
    }

    fun applyHistoryLook(entry: BatchHistoryEntry) {
        if (_uiState.value.isBusy) return
        val preset = FilterPreset.entries.firstOrNull { it.label == entry.filterName }
            ?: FilterPreset.Warm
        val strength = (entry.strengthPercent.toFloat() / 100f).coerceIn(0f, 1f)
        if (_uiState.value.photos.any { it.editedResult != null || it.errorMessage != null }) {
            clearAllEditedResults()
        }
        _uiState.update { state ->
            state.copy(
                activeFilter = preset,
                strength = strength,
                adjustments = entry.toAdjustments(),
                filenameTemplate = FilenameTemplate.fromId(entry.filenameTemplate),
                watermarkEnabled = entry.watermarkEnabled,
                fullResolution = entry.fullResolution
            )
        }
        showToast("Loaded ${preset.label} (${entry.strengthPercent}%) look.")
    }

    fun shareHistoryRecipe(entry: BatchHistoryEntry) {
        val summary = buildString {
            append("OvaAI Look Recipe (silabs.com.ng)\n")
            append("• Look: ${entry.filterName} (${entry.strengthPercent}%)\n")
            append("• Batch: ${entry.photoCount} photo(s) · ")
            append(if (entry.fullResolution) "Full Resolution" else "Fast High-Res 2560px")
            if (entry.exposure != 0.0 || entry.contrast != 0.0 || entry.warmth != 0.0 || entry.saturation != 0.0 || entry.vignette != 0.0) {
                append("\n• Adjustments: ")
                append("Exp ${(entry.exposure * 100).roundToInt()}, ")
                append("Con ${(entry.contrast * 100).roundToInt()}, ")
                append("Warm ${(entry.warmth * 100).roundToInt()}, ")
                append("Sat ${(entry.saturation * 100).roundToInt()}, ")
                append("Vig ${(entry.vignette * 100).roundToInt()}")
            }
        }
        _shareRecipeEvents.tryEmit(summary)
    }

    fun claimReferralCode(rawCode: String) {
        if (_isClaimingReferral.value) return
        val user = Firebase.auth.currentUser
        if (user == null) {
            showToast("Sign in with Google to redeem a referral code.")
            return
        }
        viewModelScope.launch {
            _isClaimingReferral.value = true
            try {
                repository.claimReferralCode(user, rawCode)
                    .onSuccess { msg -> showToast(msg) }
                    .onFailure { err -> showToast(err.localizedMessage ?: "Could not apply referral code.") }
            } finally {
                _isClaimingReferral.value = false
            }
        }
    }

    fun showInfoMessage(message: String) {
        showToast(message)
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

        val account = (accountState.value as? UiState.Success)?.data
        if (account == null) {
            showToast("Loading your account quota. Please try again in a moment.")
            return
        }

        if (account.isSuspended) {
            showToast("Your account is currently suspended. Contact an administrator.")
            return
        }

        if (globalConfigState.value.maintenanceMode) {
            showToast("Batch processing is temporarily paused for maintenance.")
            return
        }

        val total = snapshot.photos.size
        val remaining = account.remainingWeeklyQuota()
        if (remaining != null && total > remaining) {
            val tierName = account.subscriptionTier.displayName
            val msg = if (remaining == 0) {
                "Weekly limit reached on $tierName plan. Upgrade to process more photos."
            } else {
                "$remaining photo(s) left this week on $tierName. Upgrade or select fewer photos."
            }
            showToast(msg)
            _upgradePromptEvents.tryEmit(msg)
            return
        }

        clearAllEditedResults()
        lastRecordedHistoryId = null
        val filter = snapshot.activeFilter
        val strength = snapshot.strength
        val adjustments = snapshot.adjustments
        val fullResolution = snapshot.fullResolution
        val template = snapshot.filenameTemplate
        val customPrefix = snapshot.customPrefix
        val watermarkEnabled = snapshot.watermarkEnabled
        val watermarkText = snapshot.watermarkText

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
                            adjustments = adjustments,
                            fullResolution = fullResolution,
                            filenameTemplate = template,
                            customPrefix = customPrefix,
                            watermarkEnabled = watermarkEnabled,
                            watermarkText = watermarkText,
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

                if (completed > 0) {
                    val readyResults = currentPhotos.mapNotNull { it.editedResult }
                    val readyNames = readyResults.map { it.fileName }
                    val recordResult = repository.recordBatchProcessed(
                        userId = currentUserId,
                        currentAccount = account,
                        filter = filter,
                        strengthPercent = (strength * 100f).roundToInt(),
                        adjustments = adjustments,
                        filenameTemplate = template,
                        watermarkEnabled = watermarkEnabled,
                        photoCount = completed,
                        fullResolution = fullResolution,
                        photoNames = readyNames
                    )
                    recordResult.onSuccess { historyId ->
                        lastRecordedHistoryId = historyId
                        readyResults.firstOrNull()?.file?.let { firstFile ->
                            exportManager.saveHistoryThumbnail(firstFile, historyId)
                        }
                    }.onFailure { err ->
                        Log.w(TAG, "Failed to record batch history", err)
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
                if (completed > 0) {
                    val readyResults = _uiState.value.photos.mapNotNull { it.editedResult }
                    val readyNames = readyResults.map { it.fileName }
                    repository.recordBatchProcessed(
                        userId = currentUserId,
                        currentAccount = account,
                        filter = filter,
                        strengthPercent = (strength * 100f).roundToInt(),
                        adjustments = adjustments,
                        filenameTemplate = template,
                        watermarkEnabled = watermarkEnabled,
                        photoCount = completed,
                        fullResolution = fullResolution,
                        photoNames = readyNames
                    ).onSuccess { historyId ->
                        lastRecordedHistoryId = historyId
                        readyResults.firstOrNull()?.file?.let { firstFile ->
                            exportManager.saveHistoryThumbnail(firstFile, historyId)
                        }
                    }
                }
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
                        detail = "Saving edited copies to the OvaAI album.",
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
                if (summary.saved > 0) {
                    lastRecordedHistoryId?.let { histId ->
                        repository.updateHistoryExportAction(currentUserId, histId, "gallery")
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
                lastRecordedHistoryId?.let { histId ->
                    repository.updateHistoryExportAction(currentUserId, histId, "zip")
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

    fun selectSubscriptionPlan(tier: SubscriptionTier, cycle: BillingCycle) {
        if (tier == SubscriptionTier.FREE) {
            viewModelScope.launch {
                val result = repository.switchToFreeTier(currentUserId, cycle)
                result.onSuccess {
                    showToast("Switched to Free plan.")
                }.onFailure { err ->
                    showToast("Could not update plan: ${err.localizedMessage ?: "Try again."}")
                }
            }
            return
        }

        if (_paystackCheckoutState.value !is PaystackCheckoutState.Idle &&
            _paystackCheckoutState.value !is PaystackCheckoutState.Failed
        ) {
            return
        }

        val email = (accountState.value as? UiState.Success)?.data?.email?.takeIf { it.contains("@") }
            ?: userEmail.takeIf { it.contains("@") }
        if (email == null) {
            showToast("A Google account email is required to pay with Paystack.")
            return
        }

        if (!paystackRepository.isConfigured()) {
            showToast("Configure the Paystack Cloud Function URL or add PAYSTACK_SECRET_KEY in AI Studio Secrets.")
            return
        }

        viewModelScope.launch {
            _paystackCheckoutState.value = PaystackCheckoutState.Initializing(tier, cycle)
            val initResult = paystackRepository.initializeTransaction(
                userId = currentUserId,
                email = email,
                tier = tier,
                cycle = cycle
            )
            initResult.onSuccess { checkout ->
                _paystackCheckoutState.value = PaystackCheckoutState.AwaitingCheckout(
                    tier = tier,
                    cycle = cycle,
                    reference = checkout.reference,
                    authorizationUrl = checkout.authorizationUrl,
                    amountNgn = checkout.amountNgn,
                    amountKobo = checkout.amountKobo
                )
            }.onFailure { err ->
                _paystackCheckoutState.value = PaystackCheckoutState.Idle
                showToast(err.localizedMessage ?: "Could not start Paystack checkout.")
            }
        }
    }

    fun toggleAutoRenewal(autoRenewEnabled: Boolean) {
        viewModelScope.launch {
            val proxyResult = paystackRepository.updateRenewalViaProxyIfEnabled(autoRenewEnabled)
            proxyResult.onSuccess { handledByProxy ->
                if (handledByProxy) {
                    showToast(if (autoRenewEnabled) "Auto-renewal resumed." else "Auto-renewal paused.")
                } else {
                    repository.updateAutoRenewal(currentUserId, autoRenewEnabled)
                        .onSuccess {
                            showToast(if (autoRenewEnabled) "Auto-renewal resumed." else "Auto-renewal paused.")
                        }
                        .onFailure { err ->
                            showToast("Could not update renewal: ${err.localizedMessage ?: "Try again."}")
                        }
                }
            }.onFailure { err ->
                showToast("Could not update renewal: ${err.localizedMessage ?: "Try again."}")
            }
        }
    }

    fun verifyPaystackCheckout(referenceOverride: String? = null) {
        val current = _paystackCheckoutState.value
        val (tier, cycle, reference, authorizationUrl, amountNgn, amountKobo) = when (current) {
            is PaystackCheckoutState.AwaitingCheckout -> CheckoutParams(
                current.tier,
                current.cycle,
                current.reference,
                current.authorizationUrl,
                current.amountNgn,
                current.amountKobo
            )
            is PaystackCheckoutState.Failed -> {
                val ref = current.reference
                if (ref.isNullOrBlank()) {
                    _paystackCheckoutState.value = PaystackCheckoutState.Idle
                    return
                }
                CheckoutParams(
                    current.tier,
                    current.cycle,
                    ref,
                    current.authorizationUrl,
                    current.amountNgn,
                    current.amountKobo
                )
            }
            else -> return
        }

        val cleanedOverride = referenceOverride?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanedOverride != null && cleanedOverride != reference) {
            _paystackCheckoutState.value = PaystackCheckoutState.Failed(
                tier = tier,
                cycle = cycle,
                reference = reference,
                authorizationUrl = authorizationUrl,
                amountNgn = amountNgn,
                amountKobo = amountKobo,
                message = "Payment callback reference did not match this checkout session. Tap Retry Verify to verify your session."
            )
            return
        }

        viewModelScope.launch {
            _paystackCheckoutState.value = PaystackCheckoutState.Verifying(tier, cycle, reference)
            val verifyResult = paystackRepository.verifyTransaction(
                userId = currentUserId,
                reference = reference,
                tier = tier,
                cycle = cycle,
                expectedAmountKobo = amountKobo
            )
            verifyResult.onSuccess { verified ->
                if (verified.handledByBackend) {
                    _paystackCheckoutState.value = PaystackCheckoutState.Idle
                    showToast("Payment verified! Switched to ${tier.displayName} (${cycle.label}).")
                } else {
                    val saveResult = repository.recordPaystackSubscriptionPayment(
                        userId = currentUserId,
                        tier = tier,
                        cycle = cycle,
                        reference = verified.reference,
                        amountKobo = verified.amountKobo,
                        channel = verified.channel
                    )
                    saveResult.onSuccess {
                        _paystackCheckoutState.value = PaystackCheckoutState.Idle
                        showToast("Payment verified! Switched to ${tier.displayName} (${cycle.label}).")
                    }.onFailure { err ->
                        _paystackCheckoutState.value = PaystackCheckoutState.Failed(
                            tier = tier,
                            cycle = cycle,
                            reference = reference,
                            authorizationUrl = authorizationUrl,
                            amountNgn = amountNgn,
                            amountKobo = amountKobo,
                            message = err.localizedMessage ?: "Payment succeeded, but saving your plan failed. Tap Retry Verify."
                        )
                    }
                }
            }.onFailure { err ->
                _paystackCheckoutState.value = PaystackCheckoutState.Failed(
                    tier = tier,
                    cycle = cycle,
                    reference = reference,
                    authorizationUrl = authorizationUrl,
                    amountNgn = amountNgn,
                    amountKobo = amountKobo,
                    message = err.localizedMessage ?: "Payment not completed yet."
                )
            }
        }
    }

    fun reopenPaystackCheckout() {
        val current = _paystackCheckoutState.value
        if (current is PaystackCheckoutState.Failed && !current.authorizationUrl.isNullOrBlank() && !current.reference.isNullOrBlank()) {
            _paystackCheckoutState.value = PaystackCheckoutState.AwaitingCheckout(
                tier = current.tier,
                cycle = current.cycle,
                reference = current.reference,
                authorizationUrl = current.authorizationUrl,
                amountNgn = current.amountNgn,
                amountKobo = current.amountKobo
            )
        }
    }

    fun dismissPaystackCheckout() {
        _paystackCheckoutState.value = PaystackCheckoutState.Idle
    }

    private data class CheckoutParams(
        val tier: SubscriptionTier,
        val cycle: BillingCycle,
        val reference: String,
        val authorizationUrl: String?,
        val amountNgn: Int,
        val amountKobo: Long
    )

    fun deleteHistoryEntry(historyId: String) {
        viewModelScope.launch {
            val result = repository.deleteHistoryEntry(currentUserId, historyId)
            result.onSuccess {
                withContext(Dispatchers.IO) {
                    exportManager.deleteHistoryThumbnail(historyId)
                }
                showToast("History entry removed.")
            }.onFailure { err ->
                showToast("Delete failed: ${err.localizedMessage ?: "Try again."}")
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
            delay(3200)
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
        _previewBitmap.value?.let { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        _previewBitmap.value = null
        deleteSessionFiles()
    }

    private companion object {
        const val TAG = "BatchFilterVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
