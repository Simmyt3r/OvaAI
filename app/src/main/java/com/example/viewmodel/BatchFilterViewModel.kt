package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.billing.ActivePlayPurchase
import com.example.billing.PlayBillingManager
import com.example.billing.PlayPurchaseEvent
import com.example.data.StudioRepository
import com.example.model.BatchHistoryEntry
import com.example.model.BatchPhoto
import com.example.model.BatchUiState
import com.example.model.BillingCycle
import com.example.model.FilenameTemplate
import com.example.model.FilterAdjustments
import com.example.model.FilterPreset
import com.example.model.MediaType
import com.example.model.PaymentReceipt
import com.example.model.PlayBillingCheckoutState
import com.example.model.PlayBillingConnectionStatus
import com.example.model.PlayBillingOffer
import com.example.model.ProgressState
import com.example.model.ReferralClaim
import com.example.model.SavedFilterPreset
import com.example.model.StudioGlobalConfig
import com.example.model.SubscriptionTier
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.processing.BatchExportManager
import com.example.processing.PhotoFilterEngine
import com.example.processing.VideoFilterEngine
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
    private val videoEngine: VideoFilterEngine,
    private val exportManager: BatchExportManager,
    private val repository: StudioRepository,
    private val billingManager: PlayBillingManager,
    cacheRootDir: File,
    private val currentUserId: String,
    private val userEmail: String
) : ViewModel() {

    private val sessionCacheDir = File(
        cacheRootDir,
        "batch-filter-studio/user-${currentUserId.take(12)}-${System.currentTimeMillis()}"
    )

    val isUsingBackendVerifier: Boolean
        get() = billingManager.isUsingBackendVerifier

    val billingConnectionStatus: StateFlow<PlayBillingConnectionStatus> = billingManager.connectionStatus
    val billingOffers: StateFlow<Map<Pair<SubscriptionTier, BillingCycle>, PlayBillingOffer>> = billingManager.offers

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

    val paymentsState: StateFlow<UiState<List<PaymentReceipt>>> = repository.observePayments(currentUserId)
        .map<List<PaymentReceipt>, UiState<List<PaymentReceipt>>> { UiState.Success(it) }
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

    private val _isRestoringPurchases = MutableStateFlow(false)
    val isRestoringPurchases: StateFlow<Boolean> = _isRestoringPurchases.asStateFlow()

    private var lifetimeSyncAttempted = false
    private var referralQualifyAttempted = false
    private var pendingUserRestoreToast = false

    private val _billingCheckoutState = MutableStateFlow<PlayBillingCheckoutState>(PlayBillingCheckoutState.Idle)
    val billingCheckoutState: StateFlow<PlayBillingCheckoutState> = _billingCheckoutState.asStateFlow()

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
                .map { state ->
                    state.activePreviewPhoto?.let { photo ->
                        Triple(photo.id, photo.sourceUri, photo.isVideo)
                    }
                }
                .distinctUntilChanged()
                .collect { target ->
                    val decoded = if (target != null && !target.third) {
                        filterEngine.decodePreviewBitmap(target.second)
                    } else {
                        null
                    }
                    val previous = _previewBitmap.value
                    _previewBitmap.value = decoded
                    if (previous != null && previous !== decoded && !previous.isRecycled) {
                        previous.recycle()
                    }
                }
        }

        billingManager.connectAndRefresh()

        viewModelScope.launch {
            billingManager.events.collect { event ->
                handlePlayPurchaseEvent(event)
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
            var addedPhotos = 0
            var addedVideos = 0
            var rejectedCount = 0
            val additions = mutableListOf<BatchPhoto>()

            for (uri in uris) {
                val (name, mime) = filterEngine.inspectPhotoMetadata(uri)
                val lowerName = name.lowercase()
                val looksLikeVideo = mime.startsWith("video/") ||
                    lowerName.endsWith(".mp4") ||
                    lowerName.endsWith(".mov") ||
                    lowerName.endsWith(".mkv") ||
                    lowerName.endsWith(".webm") ||
                    lowerName.endsWith(".3gp")
                when {
                    looksLikeVideo -> {
                        val durationMs = videoEngine.extractDurationMs(uri)
                        additions.add(
                            BatchPhoto(
                                id = UUID.randomUUID().toString(),
                                sourceUri = uri,
                                displayName = name,
                                mimeType = if (mime.startsWith("video/")) mime else "video/mp4",
                                mediaType = MediaType.VIDEO,
                                durationMs = durationMs
                            )
                        )
                        addedVideos++
                    }
                    mime.startsWith("image/") || mime == "application/octet-stream" -> {
                        additions.add(
                            BatchPhoto(
                                id = UUID.randomUUID().toString(),
                                sourceUri = uri,
                                displayName = name,
                                mimeType = if (mime.startsWith("image/")) mime else "image/jpeg",
                                mediaType = MediaType.PHOTO
                            )
                        )
                        addedPhotos++
                    }
                    else -> {
                        rejectedCount++
                    }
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
                val toast = when {
                    addedPhotos > 0 && addedVideos > 0 ->
                        "$addedPhotos photo(s) & $addedVideos video(s) added."
                    addedVideos == 1 -> "1 video added."
                    addedVideos > 1 -> "$addedVideos videos added."
                    addedPhotos == 1 -> "1 photo added."
                    else -> "$addedPhotos photos added."
                }
                showToast(toast)
            }
            if (rejectedCount > 0) {
                showToast("Some selected files were not recognized as photos or videos.")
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

    fun toggleMuteVideoAudio(muted: Boolean) {
        if (_uiState.value.isBusy || _uiState.value.muteVideoAudio == muted) return
        if (_uiState.value.photos.any { it.isVideo && (it.editedResult != null || it.errorMessage != null) }) {
            clearAllEditedResults()
        }
        _uiState.update { it.copy(muteVideoAudio = muted) }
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
            append("• Batch: ${entry.photoCount} item(s) · ")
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
            val subscriptionsOpen = globalConfigState.value.subscriptionsEnabled
            val msg = if (subscriptionsOpen) {
                if (remaining == 0) {
                    "Weekly limit reached on $tierName plan. Upgrade to process more items."
                } else {
                    "$remaining item(s) left this week on $tierName. Upgrade or select fewer items."
                }
            } else {
                val resetDays = account.daysUntilReset()
                if (remaining == 0) {
                    if (resetDays <= 1) {
                        "Weekly $tierName limit reached. Your allowance resets within 1 day."
                    } else {
                        "Weekly $tierName limit reached. Resets in $resetDays days."
                    }
                } else {
                    "$remaining item(s) left this week on $tierName. Select fewer items."
                }
            }
            showToast(msg)
            if (subscriptionsOpen) {
                _upgradePromptEvents.tryEmit(msg)
            }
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

        val muteVideoAudio = snapshot.muteVideoAudio
        val hasVideos = snapshot.hasVideos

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
                        detail = when {
                            hasVideos && fullResolution -> "Full-res photos & MP4 videos · processing locally."
                            hasVideos -> "Processing photos & videos locally (1 video = 1 weekly item)."
                            fullResolution -> "Full-resolution mode · processing one photo at a time."
                            else -> "Fast high-res mode (up to 2560px) · processing locally."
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
                                title = if (photo.isVideo) {
                                    "Encoding video (${index + 1} / $total)"
                                } else {
                                    "Applying ${filter.label} (${index + 1} / $total)"
                                },
                                detail = if (photo.isVideo) {
                                    if (muteVideoAudio) "Applying ${filter.label} (muted)…" else "Applying ${filter.label}…"
                                } else {
                                    state.progress.detail
                                },
                                cancellable = true
                            )
                        )
                    }

                    val updatedPhoto = try {
                        val result = if (photo.isVideo) {
                            videoEngine.processVideo(
                                video = photo,
                                index = index,
                                filter = filter,
                                strength = strength,
                                adjustments = adjustments,
                                filenameTemplate = template,
                                customPrefix = customPrefix,
                                muteAudio = muteVideoAudio,
                                outputDir = sessionCacheDir,
                                onProgressPercent = { pct ->
                                    _uiState.update { s ->
                                        s.copy(
                                            progress = s.progress.copy(
                                                title = "Encoding video (${index + 1} / $total) · $pct%",
                                                detail = if (muteVideoAudio) {
                                                    "Applying ${filter.label} · audio muted"
                                                } else {
                                                    "Applying ${filter.label} · keeping audio"
                                                }
                                            )
                                        )
                                    }
                                }
                            )
                        } else {
                            filterEngine.processPhoto(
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
                        }
                        completed++
                        photo.copy(editedResult = result, errorMessage = null)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        skipped++
                        photo.copy(
                            editedResult = null,
                            errorMessage = t.message ?: if (photo.isVideo) {
                                "Could not process this video"
                            } else {
                                "Could not process this image"
                            }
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
                        readyResults.firstOrNull()?.let { firstResult ->
                            exportManager.saveHistoryThumbnail(
                                sourceFile = firstResult.file,
                                historyId = historyId,
                                isVideo = firstResult.isVideo
                            )
                        }
                    }.onFailure { err ->
                        Log.w(TAG, "Failed to record batch history", err)
                    }
                }

                val summaryDetail = buildString {
                    append("$completed item(s) ready")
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
                    showToast("$completed edited item(s) ready for export.")
                    _scrollToExportEvents.tryEmit(Unit)
                } else {
                    showToast("No items could be processed.")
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
                        readyResults.firstOrNull()?.let { firstResult ->
                            exportManager.saveHistoryThumbnail(
                                sourceFile = firstResult.file,
                                historyId = historyId,
                                isVideo = firstResult.isVideo
                            )
                        }
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        isBusy = false,
                        progress = state.progress.copy(
                            visible = true,
                            title = "Processing cancelled",
                            detail = "$completed item(s) completed before cancellation.",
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
                    showToast("${summary.saved} item(s) saved to your Gallery.")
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
                        detail = "Collecting the finished photos & videos into one archive.",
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
                                detail = "Added $done of $total items.",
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

    fun selectSubscriptionPlan(
        activity: Activity?,
        tier: SubscriptionTier,
        cycle: BillingCycle
    ) {
        if (tier == SubscriptionTier.FREE) {
            viewModelScope.launch {
                val result = repository.switchToFreeTier(currentUserId, cycle)
                result.onSuccess {
                    showToast("Switched to Free plan. Manage any active Google Play renewal in Play Subscriptions.")
                }.onFailure { err ->
                    showToast("Could not update plan: ${err.localizedMessage ?: "Try again."}")
                }
            }
            return
        }

        if (!globalConfigState.value.subscriptionsEnabled) {
            showToast("Subscriptions are currently turned off. All accounts start on the Free plan.")
            return
        }

        val hostActivity = activity
        if (hostActivity == null) {
            showToast("Unable to launch Google Play purchase from this screen.")
            return
        }

        val currentState = _billingCheckoutState.value
        if (currentState is PlayBillingCheckoutState.Launching ||
            currentState is PlayBillingCheckoutState.Verifying
        ) {
            return
        }

        viewModelScope.launch {
            _billingCheckoutState.value = PlayBillingCheckoutState.Launching(tier, cycle)
            val launchResult = billingManager.launchSubscriptionPurchase(
                activity = hostActivity,
                tier = tier,
                cycle = cycle,
                firebaseUid = currentUserId
            )
            launchResult.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not open Google Play Billing."
                _billingCheckoutState.value = PlayBillingCheckoutState.Failed(
                    tier = tier,
                    cycle = cycle,
                    message = msg,
                    productsNotConfigured = msg.contains("Play Console", ignoreCase = true)
                )
            }
        }
    }

    fun restoreGooglePlayPurchases() {
        if (_isRestoringPurchases.value) return
        _isRestoringPurchases.value = true
        pendingUserRestoreToast = true
        viewModelScope.launch {
            billingManager.refreshActivePurchases(userInitiatedRestore = true)
            _isRestoringPurchases.value = false
        }
    }

    fun refreshBillingCatalogOnResume() {
        billingManager.connectAndRefresh()
    }

    fun manageSubscriptionInPlay(context: Context, activeTier: SubscriptionTier?) {
        runCatching {
            val intent = billingManager.buildManageSubscriptionIntent(activeTier)
            context.startActivity(intent)
        }.onFailure {
            showToast("Open the Google Play Store app -> Payments & subscriptions -> Subscriptions to manage your plan.")
        }
    }

    fun dismissBillingCheckout() {
        _billingCheckoutState.value = PlayBillingCheckoutState.Idle
    }

    private suspend fun handlePlayPurchaseEvent(event: PlayPurchaseEvent) {
        when (event) {
            is PlayPurchaseEvent.VerifiedPurchase -> {
                val purchase = event.purchase
                val wasExplicitRestore = pendingUserRestoreToast
                pendingUserRestoreToast = false
                _isRestoringPurchases.value = false

                if (!event.fromRestore || wasExplicitRestore) {
                    _billingCheckoutState.value = PlayBillingCheckoutState.Verifying(
                        tier = purchase.tier,
                        cycle = purchase.cycle,
                        message = "Syncing ${purchase.tier.displayName} (${purchase.cycle.label}) with your OvaAI account…"
                    )
                }

                syncPlayPurchaseEntitlement(
                    purchase = purchase,
                    notifyUser = !event.fromRestore || wasExplicitRestore
                )
            }

            is PlayPurchaseEvent.PendingPurchase -> {
                pendingUserRestoreToast = false
                _isRestoringPurchases.value = false
                _billingCheckoutState.value = PlayBillingCheckoutState.Pending(
                    tier = event.tier,
                    cycle = event.cycle,
                    orderId = event.orderId
                )
            }

            PlayPurchaseEvent.UserCanceled -> {
                pendingUserRestoreToast = false
                _isRestoringPurchases.value = false
                _billingCheckoutState.value = PlayBillingCheckoutState.Idle
                showToast("Purchase cancelled.")
            }

            PlayPurchaseEvent.NoActiveSubscriptionsToRestore -> {
                pendingUserRestoreToast = false
                _isRestoringPurchases.value = false
                showToast("No active Google Play subscriptions found for this Google account.")
            }

            is PlayPurchaseEvent.Error -> {
                val wasExplicitRestore = pendingUserRestoreToast
                pendingUserRestoreToast = false
                _isRestoringPurchases.value = false
                if (event.tier != null && event.cycle != null) {
                    _billingCheckoutState.value = PlayBillingCheckoutState.Failed(
                        tier = event.tier,
                        cycle = event.cycle,
                        message = event.message,
                        productsNotConfigured = event.productsNotConfigured
                    )
                } else if (wasExplicitRestore || _billingCheckoutState.value !is PlayBillingCheckoutState.Idle) {
                    _billingCheckoutState.value = PlayBillingCheckoutState.Idle
                    showToast(event.message)
                }
            }
        }
    }

    private suspend fun syncPlayPurchaseEntitlement(
        purchase: ActivePlayPurchase,
        notifyUser: Boolean
    ) {
        val backendResult = billingManager.verifyWithBackendIfConfigured(purchase)
        val backendFailed = backendResult.exceptionOrNull()
        if (backendFailed != null) {
            if (notifyUser) {
                _billingCheckoutState.value = PlayBillingCheckoutState.Failed(
                    tier = purchase.tier,
                    cycle = purchase.cycle,
                    message = backendFailed.localizedMessage
                        ?: "Google Play purchase verification failed. Tap Restore purchases to retry."
                )
            }
            return
        }

        val handledByBackend = backendResult.getOrDefault(false)
        if (handledByBackend) {
            _billingCheckoutState.value = PlayBillingCheckoutState.Idle
            if (notifyUser) {
                showToast("Google Play subscription active: ${purchase.tier.displayName} (${purchase.cycle.label}).")
            }
            return
        }

        val saveResult = repository.recordPlayBillingSubscription(currentUserId, purchase)
        saveResult.onSuccess {
            _billingCheckoutState.value = PlayBillingCheckoutState.Idle
            if (notifyUser) {
                showToast("Google Play subscription active: ${purchase.tier.displayName} (${purchase.cycle.label}).")
            }
        }.onFailure { err ->
            if (notifyUser) {
                _billingCheckoutState.value = PlayBillingCheckoutState.Failed(
                    tier = purchase.tier,
                    cycle = purchase.cycle,
                    message = err.localizedMessage
                        ?: "Purchase confirmed by Google Play, but syncing your account failed. Tap Restore purchases."
                )
            }
        }
    }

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
        billingManager.destroy()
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
