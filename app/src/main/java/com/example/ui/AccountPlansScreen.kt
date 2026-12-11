package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BillingCycle
import com.example.model.PaymentReceipt
import com.example.model.PlayBillingCheckoutState
import com.example.model.PlayBillingConnectionStatus
import com.example.model.PlayBillingOffer
import com.example.model.ReferralClaim
import com.example.model.SubscriptionTier
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.theme.LocalThemeController
import com.example.ui.theme.StudioColors
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AccountPlansScreen(
    accountState: UiState<UserAccount>,
    paymentsState: UiState<List<PaymentReceipt>>,
    referralsState: UiState<List<ReferralClaim>>,
    billingConnectionStatus: PlayBillingConnectionStatus,
    billingOffers: Map<Pair<SubscriptionTier, BillingCycle>, PlayBillingOffer>,
    billingCheckoutState: PlayBillingCheckoutState,
    subscriptionsEnabled: Boolean,
    isUsingBackendVerifier: Boolean,
    isRestoringPurchases: Boolean,
    isClaimingReferral: Boolean,
    onSelectPlan: (SubscriptionTier, BillingCycle) -> Unit,
    onRestorePurchases: () -> Unit,
    onManageInPlay: (SubscriptionTier?) -> Unit,
    onDismissCheckout: () -> Unit,
    onClaimReferralCode: (String) -> Unit,
    onShareReferralInvite: (String) -> Unit,
    onShowInfoMessage: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val activeAccount = (accountState as? UiState.Success)?.data
    var selectedCycle by remember(activeAccount?.billingCycle) {
        mutableStateOf(activeAccount?.activeBillingCycle ?: BillingCycle.MONTHLY)
    }

    PlayBillingStatusDialog(
        checkoutState = billingCheckoutState,
        onRestorePurchases = onRestorePurchases,
        onDismiss = onDismissCheckout
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "account_header") {
                Column {
                    Text(
                        text = "ACCOUNT & PLANS",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextKicker
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            if (subscriptionsEnabled) R.string.account_header_paid else R.string.account_header_free
                        ),
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                        color = StudioColors.TextPrimary
                    )
                }
            }

            when (accountState) {
                is UiState.Loading -> {
                    item(key = "account_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = StudioColors.Accent)
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "account_error") {
                        StudioPanelCard {
                            Text(
                                text = "Could not load account",
                                style = MaterialTheme.typography.titleSmall,
                                color = StudioColors.SkippedBg
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = accountState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextMuted
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(onClick = onSignOut) {
                                Text(stringResource(R.string.sign_out))
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val account = accountState.data
                    item(key = "profile_card") {
                        ProfileSummaryCard(
                            account = account,
                            onSignOut = onSignOut
                        )
                    }

                    item(key = "appearance_card") {
                        AppearanceThemeCard()
                    }

                    item(key = "quota_card") {
                        WeeklyQuotaCard(account = account)
                    }

                    item(key = "referral_rewards_card") {
                        ReferralRewardsCard(
                            account = account,
                            referralsState = referralsState,
                            isClaimingReferral = isClaimingReferral,
                            onClaimReferralCode = onClaimReferralCode,
                            onShareReferralInvite = onShareReferralInvite,
                            onShowInfoMessage = onShowInfoMessage
                        )
                    }

                    if (subscriptionsEnabled) {
                        item(key = "subscription_lifecycle_card") {
                            GooglePlayBillingCard(
                                account = account,
                                connectionStatus = billingConnectionStatus,
                                isUsingBackendVerifier = isUsingBackendVerifier,
                                isRestoringPurchases = isRestoringPurchases,
                                onRestorePurchases = onRestorePurchases,
                                onManageInPlay = { onManageInPlay(account.subscriptionTier) }
                            )
                        }

                        if (billingConnectionStatus is PlayBillingConnectionStatus.ProductsNotConfigured) {
                            item(key = "play_products_notice") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = StudioColors.AccentTint,
                                    border = BorderStroke(1.dp, StudioColors.AccentBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shop,
                                            contentDescription = null,
                                            tint = StudioColors.Accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = stringResource(R.string.play_billing_products_pending_title),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = StudioColors.TextPrimary
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = stringResource(R.string.play_billing_products_pending_body),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = StudioColors.TextSoft
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "billing_toggle") {
                            BillingCycleToggle(
                                selectedCycle = selectedCycle,
                                onCycleSelected = { selectedCycle = it }
                            )
                        }

                        items(
                            items = SubscriptionTier.entries,
                            key = { it.id }
                        ) { tier ->
                            val isCurrent = account.subscriptionTier == tier &&
                                (tier == SubscriptionTier.FREE || account.activeBillingCycle == selectedCycle)
                            val playOffer = billingOffers[tier to selectedCycle]
                            SubscriptionTierCard(
                                tier = tier,
                                cycle = selectedCycle,
                                playOffer = playOffer,
                                isCurrent = isCurrent,
                                isBusy = billingCheckoutState is PlayBillingCheckoutState.Launching ||
                                    billingCheckoutState is PlayBillingCheckoutState.Verifying,
                                onSelect = { onSelectPlan(tier, selectedCycle) }
                            )
                        }
                    } else {
                        item(key = "free_launch_mode_card") {
                            FreeLaunchModeCard(
                                account = account,
                                onSwitchToFree = { onSelectPlan(SubscriptionTier.FREE, selectedCycle) },
                                onManageInPlay = { onManageInPlay(account.subscriptionTier) }
                            )
                        }
                    }

                    val receipts = (paymentsState as? UiState.Success)?.data.orEmpty()
                    if (receipts.isNotEmpty()) {
                        item(key = "payments_header") {
                            Text(
                                text = "GOOGLE PLAY & BILLING RECEIPTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.TextKicker,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(
                            items = receipts,
                            key = { "pay_${it.id}" }
                        ) { receipt ->
                            PaymentReceiptCard(receipt = receipt)
                        }
                    }

                    if (subscriptionsEnabled) {
                        item(key = "billing_note") {
                            Text(
                                text = stringResource(R.string.billing_preview_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextDim,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceThemeCard() {
    val themeController = LocalThemeController.current
    val isDark = themeController.isDark

    StudioPanelCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = themeController.onToggle),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.AccentTint)
                        .border(1.dp, StudioColors.AccentBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        contentDescription = null,
                        tint = if (isDark) StudioColors.Accent else StudioColors.ToolMidjourney,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "APPEARANCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextKicker
                    )
                    Text(
                        text = if (isDark) "Dark Studio Mode" else "Light Studio Mode",
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = if (isDark) {
                            "Switch to bright daylight mode"
                        } else {
                            "Switch to deep midnight obsidian mode"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Switch(
                checked = !isDark,
                onCheckedChange = { themeController.onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = StudioColors.AccentOn,
                    checkedTrackColor = StudioColors.Accent,
                    uncheckedThumbColor = StudioColors.TextSoft,
                    uncheckedTrackColor = StudioColors.CountPillBg,
                    uncheckedBorderColor = StudioColors.BorderLine
                ),
                modifier = Modifier.testTag("account_theme_switch")
            )
        }
    }
}

@Composable
private fun ProfileSummaryCard(
    account: UserAccount,
    onSignOut: () -> Unit
) {
    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (!account.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = account.photoUrl,
                        contentDescription = account.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(1.dp, StudioColors.AccentBorder, CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(StudioColors.AccentTint)
                            .border(1.dp, StudioColors.AccentBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = account.displayName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = StudioColors.Accent
                        )
                    }
                }

                Column {
                    Text(
                        text = account.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (account.email.isNotBlank()) {
                        Text(
                            text = account.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioColors.BorderLine),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = StudioColors.TextSoft,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.sign_out),
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.TextSoft
                )
            }
        }
    }
}

@Composable
private fun WeeklyQuotaCard(account: UserAccount) {
    val tier = account.subscriptionTier
    val used = account.effectiveWeeklyUsed()
    val hasLifetime = account.hasLifetimeAccess
    val limit = if (hasLifetime) null else tier.weeklyLimit
    val resetDays = account.daysUntilReset()
    val progressFraction = if (limit == null || limit <= 0) {
        1f
    } else {
        (used.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
    }
    val animatedProgress by animateFloatAsState(progressFraction, label = "quota_progress")

    StudioPanelCard {
        SectionHeader(
            kicker = if (hasLifetime) "LIFETIME ACCESS UNLOCKED" else "WEEKLY ALLOWANCE",
            title = if (hasLifetime) "Lifetime Unlimited" else "${tier.displayName} Plan",
            badgeText = when {
                hasLifetime -> "LIFETIME"
                limit == null -> "Unlimited"
                else -> "$used / $limit used"
            },
            isAccentBadge = true
        )

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(StudioColors.ProgressTrack)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(StudioColors.AccentMid, StudioColors.AccentBright)
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val resetCopy = when {
            hasLifetime && account.lifetimeSource == "admin_grant" ->
                "$used photo(s) edited this week · Lifetime access granted by Admin."
            hasLifetime ->
                "$used photo(s) edited this week · Lifetime access unlocked via 100 subscribed referrals."
            limit == null -> "$used photo(s) edited this week · unlimited access active."
            resetDays <= 0 -> "Quota refreshes on your next edit."
            resetDays == 1 -> "Refreshes weekly · resets in 1 day."
            else -> "Refreshes weekly · resets in $resetDays days."
        }
        Text(
            text = resetCopy,
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.TextMuted
        )
    }
}

@Composable
private fun ReferralRewardsCard(
    account: UserAccount,
    referralsState: UiState<List<ReferralClaim>>,
    isClaimingReferral: Boolean,
    onClaimReferralCode: (String) -> Unit,
    onShareReferralInvite: (String) -> Unit,
    onShowInfoMessage: (String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var codeInput by rememberSaveable { mutableStateOf("") }
    val animatedProgress by animateFloatAsState(
        account.referralProgressFraction,
        label = "referral_progress"
    )
    val referrals = (referralsState as? UiState.Success)?.data.orEmpty()
    val pendingCount = referrals.count { !it.hasSubscribed }
    val dateFormatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

    StudioPanelCard {
        SectionHeader(
            kicker = "REFERRAL REWARDS",
            title = "Invite 100 Subscribers → Lifetime",
            badgeText = "${account.referralCount} / ${UserAccount.LIFETIME_REFERRAL_GOAL}",
            isAccentBadge = account.hasLifetimeAccess
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (account.hasLifetimeAccess) {
                "You have Lifetime Unlimited Access! Keep sharing OvaAI with your friends."
            } else {
                val remaining = (UserAccount.LIFETIME_REFERRAL_GOAL - account.referralCount).coerceAtLeast(0L)
                buildString {
                    append("Share your code below. Friends must subscribe to Padi, Family, or Royal to count — ")
                    append("$remaining more subscribed friend(s) unlocks Lifetime Unlimited forever.")
                    if (pendingCount > 0) {
                        append(" ($pendingCount pending subscription)")
                    }
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.TextSoft
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(StudioColors.ProgressTrack)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(StudioColors.AccentMid, StudioColors.AccentBright)
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioColors.SurfaceInset,
            border = BorderStroke(1.dp, StudioColors.AccentBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (account.hasLifetimeAccess) {
                                Icons.Rounded.WorkspacePremium
                            } else {
                                Icons.Rounded.CardGiftcard
                            },
                            contentDescription = null,
                            tint = StudioColors.Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "YOUR REFERRAL CODE",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = StudioColors.TextKicker
                            )
                            Text(
                                text = account.referralCode.ifBlank { "Generating…" },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = StudioColors.TextPrimary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (account.referralCode.isNotBlank()) {
                                clipboardManager.setText(AnnotatedString(account.referralCode))
                                onShowInfoMessage("Copied referral code ${account.referralCode}.")
                            }
                        },
                        enabled = account.referralCode.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StudioColors.AccentBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_referral_code_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = StudioColors.Accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy code", style = MaterialTheme.typography.labelMedium, color = StudioColors.TextPrimary)
                    }

                    Button(
                        onClick = {
                            if (account.referralCode.isNotBlank()) {
                                onShareReferralInvite(account.referralCode)
                            }
                        },
                        enabled = account.referralCode.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.Accent,
                            contentColor = StudioColors.AccentOn
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_referral_invite_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Invite friend", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!account.referredByCode.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioColors.AccentTint,
                border = BorderStroke(1.dp, StudioColors.AccentBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (account.referralQualified) {
                            "Subscribed referral credited via code ${account.referredByCode}"
                        } else {
                            "Linked code ${account.referredByCode} · Subscribe to Padi, Family, or Royal to credit your friend"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextPrimary
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "HAVE A FRIEND'S REFERRAL CODE?",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = StudioColors.TextKicker
                )
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().take(20) },
                    enabled = !isClaimingReferral,
                    singleLine = true,
                    placeholder = { Text("Enter code (e.g. OVA123456789)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StudioColors.Accent,
                        unfocusedBorderColor = StudioColors.BorderLine,
                        focusedTextColor = StudioColors.TextPrimary,
                        unfocusedTextColor = StudioColors.TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("claim_referral_code_input")
                )
                Button(
                    onClick = {
                        onClaimReferralCode(codeInput)
                    },
                    enabled = !isClaimingReferral && codeInput.trim().length >= 6,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.Accent,
                        contentColor = StudioColors.AccentOn
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("claim_referral_code_button")
                ) {
                    Text(
                        text = if (isClaimingReferral) "Linking referral…" else "Apply referral code",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (referrals.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "REFERRED FRIENDS (${account.referralCount} SUBSCRIBED · $pendingCount PENDING)",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = StudioColors.TextKicker
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                referrals.take(5).forEach { claim ->
                    val dateLabel = claim.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Today"
                    val statusBadge = if (claim.hasSubscribed) {
                        claim.subscribedTierDisplayName?.let { "SUBSCRIBED · ${it.uppercase()}" } ?: "SUBSCRIBED"
                    } else {
                        "PENDING PLAN"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioColors.SurfaceInset)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = claim.referredName.ifBlank { claim.referredEmail },
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Joined $dateLabel",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                color = StudioColors.TextDim
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (claim.hasSubscribed) StudioColors.AccentTint else StudioColors.CountPillBg,
                            border = BorderStroke(
                                1.dp,
                                if (claim.hasSubscribed) StudioColors.AccentBorder else StudioColors.BorderLine
                            )
                        ) {
                            Text(
                                text = statusBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = if (claim.hasSubscribed) StudioColors.Accent else StudioColors.TextMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GooglePlayBillingCard(
    account: UserAccount,
    connectionStatus: PlayBillingConnectionStatus,
    isUsingBackendVerifier: Boolean,
    isRestoringPurchases: Boolean,
    onRestorePurchases: () -> Unit,
    onManageInPlay: () -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    val expiryText = remember(account.subscriptionExpiresAt) {
        account.subscriptionExpiresAt?.toDate()?.let { dateFormatter.format(it) }
    }

    val (statusTitle, statusSubtitle) = when (connectionStatus) {
        PlayBillingConnectionStatus.Connecting ->
            "Connecting to Google Play…" to "Fetching live subscription prices from Google Play Store."
        PlayBillingConnectionStatus.Ready ->
            stringResource(R.string.play_billing_ready_title) to if (isUsingBackendVerifier) {
                "Verified via Google Play Billing & Cloud Functions."
            } else {
                stringResource(R.string.play_billing_ready_body)
            }
        is PlayBillingConnectionStatus.ProductsNotConfigured ->
            "Google Play Connected · Reference Prices" to
                "Play Console subscriptions (${connectionStatus.missingProductIds.joinToString()}) are awaiting activation."
        is PlayBillingConnectionStatus.Unavailable ->
            "Google Play Unavailable" to connectionStatus.reason
    }

    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (connectionStatus is PlayBillingConnectionStatus.Unavailable) {
                        Icons.Rounded.Schedule
                    } else {
                        Icons.Rounded.CloudDone
                    },
                    contentDescription = null,
                    tint = if (connectionStatus is PlayBillingConnectionStatus.Unavailable) {
                        StudioColors.SkippedBg
                    } else {
                        StudioColors.Accent
                    },
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextMuted
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (account.subscriptionStatus == "active") {
                    StudioColors.AccentTint
                } else {
                    StudioColors.SkippedBg.copy(alpha = 0.14f)
                }
            ) {
                Text(
                    text = account.subscriptionStatus.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = if (account.subscriptionStatus == "active") {
                        StudioColors.Accent
                    } else {
                        StudioColors.SkippedBg
                    },
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }

        if (account.isPaidPlan && expiryText != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (account.autoRenewEnabled) {
                    "Auto-renews via Google Play · Next renewal $expiryText"
                } else {
                    "Auto-renewal cancelled · Active until $expiryText"
                },
                style = MaterialTheme.typography.bodySmall,
                color = StudioColors.TextSoft
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onRestorePurchases,
                enabled = !isRestoringPurchases,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioColors.AccentBorder),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("restore_purchases_button")
            ) {
                if (isRestoringPurchases) {
                    CircularProgressIndicator(
                        color = StudioColors.Accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(15.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Autorenew,
                        contentDescription = null,
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isRestoringPurchases) "Restoring…" else stringResource(R.string.play_billing_restore_cta),
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (account.isPaidPlan) {
                OutlinedButton(
                    onClick = onManageInPlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioColors.BorderLine),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("manage_google_play_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = StudioColors.TextSoft,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.play_billing_manage_cta),
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.TextSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FreeLaunchModeCard(
    account: UserAccount,
    onSwitchToFree: () -> Unit,
    onManageInPlay: () -> Unit
) {
    StudioPanelCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("free_launch_mode_card"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(StudioColors.AccentTint)
                        .border(1.dp, StudioColors.AccentBorder, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Text(
                        text = "PLANS & UPGRADES",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = StudioColors.TextKicker
                    )
                    Text(
                        text = stringResource(R.string.free_launch_mode_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = StudioColors.AccentTint,
                border = BorderStroke(1.dp, StudioColors.AccentBorder)
            ) {
                Text(
                    text = "FREE ACCESS",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = StudioColors.Accent,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.free_launch_mode_body),
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.TextSoft
        )

        if (account.isPaidPlan) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSwitchToFree,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioColors.BorderLine),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("free_mode_switch_free_button")
                ) {
                    Text(
                        text = "Switch to Free",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.TextPrimary
                    )
                }
                OutlinedButton(
                    onClick = onManageInPlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioColors.AccentBorder),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("free_mode_manage_play_button")
                ) {
                    Text(
                        text = stringResource(R.string.play_billing_manage_cta),
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.Accent
                    )
                }
            }
        }
    }
}

@Composable
private fun BillingCycleToggle(
    selectedCycle: BillingCycle,
    onCycleSelected: (BillingCycle) -> Unit
) {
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
            BillingCycle.entries.forEach { cycle ->
                val active = cycle == selectedCycle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) StudioColors.Accent else Color.Transparent)
                        .clickable { onCycleSelected(cycle) }
                        .padding(vertical = 10.dp, horizontal = 8.dp)
                        .testTag("billing_${cycle.id}_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cycle.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (active) StudioColors.AccentOn else StudioColors.TextSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SubscriptionTierCard(
    tier: SubscriptionTier,
    cycle: BillingCycle,
    playOffer: PlayBillingOffer?,
    isCurrent: Boolean,
    isBusy: Boolean,
    onSelect: () -> Unit
) {
    val formatter = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val amountNgn = tier.priceNgn(cycle)
    val cycleSuffix = if (cycle == BillingCycle.MONTHLY) "month" else "year"
    val priceText = when {
        tier.monthlyPriceNgn == 0 -> "Free"
        playOffer != null -> "${playOffer.formattedPrice} / $cycleSuffix"
        cycle == BillingCycle.MONTHLY -> "₦${formatter.format(amountNgn)} / month"
        else -> "₦${formatter.format(amountNgn)} / year"
    }
    val savingsNote = when {
        tier.monthlyPriceNgn == 0 -> null
        playOffer != null -> "Google Play · ${playOffer.productId} (${playOffer.basePlanId})"
        cycle == BillingCycle.YEARLY -> "7% yearly discount · Save ₦${formatter.format(tier.yearlySavingsNgn())}"
        else -> null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (isCurrent) StudioColors.AccentTint else StudioColors.Panel,
        border = BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) StudioColors.AccentActiveBorder else StudioColors.BorderLine
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tier.displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = StudioColors.TextPrimary
                        )
                        if (isCurrent) {
                            Surface(
                                shape = CircleShape,
                                color = StudioColors.Accent
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = StudioColors.AccentOn,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tier.quotaLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextMuted
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = priceText,
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioColors.Accent
                    )
                    if (savingsNote != null) {
                        Text(
                            text = savingsNote,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            color = StudioColors.TextSoft
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isCurrent) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Current plan",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.Accent
                    )
                }
            } else {
                Button(
                    onClick = onSelect,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.Accent,
                        contentColor = StudioColors.AccentOn
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("select_tier_${tier.id}")
                ) {
                    val ctaLabel = when {
                        tier == SubscriptionTier.FREE -> "Switch to Free"
                        playOffer != null -> "Subscribe · ${playOffer.formattedPrice} / $cycleSuffix"
                        else -> "Subscribe with Google Play"
                    }
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentReceiptCard(receipt: PaymentReceipt) {
    val dateFormatter = remember { SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()) }
    val tier = remember(receipt.tier) { SubscriptionTier.fromId(receipt.tier) }
    val cycle = remember(receipt.billingCycle) { BillingCycle.fromId(receipt.billingCycle) }
    val dateText = remember(receipt.createdAt) {
        receipt.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Just now"
    }

    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = StudioColors.Accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "${tier.displayName} · ${cycle.label}",
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = "${receipt.channelDisplayLabel()} · $dateText",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextMuted
                    )
                    Text(
                        text = receipt.orderId.ifBlank { receipt.reference },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = StudioColors.TextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = receipt.displayAmountLabel(),
                style = MaterialTheme.typography.titleMedium,
                color = StudioColors.Accent
            )
        }
    }
}

@Composable
private fun PlayBillingStatusDialog(
    checkoutState: PlayBillingCheckoutState,
    onRestorePurchases: () -> Unit,
    onDismiss: () -> Unit
) {
    if (checkoutState is PlayBillingCheckoutState.Idle) return

    val dismissable = checkoutState !is PlayBillingCheckoutState.Launching &&
        checkoutState !is PlayBillingCheckoutState.Verifying

    AlertDialog(
        onDismissRequest = { if (dismissable) onDismiss() },
        containerColor = StudioColors.Panel,
        titleContentColor = StudioColors.TextPrimary,
        textContentColor = StudioColors.TextSoft,
        icon = {
            when (checkoutState) {
                is PlayBillingCheckoutState.Launching,
                is PlayBillingCheckoutState.Verifying -> {
                    CircularProgressIndicator(
                        color = StudioColors.Accent,
                        modifier = Modifier.size(28.dp)
                    )
                }
                is PlayBillingCheckoutState.Pending -> {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = StudioColors.Accent
                    )
                }
                is PlayBillingCheckoutState.Failed -> {
                    Icon(
                        imageVector = Icons.Rounded.Shop,
                        contentDescription = null,
                        tint = StudioColors.SkippedBg
                    )
                }
                PlayBillingCheckoutState.Idle -> Unit
            }
        },
        title = {
            Text(
                text = when (checkoutState) {
                    is PlayBillingCheckoutState.Launching -> "Opening Google Play…"
                    is PlayBillingCheckoutState.Verifying -> "Activating subscription…"
                    is PlayBillingCheckoutState.Pending -> "Payment pending confirmation"
                    is PlayBillingCheckoutState.Failed -> "Google Play Billing notice"
                    PlayBillingCheckoutState.Idle -> ""
                }
            )
        },
        text = {
            val detail = when (checkoutState) {
                is PlayBillingCheckoutState.Launching ->
                    "Preparing ${checkoutState.tier.displayName} (${checkoutState.cycle.label}) with Google Play Billing."
                is PlayBillingCheckoutState.Verifying ->
                    checkoutState.message
                is PlayBillingCheckoutState.Pending ->
                    buildString {
                        append("Your Google Play purchase for ${checkoutState.tier.displayName} (${checkoutState.cycle.label}) is pending payment completion. ")
                        append("Your plan will activate automatically once Google Play confirms payment.")
                        if (!checkoutState.orderId.isNullOrBlank()) {
                            append("\n\nOrder ID: ${checkoutState.orderId}")
                        }
                    }
                is PlayBillingCheckoutState.Failed -> checkoutState.message
                PlayBillingCheckoutState.Idle -> ""
            }
            Text(text = detail, style = MaterialTheme.typography.bodyMedium)
        },
        confirmButton = {
            when (checkoutState) {
                is PlayBillingCheckoutState.Pending,
                is PlayBillingCheckoutState.Failed -> {
                    TextButton(
                        onClick = {
                            onDismiss()
                            if (checkoutState is PlayBillingCheckoutState.Pending ||
                                !checkoutState.let { it is PlayBillingCheckoutState.Failed && it.productsNotConfigured }
                            ) {
                                onRestorePurchases()
                            }
                        },
                        modifier = Modifier.testTag("play_billing_dialog_confirm")
                    ) {
                        Text(
                            text = if (checkoutState is PlayBillingCheckoutState.Failed && checkoutState.productsNotConfigured) {
                                "OK"
                            } else {
                                "Refresh status"
                            },
                            color = StudioColors.Accent
                        )
                    }
                }
                else -> Unit
            }
        },
        dismissButton = {
            if (dismissable) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("play_billing_dialog_dismiss")
                ) {
                    Text("Close", color = StudioColors.TextSoft)
                }
            }
        }
    )
}
