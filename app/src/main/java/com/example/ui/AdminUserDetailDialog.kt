package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BillingCycle
import com.example.model.SubscriptionTier
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.theme.StudioColors
import com.example.viewmodel.AdminSelectedUserDetail
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminUserDetailDialog(
    detail: AdminSelectedUserDetail,
    currentAdminUid: String,
    duplicatePeers: List<UserAccount>,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onApplyPlan: (UserAccount, SubscriptionTier, BillingCycle) -> Unit,
    onResetQuota: (UserAccount) -> Unit,
    onToggleAutoRenewal: (UserAccount, Boolean) -> Unit,
    onSetSuspended: (UserAccount, Boolean) -> Unit,
    onSetLifetimeAccess: (UserAccount, Boolean) -> Unit,
    onMergeDuplicates: (List<UserAccount>) -> Unit
) {
    val user = detail.user
    var selectedTier by remember(user.userId, user.tier) {
        mutableStateOf(user.subscriptionTier)
    }
    var selectedCycle by remember(user.userId, user.billingCycle) {
        mutableStateOf(user.activeBillingCycle)
    }
    val formatter = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val dateFormatter = remember { SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = StudioColors.Panel,
            border = BorderStroke(1.dp, StudioColors.AccentBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (user.email.isNotBlank()) {
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "UID: ${user.userId}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            color = StudioColors.TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close user detail",
                            tint = StudioColors.TextSoft
                        )
                    }
                }

                // Current Quota & Status Summary
                val used = user.effectiveWeeklyUsed()
                val limit = user.subscriptionTier.weeklyLimit
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioColors.SurfaceInset,
                    border = BorderStroke(1.dp, StudioColors.BorderLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (user.hasLifetimeAccess) {
                                    "Quota: $used / Lifetime Unlimited"
                                } else {
                                    "Quota: $used / ${limit?.toString() ?: "Unlimited"} this week"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioColors.TextPrimary
                            )
                            Text(
                                text = when {
                                    user.isSuspended -> "SUSPENDED"
                                    user.hasLifetimeAccess -> "LIFETIME"
                                    else -> "ACTIVE"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (user.isSuspended) StudioColors.SkippedBg else StudioColors.Accent
                            )
                        }
                        if (user.referralCode.isNotBlank() || user.referralCount > 0L) {
                            Text(
                                text = "Subscribed referrals: ${user.referralCount} / 100 · Code: ${user.referralCode.ifBlank { "Pending" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextSoft
                            )
                        }
                        if (user.subscriptionExpiresAt != null) {
                            val expText = dateFormatter.format(user.subscriptionExpiresAt.toDate())
                            Text(
                                text = "Plan ${user.subscriptionStatus} · expires $expText",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextMuted
                            )
                        }
                    }
                }

                if (duplicatePeers.isNotEmpty()) {
                    val includesCurrentAdmin = duplicatePeers.any { it.userId == currentAdminUid }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioColors.SkippedBg.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, StudioColors.SkippedBg.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MergeType,
                                    contentDescription = null,
                                    tint = StudioColors.SkippedBg,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "DUPLICATE ACCOUNTS (${duplicatePeers.size} EXTRA)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioColors.SkippedBg
                                )
                            }
                            Text(
                                text = "Other records share ${user.email}. Merging preserves the highest plan, Lifetime access, referral count, and weekly usage into this primary record and removes the extra entries.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextSoft
                            )
                            duplicatePeers.forEach { dup ->
                                Text(
                                    text = "• ${dup.userId} · ${dup.subscriptionTier.displayName} · ${dup.effectiveWeeklyUsed()} wk · ${dup.referralCount} ref(s)",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = StudioColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (includesCurrentAdmin) {
                                Text(
                                    text = "One duplicate is your active Admin account. Open that record instead to keep it as primary.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioColors.SkippedBg
                                )
                            } else {
                                Button(
                                    onClick = { onMergeDuplicates(duplicatePeers) },
                                    enabled = !isMutating,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StudioColors.SkippedBg,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("admin_merge_duplicates_button")
                                ) {
                                    Text(
                                        text = "Merge ${duplicatePeers.size} Duplicate(s) into This Account",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                // Plan Override Section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PLAN & BILLING OVERRIDE",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextKicker
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SubscriptionTier.entries.forEach { tier ->
                            val selected = tier == selectedTier
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) StudioColors.AccentTint else StudioColors.SurfaceInset,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) StudioColors.AccentActiveBorder else StudioColors.BorderLine
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isMutating) { selectedTier = tier }
                            ) {
                                Text(
                                    text = tier.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) StudioColors.Accent else StudioColors.TextSoft,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BillingCycle.entries.forEach { cycle ->
                            val selected = cycle == selectedCycle
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) StudioColors.AccentTint else StudioColors.SurfaceInset,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) StudioColors.AccentActiveBorder else StudioColors.BorderLine
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isMutating) { selectedCycle = cycle }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cycle.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) StudioColors.Accent else StudioColors.TextSoft
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onApplyPlan(user, selectedTier, selectedCycle) },
                        enabled = !isMutating,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.Accent,
                            contentColor = StudioColors.AccentOn
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_apply_plan_button")
                    ) {
                        Text(
                            text = "Apply ${selectedTier.displayName} (${selectedCycle.label})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Quick Support Actions
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SUPPORT ACTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextKicker
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onResetQuota(user) },
                            enabled = !isMutating,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StudioColors.AccentBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_reset_quota_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = StudioColors.Accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reset quota (0)",
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioColors.TextPrimary
                            )
                        }

                        if (user.isPaidPlan) {
                            OutlinedButton(
                                onClick = { onToggleAutoRenewal(user, !user.autoRenewEnabled) },
                                enabled = !isMutating,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StudioColors.BorderLine),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = if (user.autoRenewEnabled) "Pause renewal" else "Resume renewal",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioColors.TextSoft
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onSetLifetimeAccess(user, !user.lifetimeAccess) },
                            enabled = !isMutating,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (user.lifetimeAccess) StudioColors.SkippedBg.copy(alpha = 0.55f) else StudioColors.AccentBorder
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_lifetime_toggle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = if (user.lifetimeAccess) StudioColors.SkippedBg else StudioColors.Accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (user.lifetimeAccess) "Revoke Lifetime" else "Grant Lifetime",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (user.lifetimeAccess) StudioColors.SkippedBg else StudioColors.Accent
                            )
                        }

                        OutlinedButton(
                            onClick = { onSetSuspended(user, !user.isSuspended) },
                            enabled = !isMutating,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (user.isSuspended) StudioColors.AccentBorder else StudioColors.SkippedBg.copy(alpha = 0.55f)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_suspend_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (user.isSuspended) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                contentDescription = null,
                                tint = if (user.isSuspended) StudioColors.Accent else StudioColors.SkippedBg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (user.isSuspended) "Reactivate user" else "Suspend user",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (user.isSuspended) StudioColors.Accent else StudioColors.SkippedBg
                            )
                        }
                    }
                }

                // Receipts
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = StudioColors.Accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "BILLING RECEIPTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextKicker
                        )
                    }
                    when (val receipts = detail.payments) {
                        is UiState.Loading -> CircularProgressIndicator(
                            color = StudioColors.Accent,
                            modifier = Modifier.size(20.dp)
                        )
                        is UiState.Error -> Text(
                            text = receipts.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioColors.SkippedBg
                        )
                        is UiState.Success -> {
                            if (receipts.data.isEmpty()) {
                                Text(
                                    text = "No billing receipts recorded.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioColors.TextMuted
                                )
                            } else {
                                receipts.data.take(5).forEach { receipt ->
                                    val date = receipt.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Recent"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(StudioColors.SurfaceInset)
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${receipt.tier.uppercase()} · ${receipt.billingCycle} · ${receipt.channelDisplayLabel()} · $date",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = StudioColors.TextPrimary
                                            )
                                            Text(
                                                text = receipt.reference,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                                color = StudioColors.TextDim,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = receipt.displayAmountLabel(),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = StudioColors.Accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent History
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = StudioColors.Accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "RECENT BATCHES",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextKicker
                        )
                    }
                    when (val hist = detail.history) {
                        is UiState.Loading -> CircularProgressIndicator(
                            color = StudioColors.Accent,
                            modifier = Modifier.size(20.dp)
                        )
                        is UiState.Error -> Text(
                            text = hist.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioColors.SkippedBg
                        )
                        is UiState.Success -> {
                            if (hist.data.isEmpty()) {
                                Text(
                                    text = "No processed batches yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioColors.TextMuted
                                )
                            } else {
                                hist.data.take(5).forEach { entry ->
                                    val date = entry.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Recent"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(StudioColors.SurfaceInset)
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${entry.filterName} (${entry.strengthPercent}%) · ${entry.photoCount} photo(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StudioColors.TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = date,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                            color = StudioColors.TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
