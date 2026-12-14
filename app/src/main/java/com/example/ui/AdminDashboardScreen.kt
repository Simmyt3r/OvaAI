package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.StudioRepository
import com.example.model.AdminAuditLog
import com.example.model.AdminDashboardMetrics
import com.example.model.AdminMember
import com.example.model.BillingCycle
import com.example.model.StudioGlobalConfig
import com.example.model.SubscriptionTier
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.theme.StudioColors
import com.example.viewmodel.AdminSelectedUserDetail
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

private enum class AdminSection(val label: String) {
    OVERVIEW("Overview"),
    USERS("Users"),
    TEAM("Team"),
    AUDIT("Audit Log")
}

private enum class UserFilterOption(val label: String) {
    ALL("All"),
    DUPLICATES("Duplicates"),
    LIFETIME("Lifetime"),
    FREE("Free"),
    PADI("Padi"),
    FAMILY("Family"),
    ROYAL("Royal"),
    SUSPENDED("Suspended")
}

@Composable
fun AdminDashboardScreen(
    currentAdminUid: String,
    usersState: UiState<List<UserAccount>>,
    metrics: AdminDashboardMetrics,
    adminMembersState: UiState<List<AdminMember>>,
    auditLogsState: UiState<List<AdminAuditLog>>,
    globalConfig: StudioGlobalConfig,
    selectedUserDetail: AdminSelectedUserDetail?,
    isMutating: Boolean,
    statusFeedback: String?,
    onClearFeedback: () -> Unit,
    onOpenUserDetail: (UserAccount) -> Unit,
    onCloseUserDetail: () -> Unit,
    onApplyUserPlan: (UserAccount, SubscriptionTier, BillingCycle) -> Unit,
    onResetUserQuota: (UserAccount) -> Unit,
    onToggleUserAutoRenewal: (UserAccount, Boolean) -> Unit,
    onSetUserSuspended: (UserAccount, Boolean) -> Unit,
    onSetUserLifetimeAccess: (UserAccount, Boolean) -> Unit,
    onMergeDuplicateAccounts: (UserAccount, List<UserAccount>) -> Unit,
    onGrantAdminAccess: (String, String, String) -> Unit,
    onRevokeAdminAccess: (AdminMember) -> Unit,
    onSaveGlobalConfig: (String, Boolean, Boolean) -> Unit
) {
    var activeSection by rememberSaveable { mutableStateOf(AdminSection.OVERVIEW) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var userFilter by rememberSaveable { mutableStateOf(UserFilterOption.ALL) }

    if (selectedUserDetail != null) {
        val allUsers = (usersState as? UiState.Success)?.data.orEmpty()
        val selectedEmail = selectedUserDetail.user.email.trim()
        val duplicatePeers = remember(selectedUserDetail.user.userId, selectedEmail, allUsers) {
            if (selectedEmail.isBlank()) {
                emptyList()
            } else {
                allUsers.filter {
                    it.userId != selectedUserDetail.user.userId &&
                        it.email.trim().equals(selectedEmail, ignoreCase = true)
                }
            }
        }
        AdminUserDetailDialog(
            detail = selectedUserDetail,
            currentAdminUid = currentAdminUid,
            duplicatePeers = duplicatePeers,
            isMutating = isMutating,
            onDismiss = onCloseUserDetail,
            onApplyPlan = onApplyUserPlan,
            onResetQuota = onResetUserQuota,
            onToggleAutoRenewal = onToggleUserAutoRenewal,
            onSetSuspended = onSetUserSuspended,
            onSetLifetimeAccess = onSetUserLifetimeAccess,
            onMergeDuplicates = { duplicates ->
                onMergeDuplicateAccounts(selectedUserDetail.user, duplicates)
            }
        )
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val horizontalPadding = if (maxWidth >= 600.dp) 28.dp else 18.dp

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 18.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "admin_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.admin_kicker),
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextKicker
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.admin_title),
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                            color = StudioColors.TextPrimary
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = StudioColors.AccentTint,
                        border = BorderStroke(1.dp, StudioColors.AccentBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = StudioColors.Accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.admin_verified_badge),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = StudioColors.Accent
                            )
                        }
                    }
                }
            }

            if (statusFeedback != null) {
                item(key = "admin_feedback_banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.AccentTint,
                        border = BorderStroke(1.dp, StudioColors.AccentActiveBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = statusFeedback,
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearFeedback) {
                                Text("Dismiss", color = StudioColors.Accent)
                            }
                        }
                    }
                }
            }

            item(key = "admin_section_tabs") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioColors.Panel,
                    border = BorderStroke(1.dp, StudioColors.BorderLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AdminSection.entries.forEach { section ->
                            val selected = section == activeSection
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) StudioColors.Accent else Color.Transparent)
                                    .clickable { activeSection = section }
                                    .padding(vertical = 10.dp, horizontal = 4.dp)
                                    .testTag("admin_section_${section.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = section.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.sp
                                    ),
                                    color = if (selected) StudioColors.AccentOn else StudioColors.TextSoft,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            when (activeSection) {
                AdminSection.OVERVIEW -> {
                    if (metrics.duplicateAccountCount > 0) {
                        item(key = "duplicate_alert_overview") {
                            DuplicateAccountsWarningBanner(
                                duplicateCount = metrics.duplicateAccountCount,
                                affectedEmails = metrics.duplicateEmails.size,
                                onReviewDuplicates = {
                                    userFilter = UserFilterOption.DUPLICATES
                                    activeSection = AdminSection.USERS
                                }
                            )
                        }
                    }
                    item(key = "kpi_grid") {
                        AdminKpiGrid(metrics = metrics)
                    }
                    item(key = "tier_breakdown") {
                        TierDistributionCard(metrics = metrics)
                    }
                    item(key = "global_controls") {
                        GlobalStudioConfigCard(
                            config = globalConfig,
                            isMutating = isMutating,
                            onSave = onSaveGlobalConfig
                        )
                    }
                }

                AdminSection.USERS -> {
                    item(key = "users_search_and_filter") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                placeholder = { Text("Search name, email, or UID") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = StudioColors.TextMuted
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear search",
                                                tint = StudioColors.TextMuted
                                            )
                                        }
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = StudioColors.Accent,
                                    unfocusedBorderColor = StudioColors.BorderLine,
                                    focusedTextColor = StudioColors.TextPrimary,
                                    unfocusedTextColor = StudioColors.TextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_user_search")
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(UserFilterOption.entries, key = { it.name }) { option ->
                                    val active = option == userFilter
                                    Surface(
                                        shape = CircleShape,
                                        color = if (active) StudioColors.AccentTint else StudioColors.CountPillBg,
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) StudioColors.AccentActiveBorder else StudioColors.BorderLine
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .clickable { userFilter = option }
                                    ) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) StudioColors.Accent else StudioColors.TextSoft,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when (usersState) {
                        is UiState.Loading -> {
                            item(key = "users_loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = StudioColors.Accent)
                                }
                            }
                        }
                        is UiState.Error -> {
                            item(key = "users_error") {
                                StudioPanelCard {
                                    Text(
                                        text = usersState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioColors.SkippedBg
                                    )
                                }
                            }
                        }
                        is UiState.Success -> {
                            val query = searchQuery.trim().lowercase()
                            val filtered = usersState.data.filter { user ->
                                val normEmail = user.email.trim().lowercase()
                                val isDup = normEmail in metrics.duplicateEmails || user.email.isBlank()
                                val matchesFilter = when (userFilter) {
                                    UserFilterOption.ALL -> true
                                    UserFilterOption.DUPLICATES -> isDup
                                    UserFilterOption.LIFETIME -> user.hasLifetimeAccess
                                    UserFilterOption.FREE -> user.subscriptionTier == SubscriptionTier.FREE
                                    UserFilterOption.PADI -> user.subscriptionTier == SubscriptionTier.PADI
                                    UserFilterOption.FAMILY -> user.subscriptionTier == SubscriptionTier.FAMILY
                                    UserFilterOption.ROYAL -> user.subscriptionTier == SubscriptionTier.ROYAL
                                    UserFilterOption.SUSPENDED -> user.isSuspended
                                }
                                val matchesSearch = query.isEmpty() ||
                                    user.displayName.lowercase().contains(query) ||
                                    user.email.lowercase().contains(query) ||
                                    user.userId.lowercase().contains(query) ||
                                    user.referralCode.lowercase().contains(query)
                                matchesFilter && matchesSearch
                            }.let { list ->
                                if (userFilter == UserFilterOption.DUPLICATES) {
                                    list.sortedBy { it.email.trim().lowercase() }
                                } else {
                                    list
                                }
                            }

                            if (filtered.isEmpty()) {
                                item(key = "users_empty") {
                                    StudioPanelCard {
                                        Text(
                                            text = if (userFilter == UserFilterOption.DUPLICATES) {
                                                "No duplicate accounts found."
                                            } else {
                                                "No accounts match the current filter."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StudioColors.TextMuted
                                        )
                                    }
                                }
                            } else {
                                items(filtered, key = { it.userId }) { user ->
                                    val isDup = user.email.trim().lowercase() in metrics.duplicateEmails
                                    UserDirectoryCard(
                                        user = user,
                                        isDuplicate = isDup,
                                        onClick = { onOpenUserDetail(user) }
                                    )
                                }
                            }
                        }
                    }
                }

                AdminSection.TEAM -> {
                    item(key = "grant_admin_card") {
                        GrantAdminCard(
                            directoryUsers = (usersState as? UiState.Success)?.data.orEmpty(),
                            existingAdmins = (adminMembersState as? UiState.Success)?.data.orEmpty(),
                            isMutating = isMutating,
                            onGrant = onGrantAdminAccess
                        )
                    }

                    item(key = "owner_admin_card") {
                        StudioPanelCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = StudioColors.Accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = StudioRepository.OWNER_ADMIN_EMAIL,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = StudioColors.TextPrimary
                                        )
                                        Text(
                                            text = "Bootstrapped Primary Owner",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StudioColors.TextMuted
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = StudioColors.AccentTint
                                ) {
                                    Text(
                                        text = "OWNER",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                        color = StudioColors.Accent,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    when (adminMembersState) {
                        is UiState.Loading -> {
                            item(key = "team_loading") {
                                CircularProgressIndicator(color = StudioColors.Accent)
                            }
                        }
                        is UiState.Error -> {
                            item(key = "team_error") {
                                StudioPanelCard {
                                    Text(
                                        text = adminMembersState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioColors.SkippedBg
                                    )
                                }
                            }
                        }
                        is UiState.Success -> {
                            val deduplicatedMembers = adminMembersState.data
                                .filterNot {
                                    it.email.trim().equals(StudioRepository.OWNER_ADMIN_EMAIL, ignoreCase = true)
                                }
                                .distinctBy { member ->
                                    member.email.trim().lowercase().ifBlank { member.userId }
                                }
                            items(deduplicatedMembers, key = { it.userId }) { member ->
                                AdminMemberCard(
                                    member = member,
                                    canRevoke = member.userId != currentAdminUid && !isMutating,
                                    onRevoke = { onRevokeAdminAccess(member) }
                                )
                            }
                        }
                    }
                }

                AdminSection.AUDIT -> {
                    when (auditLogsState) {
                        is UiState.Loading -> {
                            item(key = "audit_loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = StudioColors.Accent)
                                }
                            }
                        }
                        is UiState.Error -> {
                            item(key = "audit_error") {
                                StudioPanelCard {
                                    Text(
                                        text = auditLogsState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioColors.SkippedBg
                                    )
                                }
                            }
                        }
                        is UiState.Success -> {
                            if (auditLogsState.data.isEmpty()) {
                                item(key = "audit_empty") {
                                    StudioPanelCard {
                                        Text(
                                            text = "No administrative actions recorded yet.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StudioColors.TextMuted
                                        )
                                    }
                                }
                            } else {
                                items(auditLogsState.data, key = { it.id }) { log ->
                                    AuditLogCard(log = log)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKpiGrid(metrics: AdminDashboardMetrics) {
    val formatter = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val conversion = if (metrics.totalUsers > 0) {
        "${((metrics.paidSubscribers * 100f) / metrics.totalUsers).toInt()}% paid"
    } else {
        "0% paid"
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiStatCard(
                icon = Icons.Rounded.Group,
                label = "Total Accounts",
                value = formatter.format(metrics.totalUsers),
                caption = if (metrics.duplicateAccountCount > 0) {
                    "${metrics.uniqueUsersCount} unique · ${metrics.duplicateAccountCount} dup(s)"
                } else {
                    "${metrics.freeUsers} Free · ${metrics.lifetimeUsers} Lifetime"
                },
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                icon = Icons.Rounded.Payments,
                label = "Est. Monthly MRR",
                value = "₦${formatter.format(metrics.estimatedMrrNgn)}",
                caption = "${metrics.paidSubscribers} active paid plan(s)",
                accentHighlight = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiStatCard(
                icon = Icons.Rounded.PhotoLibrary,
                label = "Weekly Volume",
                value = formatter.format(metrics.weeklyPhotosProcessed),
                caption = "Photos processed this week",
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                icon = Icons.Rounded.AdminPanelSettings,
                label = "Attention Queue",
                value = "${metrics.renewalPausedOrPastDue + metrics.suspendedUsers}",
                caption = "${metrics.renewalPausedOrPastDue} renewal · ${metrics.suspendedUsers} suspended",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KpiStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    caption: String,
    accentHighlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (accentHighlight) StudioColors.AccentTint else StudioColors.Panel,
        border = BorderStroke(
            1.dp,
            if (accentHighlight) StudioColors.AccentActiveBorder else StudioColors.BorderLine
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = StudioColors.Accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.TextSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (accentHighlight) StudioColors.Accent else StudioColors.TextPrimary
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = StudioColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TierDistributionCard(metrics: AdminDashboardMetrics) {
    val total = metrics.totalUsers.coerceAtLeast(1)
    StudioPanelCard {
        Text(
            text = "SUBSCRIPTION MIX",
            style = MaterialTheme.typography.labelSmall,
            color = StudioColors.TextKicker
        )
        Spacer(modifier = Modifier.height(10.dp))
        TierBarRow("Lifetime Unlimited", metrics.lifetimeUsers, total, StudioColors.AccentBright)
        Spacer(modifier = Modifier.height(8.dp))
        TierBarRow("Royal (₦1,000/mo)", metrics.royalUsers, total, StudioColors.Accent)
        Spacer(modifier = Modifier.height(8.dp))
        TierBarRow("Family (₦300/mo)", metrics.familyUsers, total, StudioColors.AccentMid)
        Spacer(modifier = Modifier.height(8.dp))
        TierBarRow("Padi (₦150/mo)", metrics.padiUsers, total, Color(0xFF60B6FB))
        Spacer(modifier = Modifier.height(8.dp))
        TierBarRow("Free (₦0/mo)", metrics.freeUsers, total, StudioColors.TextMuted)
    }
}

@Composable
private fun TierBarRow(label: String, count: Int, total: Int, barColor: Color) {
    val fraction by animateFloatAsState((count.toFloat() / total.toFloat()).coerceIn(0f, 1f), label = label)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = StudioColors.TextPrimary
            )
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelMedium,
                color = barColor
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(StudioColors.ProgressTrack)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun GlobalStudioConfigCard(
    config: StudioGlobalConfig,
    isMutating: Boolean,
    onSave: (String, Boolean, Boolean) -> Unit
) {
    var bannerText by remember(config.announcementText) { mutableStateOf(config.announcementText) }
    var maintenanceMode by remember(config.maintenanceMode) { mutableStateOf(config.maintenanceMode) }
    var subscriptionsEnabled by remember(config.subscriptionsEnabled) { mutableStateOf(config.subscriptionsEnabled) }

    LaunchedEffect(config.announcementText, config.maintenanceMode, config.subscriptionsEnabled) {
        bannerText = config.announcementText
        maintenanceMode = config.maintenanceMode
        subscriptionsEnabled = config.subscriptionsEnabled
    }

    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "STUDIO SYSTEM CONTROLS",
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.TextKicker
            )
            Surface(
                shape = CircleShape,
                color = if (subscriptionsEnabled) StudioColors.AccentTint else StudioColors.CountPillBg,
                border = BorderStroke(
                    1.dp,
                    if (subscriptionsEnabled) StudioColors.AccentBorder else StudioColors.BorderLine
                )
            ) {
                Text(
                    text = if (subscriptionsEnabled) "SUBS LIVE" else "FREE LAUNCH",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = if (subscriptionsEnabled) StudioColors.Accent else StudioColors.TextSoft,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.SurfaceInset)
                .border(
                    1.dp,
                    if (subscriptionsEnabled) StudioColors.AccentBorder else StudioColors.BorderLine,
                    RoundedCornerShape(12.dp)
                )
                .clickable(enabled = !isMutating) {
                    val next = !subscriptionsEnabled
                    subscriptionsEnabled = next
                    onSave(bannerText, maintenanceMode, next)
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Paid subscriptions",
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = if (subscriptionsEnabled) {
                        "On — Padi, Family & Royal plans are available for purchase"
                    } else {
                        "Off — Free launch mode (all new users start free; upgrades hidden)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (subscriptionsEnabled) StudioColors.Accent else StudioColors.TextMuted
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = subscriptionsEnabled,
                onCheckedChange = { next ->
                    subscriptionsEnabled = next
                    onSave(bannerText, maintenanceMode, next)
                },
                enabled = !isMutating,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = StudioColors.AccentOn,
                    checkedTrackColor = StudioColors.Accent
                ),
                modifier = Modifier.testTag("admin_subscriptions_switch")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.SurfaceInset)
                .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(12.dp))
                .clickable(enabled = !isMutating) { maintenanceMode = !maintenanceMode }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Maintenance mode",
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = if (maintenanceMode) {
                        "Active — Studio pauses batch processing"
                    } else {
                        "Off — users can process and export normally"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (maintenanceMode) StudioColors.SkippedBg else StudioColors.TextMuted
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = maintenanceMode,
                onCheckedChange = { maintenanceMode = it },
                enabled = !isMutating,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = StudioColors.AccentOn,
                    checkedTrackColor = StudioColors.Accent
                ),
                modifier = Modifier.testTag("admin_maintenance_switch")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = bannerText,
            onValueChange = { bannerText = it.take(180) },
            enabled = !isMutating,
            singleLine = false,
            maxLines = 2,
            label = { Text("Announcement banner (shown on Studio)") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = StudioColors.Accent,
                unfocusedBorderColor = StudioColors.BorderLine,
                focusedTextColor = StudioColors.TextPrimary,
                unfocusedTextColor = StudioColors.TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    bannerText = ""
                    onSave("", maintenanceMode, subscriptionsEnabled)
                },
                enabled = !isMutating && bannerText.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioColors.BorderLine),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Clear banner", color = StudioColors.TextSoft)
            }
            Button(
                onClick = { onSave(bannerText, maintenanceMode, subscriptionsEnabled) },
                enabled = !isMutating,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.Accent,
                    contentColor = StudioColors.AccentOn
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("admin_save_config_button")
            ) {
                Text("Save config", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DuplicateAccountsWarningBanner(
    duplicateCount: Int,
    affectedEmails: Int,
    onReviewDuplicates: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.SkippedBg.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, StudioColors.SkippedBg.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_duplicate_warning_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$duplicateCount duplicate account(s) across $affectedEmails email(s)",
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioColors.SkippedBg
                )
                Text(
                    text = "Tap Review to open a duplicate record and merge plans, referrals, and quotas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextSoft
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onReviewDuplicates,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioColors.SkippedBg.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_review_duplicates_button")
            ) {
                Text(
                    text = "Review",
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.SkippedBg
                )
            }
        }
    }
}

@Composable
private fun UserDirectoryCard(
    user: UserAccount,
    isDuplicate: Boolean,
    onClick: () -> Unit
) {
    val used = user.effectiveWeeklyUsed()
    val limit = user.subscriptionTier.weeklyLimit

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.Panel,
        border = BorderStroke(
            1.dp,
            if (user.isSuspended || isDuplicate) StudioColors.SkippedBg.copy(alpha = 0.45f) else StudioColors.BorderLine
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("admin_user_card_${user.userId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (user.isSuspended) StudioColors.SkippedBg.copy(alpha = 0.16f) else StudioColors.AccentTint),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = user.displayName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (user.isSuspended) StudioColors.SkippedBg else StudioColors.Accent
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = user.email.ifBlank { user.userId },
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isDuplicate) {
                            StatusChip(text = "DUPLICATE", warning = true)
                        }
                        if (user.hasLifetimeAccess) {
                            StatusChip(text = "LIFETIME", accent = true)
                        } else {
                            StatusChip(
                                text = "${user.subscriptionTier.displayName} · ${user.activeBillingCycle.id}",
                                accent = user.isPaidPlan
                            )
                        }
                        StatusChip(
                            text = if (limit == null || user.hasLifetimeAccess) "$used edited" else "$used / $limit wk",
                            accent = false
                        )
                        if (user.referralCount > 0L) {
                            StatusChip(text = "${user.referralCount} sub refs", accent = false)
                        }
                        if (user.isSuspended) {
                            StatusChip(text = "SUSPENDED", warning = true)
                        } else if (user.isPaidPlan && !user.autoRenewEnabled) {
                            StatusChip(text = "PAUSED", warning = true)
                        }
                    }
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Manage ${user.displayName}",
                tint = StudioColors.Accent
            )
        }
    }
}

@Composable
private fun StatusChip(
    text: String,
    accent: Boolean = false,
    warning: Boolean = false
) {
    val bg = when {
        warning -> StudioColors.SkippedBg.copy(alpha = 0.16f)
        accent -> StudioColors.AccentTint
        else -> StudioColors.CountPillBg
    }
    val fg = when {
        warning -> StudioColors.SkippedBg
        accent -> StudioColors.Accent
        else -> StudioColors.CountPillText
    }
    Surface(shape = CircleShape, color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun GrantAdminCard(
    directoryUsers: List<UserAccount>,
    existingAdmins: List<AdminMember>,
    isMutating: Boolean,
    onGrant: (String, String, String) -> Unit
) {
    var uidInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }

    val adminUids = remember(existingAdmins) { existingAdmins.map { it.userId }.toSet() }
    val adminEmails = remember(existingAdmins) {
        existingAdmins.map { it.email.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
    }
    val candidates = remember(directoryUsers, adminUids, adminEmails) {
        directoryUsers
            .filter { user ->
                val normEmail = user.email.trim().lowercase()
                user.userId !in adminUids &&
                    normEmail !in adminEmails &&
                    !user.email.equals(StudioRepository.OWNER_ADMIN_EMAIL, ignoreCase = true)
            }
            .distinctBy { it.email.trim().lowercase().ifBlank { it.userId } }
    }

    StudioPanelCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PersonAdd,
                contentDescription = null,
                tint = StudioColors.Accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "GRANT ADMIN ACCESS",
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.TextKicker
            )
        }

        if (candidates.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Quick-select registered user",
                style = MaterialTheme.typography.bodySmall,
                color = StudioColors.TextMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(candidates.take(8), key = { it.userId }) { candidate ->
                    Surface(
                        shape = CircleShape,
                        color = StudioColors.CountPillBg,
                        border = BorderStroke(1.dp, StudioColors.BorderLine),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !isMutating) {
                                uidInput = candidate.userId
                                emailInput = candidate.email
                                nameInput = candidate.displayName
                            }
                    ) {
                        Text(
                            text = candidate.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = uidInput,
            onValueChange = { uidInput = it.take(128) },
            enabled = !isMutating,
            singleLine = true,
            label = { Text("Firebase User UID") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = StudioColors.Accent,
                unfocusedBorderColor = StudioColors.BorderLine,
                focusedTextColor = StudioColors.TextPrimary,
                unfocusedTextColor = StudioColors.TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = emailInput,
            onValueChange = { emailInput = it.take(200) },
            enabled = !isMutating,
            singleLine = true,
            label = { Text("Admin Email") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = StudioColors.Accent,
                unfocusedBorderColor = StudioColors.BorderLine,
                focusedTextColor = StudioColors.TextPrimary,
                unfocusedTextColor = StudioColors.TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = nameInput,
            onValueChange = { nameInput = it.take(100) },
            enabled = !isMutating,
            singleLine = true,
            label = { Text("Display Name") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = StudioColors.Accent,
                unfocusedBorderColor = StudioColors.BorderLine,
                focusedTextColor = StudioColors.TextPrimary,
                unfocusedTextColor = StudioColors.TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = {
                onGrant(uidInput, emailInput, nameInput)
                uidInput = ""
                emailInput = ""
                nameInput = ""
            },
            enabled = !isMutating && uidInput.isNotBlank() && emailInput.contains("@"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StudioColors.Accent,
                contentColor = StudioColors.AccentOn
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_grant_button")
        ) {
            Text("Grant Admin Role", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun AdminMemberCard(
    member: AdminMember,
    canRevoke: Boolean,
    onRevoke: () -> Unit
) {
    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = member.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = member.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextMuted
                )
                Text(
                    text = "Added by ${member.grantedByEmail}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = StudioColors.TextDim
                )
            }
            if (canRevoke) {
                OutlinedButton(
                    onClick = onRevoke,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioColors.SkippedBg.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_revoke_${member.userId}")
                ) {
                    Text(
                        text = "Revoke",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.SkippedBg
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditLogCard(log: AdminAuditLog) {
    val dateFormatter = remember { SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()) }
    val dateText = remember(log.createdAt) {
        log.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Just now"
    }

    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusChip(
                text = log.action.replace('_', ' ').uppercase(),
                accent = true
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                color = StudioColors.TextMuted
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = log.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = StudioColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "By ${log.adminEmail} → ${log.targetEmail}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = StudioColors.TextMuted
        )
    }
}
