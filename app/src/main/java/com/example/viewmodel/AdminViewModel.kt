package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StudioRepository
import com.example.model.AdminAuditLog
import com.example.model.AdminDashboardMetrics
import com.example.model.AdminMember
import com.example.model.BatchHistoryEntry
import com.example.model.BillingCycle
import com.example.model.PaymentReceipt
import com.example.model.StudioGlobalConfig
import com.example.model.SubscriptionTier
import com.example.model.UiState
import com.example.model.UserAccount
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdminSelectedUserDetail(
    val user: UserAccount,
    val payments: UiState<List<PaymentReceipt>> = UiState.Loading,
    val history: UiState<List<BatchHistoryEntry>> = UiState.Loading
)

class AdminViewModel(
    private val repository: StudioRepository,
    private val adminUid: String,
    private val adminEmail: String
) : ViewModel() {

    val usersState: StateFlow<UiState<List<UserAccount>>> = repository.observeAllUsersForAdmin()
        .map<List<UserAccount>, UiState<List<UserAccount>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing admin users directory", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load user directory"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val metricsState: StateFlow<AdminDashboardMetrics> = usersState
        .map { state ->
            when (state) {
                is UiState.Success -> AdminDashboardMetrics.fromUsers(state.data)
                else -> AdminDashboardMetrics()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AdminDashboardMetrics()
        )

    val adminMembersState: StateFlow<UiState<List<AdminMember>>> = repository.observeAdminMembers()
        .map<List<AdminMember>, UiState<List<AdminMember>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing admins team", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load admin team"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val auditLogsState: StateFlow<UiState<List<AdminAuditLog>>> = repository.observeAdminAuditLogs()
        .map<List<AdminAuditLog>, UiState<List<AdminAuditLog>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing admin audit logs", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load audit logs"))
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

    private val _selectedUserDetail = MutableStateFlow<AdminSelectedUserDetail?>(null)
    val selectedUserDetail: StateFlow<AdminSelectedUserDetail?> = _selectedUserDetail.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _statusFeedback = MutableStateFlow<String?>(null)
    val statusFeedback: StateFlow<String?> = _statusFeedback.asStateFlow()

    fun openUserDetail(user: UserAccount) {
        _selectedUserDetail.value = AdminSelectedUserDetail(
            user = user,
            payments = UiState.Loading,
            history = UiState.Loading
        )
        viewModelScope.launch {
            val paymentsRes = repository.loadUserPaymentsForAdmin(user.userId)
            val historyRes = repository.loadUserHistoryForAdmin(user.userId)
            val current = _selectedUserDetail.value
            if (current?.user?.userId == user.userId) {
                _selectedUserDetail.value = current.copy(
                    payments = paymentsRes.fold(
                        onSuccess = { UiState.Success(it) },
                        onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load receipts") }
                    ),
                    history = historyRes.fold(
                        onSuccess = { UiState.Success(it) },
                        onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load history") }
                    )
                )
            }
        }
    }

    fun closeUserDetail() {
        _selectedUserDetail.value = null
    }

    fun updateUserPlan(targetUser: UserAccount, tier: SubscriptionTier, cycle: BillingCycle) {
        runMutation {
            repository.adminUpdateUserPlan(adminUid, adminEmail, targetUser, tier, cycle)
                .onSuccess {
                    _statusFeedback.value = "Updated ${targetUser.displayName} to ${tier.displayName} (${cycle.label})."
                    refreshSelectedUserIfMatches(targetUser.userId) {
                        it.copy(
                            tier = tier.id,
                            billingCycle = cycle.id,
                            subscriptionStatus = "active",
                            autoRenewEnabled = true
                        )
                    }
                }
                .onFailure { err ->
                    _statusFeedback.value = err.localizedMessage ?: "Could not update plan."
                }
        }
    }

    fun resetUserQuota(targetUser: UserAccount) {
        runMutation {
            repository.adminResetUserWeeklyQuota(adminUid, adminEmail, targetUser)
                .onSuccess {
                    _statusFeedback.value = "Reset weekly quota to 0 for ${targetUser.displayName}."
                    refreshSelectedUserIfMatches(targetUser.userId) { it.copy(weeklyUsedCount = 0L) }
                }
                .onFailure { err ->
                    _statusFeedback.value = err.localizedMessage ?: "Could not reset quota."
                }
        }
    }

    fun toggleUserAutoRenewal(targetUser: UserAccount, autoRenewEnabled: Boolean) {
        runMutation {
            repository.adminToggleUserAutoRenewal(adminUid, adminEmail, targetUser, autoRenewEnabled)
                .onSuccess {
                    _statusFeedback.value = "${if (autoRenewEnabled) "Resumed" else "Paused"} renewal for ${targetUser.displayName}."
                    refreshSelectedUserIfMatches(targetUser.userId) {
                        it.copy(
                            autoRenewEnabled = autoRenewEnabled,
                            subscriptionStatus = if (autoRenewEnabled) "active" else "cancelled"
                        )
                    }
                }
                .onFailure { err ->
                    _statusFeedback.value = err.localizedMessage ?: "Could not update renewal."
                }
        }
    }

    fun setUserAccountStatus(targetUser: UserAccount, suspended: Boolean) {
        val nextStatus = if (suspended) "suspended" else "active"
        runMutation {
            repository.adminSetUserAccountStatus(adminUid, adminEmail, targetUser, nextStatus)
                .onSuccess {
                    _statusFeedback.value = if (suspended) {
                        "Suspended ${targetUser.displayName}."
                    } else {
                        "Reactivated ${targetUser.displayName}."
                    }
                    refreshSelectedUserIfMatches(targetUser.userId) { it.copy(accountStatus = nextStatus) }
                }
                .onFailure { err ->
                    _statusFeedback.value = err.localizedMessage ?: "Could not update account status."
                }
        }
    }

    fun setUserLifetimeAccess(targetUser: UserAccount, grant: Boolean) {
        runMutation {
            repository.adminSetLifetimeAccess(adminUid, adminEmail, targetUser, grant)
                .onSuccess {
                    _statusFeedback.value = if (grant) {
                        "Granted Lifetime Unlimited access to ${targetUser.displayName}."
                    } else {
                        "Revoked Lifetime access from ${targetUser.displayName}."
                    }
                    refreshSelectedUserIfMatches(targetUser.userId) {
                        it.copy(
                            lifetimeAccess = grant,
                            lifetimeSource = if (grant) "admin_grant" else null
                        )
                    }
                }
                .onFailure { err ->
                    _statusFeedback.value = err.localizedMessage ?: "Could not update Lifetime access."
                }
        }
    }

    fun grantAdminAccess(targetUid: String, targetEmail: String, targetDisplayName: String) {
        runMutation {
            repository.adminGrantAccess(
                adminUid = adminUid,
                adminEmail = adminEmail,
                targetUserId = targetUid,
                targetEmail = targetEmail,
                targetDisplayName = targetDisplayName
            ).onSuccess {
                _statusFeedback.value = "Granted admin role to $targetEmail."
            }.onFailure { err ->
                _statusFeedback.value = err.localizedMessage ?: "Could not grant admin role."
            }
        }
    }

    fun revokeAdminAccess(member: AdminMember) {
        runMutation {
            repository.adminRevokeAccess(adminUid, adminEmail, member)
                .onSuccess {
                    _statusFeedback.value = "Revoked admin role from ${member.email}."
                }
                .onFailure { err ->
                    _statusFeedback.value = err.localizedMessage ?: "Could not revoke admin role."
                }
        }
    }

    fun saveGlobalConfig(
        announcementText: String,
        maintenanceMode: Boolean,
        subscriptionsEnabled: Boolean
    ) {
        runMutation {
            repository.adminSaveGlobalConfig(
                adminUid = adminUid,
                adminEmail = adminEmail,
                announcementText = announcementText,
                maintenanceMode = maintenanceMode,
                subscriptionsEnabled = subscriptionsEnabled
            )
                .onSuccess {
                    val subLabel = if (subscriptionsEnabled) "ON" else "OFF (Free launch)"
                    _statusFeedback.value = "Saved studio settings · Subscriptions: $subLabel."
                }
                .onFailure { err ->
                    _statusFeedback.value = err.localizedMessage ?: "Could not save global config."
                }
        }
    }

    fun mergeDuplicateAccounts(primaryUser: UserAccount, duplicateUsers: List<UserAccount>) {
        runMutation {
            repository.adminMergeDuplicateAccounts(
                adminUid = adminUid,
                adminEmail = adminEmail,
                primaryUser = primaryUser,
                duplicateUsers = duplicateUsers
            )
                .onSuccess { mergedCount ->
                    _statusFeedback.value = "Merged $mergedCount duplicate account(s) into ${primaryUser.displayName}."
                    closeUserDetail()
                }
                .onFailure { err ->
                    _statusFeedback.value = err.localizedMessage ?: "Could not merge duplicate accounts."
                }
        }
    }

    fun clearFeedback() {
        _statusFeedback.value = null
    }

    private fun refreshSelectedUserIfMatches(uid: String, transform: (UserAccount) -> UserAccount) {
        val current = _selectedUserDetail.value ?: return
        if (current.user.userId == uid) {
            _selectedUserDetail.value = current.copy(user = transform(current.user))
        }
    }

    private fun runMutation(block: suspend () -> Unit) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            try {
                block()
            } finally {
                _isMutating.value = false
            }
        }
    }

    private companion object {
        const val TAG = "AdminViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
