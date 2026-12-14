package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SubscriptionTier(
    val id: String,
    val displayName: String,
    val weeklyLimit: Int?,
    val monthlyPriceNgn: Int,
    val quotaLabel: String
) {
    FREE(
        id = "free",
        displayName = "Free",
        weeklyLimit = 1,
        monthlyPriceNgn = 0,
        quotaLabel = "1 photo / week · refreshes weekly"
    ),
    PADI(
        id = "padi",
        displayName = "Padi",
        weeklyLimit = 10,
        monthlyPriceNgn = 150,
        quotaLabel = "10 photos / week · refreshes weekly"
    ),
    FAMILY(
        id = "family",
        displayName = "Family",
        weeklyLimit = 30,
        monthlyPriceNgn = 300,
        quotaLabel = "30 photos / week · refreshes weekly"
    ),
    ROYAL(
        id = "royal",
        displayName = "Royal",
        weeklyLimit = null,
        monthlyPriceNgn = 1000,
        quotaLabel = "Unlimited photos"
    );

    fun yearlyTotalNgn(): Int = (monthlyPriceNgn * 12 * 93) / 100

    fun yearlySavingsNgn(): Int = (monthlyPriceNgn * 12) - yearlyTotalNgn()

    fun priceNgn(cycle: BillingCycle): Int = when (cycle) {
        BillingCycle.MONTHLY -> monthlyPriceNgn
        BillingCycle.YEARLY -> yearlyTotalNgn()
    }

    fun priceKobo(cycle: BillingCycle): Long = priceNgn(cycle).toLong() * 100L

    fun estimatedMonthlyEquivalentNgn(cycle: BillingCycle): Int = when (cycle) {
        BillingCycle.MONTHLY -> monthlyPriceNgn
        BillingCycle.YEARLY -> yearlyTotalNgn() / 12
    }

    companion object {
        fun fromId(raw: String?): SubscriptionTier =
            entries.firstOrNull { it.id == raw } ?: FREE
    }
}

enum class BillingCycle(
    val id: String,
    val label: String
) {
    MONTHLY("monthly", "Monthly"),
    YEARLY("yearly", "Yearly (7% off)");

    companion object {
        fun fromId(raw: String?): BillingCycle =
            entries.firstOrNull { it.id == raw } ?: MONTHLY
    }
}

object PlayBillingCatalog {
    const val PRODUCT_PADI = "ovaai_padi"
    const val PRODUCT_FAMILY = "ovaai_family"
    const val PRODUCT_ROYAL = "ovaai_royal"

    const val BASE_PLAN_MONTHLY = "monthly"
    const val BASE_PLAN_YEARLY = "yearly"

    val subscriptionProductIds: List<String> = listOf(
        PRODUCT_PADI,
        PRODUCT_FAMILY,
        PRODUCT_ROYAL
    )

    fun productIdFor(tier: SubscriptionTier): String? = when (tier) {
        SubscriptionTier.FREE -> null
        SubscriptionTier.PADI -> PRODUCT_PADI
        SubscriptionTier.FAMILY -> PRODUCT_FAMILY
        SubscriptionTier.ROYAL -> PRODUCT_ROYAL
    }

    fun basePlanIdFor(cycle: BillingCycle): String = when (cycle) {
        BillingCycle.MONTHLY -> BASE_PLAN_MONTHLY
        BillingCycle.YEARLY -> BASE_PLAN_YEARLY
    }

    fun tierForProductId(productId: String): SubscriptionTier? = when {
        productId == PRODUCT_PADI || productId.startsWith("${PRODUCT_PADI}_") -> SubscriptionTier.PADI
        productId == PRODUCT_FAMILY || productId.startsWith("${PRODUCT_FAMILY}_") -> SubscriptionTier.FAMILY
        productId == PRODUCT_ROYAL || productId.startsWith("${PRODUCT_ROYAL}_") -> SubscriptionTier.ROYAL
        else -> null
    }
}

data class PlayBillingOffer(
    val tier: SubscriptionTier,
    val cycle: BillingCycle,
    val productId: String,
    val basePlanId: String,
    val offerToken: String,
    val formattedPrice: String,
    val priceAmountMicros: Long,
    val priceCurrencyCode: String
)

sealed interface PlayBillingConnectionStatus {
    data object Connecting : PlayBillingConnectionStatus
    data object Ready : PlayBillingConnectionStatus
    data class ProductsNotConfigured(val missingProductIds: List<String>) : PlayBillingConnectionStatus
    data class Unavailable(val reason: String) : PlayBillingConnectionStatus
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val tier: String = SubscriptionTier.FREE.id,
    val billingCycle: String = BillingCycle.MONTHLY.id,
    val subscriptionStatus: String = "active",
    val accountStatus: String = "active",
    val autoRenewEnabled: Boolean = true,
    val subscriptionExpiresAt: Timestamp? = null,
    val lastPaymentReference: String? = null,
    val weeklyUsedCount: Long = 0L,
    val referralCode: String = "",
    val referredByUid: String? = null,
    val referredByCode: String? = null,
    val referralCount: Long = 0L,
    val referralQualified: Boolean = false,
    val lifetimeAccess: Boolean = false,
    val lifetimeSource: String? = null,
    @ServerTimestamp val weekStartedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val subscriptionTier: SubscriptionTier
        get() = SubscriptionTier.fromId(tier)

    val activeBillingCycle: BillingCycle
        get() = BillingCycle.fromId(billingCycle)

    val isPaidPlan: Boolean
        get() = subscriptionTier != SubscriptionTier.FREE

    val isSuspended: Boolean
        get() = accountStatus == "suspended"

    val hasLifetimeAccess: Boolean
        get() = lifetimeAccess || referralCount >= LIFETIME_REFERRAL_GOAL

    val referralProgressFraction: Float
        get() = (referralCount.toFloat() / LIFETIME_REFERRAL_GOAL.toFloat()).coerceIn(0f, 1f)

    fun isWeekExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val startMillis = weekStartedAt?.toDate()?.time ?: return false
        return nowMillis - startMillis >= WEEK_MILLIS
    }

    fun effectiveWeeklyUsed(nowMillis: Long = System.currentTimeMillis()): Int {
        if (isWeekExpired(nowMillis)) return 0
        return weeklyUsedCount.coerceAtLeast(0L).toInt()
    }

    fun remainingWeeklyQuota(nowMillis: Long = System.currentTimeMillis()): Int? {
        if (hasLifetimeAccess) return null
        val limit = subscriptionTier.weeklyLimit ?: return null
        return (limit - effectiveWeeklyUsed(nowMillis)).coerceAtLeast(0)
    }

    fun daysUntilReset(nowMillis: Long = System.currentTimeMillis()): Int {
        val startMillis = weekStartedAt?.toDate()?.time ?: return 7
        val elapsed = (nowMillis - startMillis).coerceAtLeast(0L)
        if (elapsed >= WEEK_MILLIS) return 0
        val remainingMillis = WEEK_MILLIS - elapsed
        return ((remainingMillis + DAY_MILLIS - 1L) / DAY_MILLIS).toInt().coerceIn(1, 7)
    }

    companion object {
        const val DAY_MILLIS = 24L * 60L * 60L * 1000L
        const val WEEK_MILLIS = 7L * DAY_MILLIS
        const val LIFETIME_REFERRAL_GOAL = 100L
    }
}

@Keep
@IgnoreExtraProperties
data class ReferralClaim(
    @DocumentId val referredUid: String = "",
    val referredEmail: String = "",
    val referredName: String = "",
    val referrerUid: String = "",
    val referralCode: String = "",
    val status: String = "pending",
    val subscribedTier: String? = null,
    val qualifiedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasSubscribed: Boolean
        get() = status == "subscribed"

    val subscribedTierDisplayName: String?
        get() = subscribedTier?.takeIf { it.isNotBlank() }?.let { SubscriptionTier.fromId(it).displayName }
}

@Keep
@IgnoreExtraProperties
data class BatchHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val filterName: String = FilterPreset.Warm.label,
    val strengthPercent: Long = 72L,
    val exposure: Double = 0.0,
    val contrast: Double = 0.0,
    val warmth: Double = 0.0,
    val saturation: Double = 0.0,
    val vignette: Double = 0.0,
    val filenameTemplate: String = FilenameTemplate.NUMBERED.id,
    val watermarkEnabled: Boolean = false,
    val photoCount: Long = 1L,
    val fullResolution: Boolean = false,
    val exportAction: String = "processed",
    val photoNames: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAdjustments(): FilterAdjustments = FilterAdjustments(
        exposure = exposure.toFloat().coerceIn(-0.5f, 0.5f),
        contrast = contrast.toFloat().coerceIn(-0.4f, 0.4f),
        warmth = warmth.toFloat().coerceIn(-0.5f, 0.5f),
        saturation = saturation.toFloat().coerceIn(-0.5f, 0.5f),
        vignette = vignette.toFloat().coerceIn(0f, 0.8f)
    )
}

@Keep
@IgnoreExtraProperties
data class SavedFilterPreset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val filterName: String = FilterPreset.Warm.label,
    val strengthPercent: Long = 72L,
    val exposure: Double = 0.0,
    val contrast: Double = 0.0,
    val warmth: Double = 0.0,
    val saturation: Double = 0.0,
    val vignette: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAdjustments(): FilterAdjustments = FilterAdjustments(
        exposure = exposure.toFloat().coerceIn(-0.5f, 0.5f),
        contrast = contrast.toFloat().coerceIn(-0.4f, 0.4f),
        warmth = warmth.toFloat().coerceIn(-0.5f, 0.5f),
        saturation = saturation.toFloat().coerceIn(-0.5f, 0.5f),
        vignette = vignette.toFloat().coerceIn(0f, 0.8f)
    )
}

@Keep
@IgnoreExtraProperties
data class PaymentReceipt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reference: String = "",
    val tier: String = SubscriptionTier.PADI.id,
    val billingCycle: String = BillingCycle.MONTHLY.id,
    val amountKobo: Long = 0L,
    val amountMicros: Long = 0L,
    val formattedAmount: String = "",
    val currency: String = "NGN",
    val channel: String = "google_play",
    val productId: String = "",
    val orderId: String = "",
    val purchaseToken: String = "",
    val status: String = "success",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun displayAmountLabel(): String {
        if (formattedAmount.isNotBlank()) return formattedAmount
        if (amountMicros > 0L && currency.isNotBlank()) {
            return runCatching {
                val format = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.getDefault())
                format.currency = java.util.Currency.getInstance(currency)
                format.format(amountMicros / 1_000_000.0)
            }.getOrElse {
                "$currency ${String.format(java.util.Locale.US, "%.2f", amountMicros / 1_000_000.0)}"
            }
        }
        val ngn = (amountKobo / 100L).toInt()
        val intFmt = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US)
        return "₦${intFmt.format(ngn)}"
    }

    fun channelDisplayLabel(): String = when (channel.lowercase()) {
        "google_play", "google_play_billing" -> "GOOGLE PLAY"
        else -> channel.uppercase()
    }
}

@Keep
@IgnoreExtraProperties
data class AdminMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val grantedByUid: String = "",
    val grantedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetUserId: String = "",
    val targetEmail: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioGlobalConfig(
    val announcementText: String = "",
    val maintenanceMode: Boolean = false,
    val subscriptionsEnabled: Boolean = false,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AdminDashboardMetrics(
    val totalUsers: Int = 0,
    val uniqueUsersCount: Int = 0,
    val duplicateAccountCount: Int = 0,
    val duplicateEmails: Set<String> = emptySet(),
    val paidSubscribers: Int = 0,
    val freeUsers: Int = 0,
    val padiUsers: Int = 0,
    val familyUsers: Int = 0,
    val royalUsers: Int = 0,
    val lifetimeUsers: Int = 0,
    val estimatedMrrNgn: Int = 0,
    val weeklyPhotosProcessed: Int = 0,
    val suspendedUsers: Int = 0,
    val renewalPausedOrPastDue: Int = 0
) {
    companion object {
        fun fromUsers(users: List<UserAccount>): AdminDashboardMetrics {
            var padi = 0
            var family = 0
            var royal = 0
            var free = 0
            var lifetime = 0
            var mrr = 0
            var weeklyPhotos = 0
            var suspended = 0
            var attention = 0

            val emailCounts = users
                .mapNotNull { account ->
                    account.email.trim().lowercase().takeIf { it.isNotBlank() }
                }
                .groupingBy { it }
                .eachCount()
            val duplicateEmails = emailCounts.filterValues { it > 1 }.keys
            val duplicateCount = emailCounts.values.filter { it > 1 }.sumOf { it - 1 }

            for (u in users) {
                if (u.isSuspended) suspended++
                if (u.hasLifetimeAccess) lifetime++
                if (u.isPaidPlan && (!u.autoRenewEnabled || u.subscriptionStatus != "active")) {
                    attention++
                }
                weeklyPhotos += u.effectiveWeeklyUsed()
                when (u.subscriptionTier) {
                    SubscriptionTier.FREE -> free++
                    SubscriptionTier.PADI -> {
                        padi++
                        if (!u.isSuspended) mrr += SubscriptionTier.PADI.estimatedMonthlyEquivalentNgn(u.activeBillingCycle)
                    }
                    SubscriptionTier.FAMILY -> {
                        family++
                        if (!u.isSuspended) mrr += SubscriptionTier.FAMILY.estimatedMonthlyEquivalentNgn(u.activeBillingCycle)
                    }
                    SubscriptionTier.ROYAL -> {
                        royal++
                        if (!u.isSuspended) mrr += SubscriptionTier.ROYAL.estimatedMonthlyEquivalentNgn(u.activeBillingCycle)
                    }
                }
            }

            return AdminDashboardMetrics(
                totalUsers = users.size,
                uniqueUsersCount = (users.size - duplicateCount).coerceAtLeast(0),
                duplicateAccountCount = duplicateCount,
                duplicateEmails = duplicateEmails,
                paidSubscribers = padi + family + royal,
                freeUsers = free,
                padiUsers = padi,
                familyUsers = family,
                royalUsers = royal,
                lifetimeUsers = lifetime,
                estimatedMrrNgn = mrr,
                weeklyPhotosProcessed = weeklyPhotos,
                suspendedUsers = suspended,
                renewalPausedOrPastDue = attention
            )
        }
    }
}

sealed interface PlayBillingCheckoutState {
    data object Idle : PlayBillingCheckoutState

    data class Launching(
        val tier: SubscriptionTier,
        val cycle: BillingCycle
    ) : PlayBillingCheckoutState

    data class Verifying(
        val tier: SubscriptionTier,
        val cycle: BillingCycle,
        val message: String
    ) : PlayBillingCheckoutState

    data class Pending(
        val tier: SubscriptionTier,
        val cycle: BillingCycle,
        val orderId: String?
    ) : PlayBillingCheckoutState

    data class Failed(
        val tier: SubscriptionTier,
        val cycle: BillingCycle,
        val message: String,
        val productsNotConfigured: Boolean = false
    ) : PlayBillingCheckoutState
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
