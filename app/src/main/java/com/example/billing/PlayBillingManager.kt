package com.example.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.example.model.BillingCycle
import com.example.model.PlayBillingCatalog
import com.example.model.PlayBillingConnectionStatus
import com.example.model.PlayBillingOffer
import com.example.model.SubscriptionTier
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ActivePlayPurchase(
    val tier: SubscriptionTier,
    val cycle: BillingCycle,
    val productId: String,
    val basePlanId: String,
    val orderId: String?,
    val purchaseToken: String,
    val purchaseTimeMillis: Long,
    val isAcknowledged: Boolean,
    val isAutoRenewing: Boolean,
    val referenceId: String,
    val formattedAmount: String,
    val amountMicros: Long,
    val currency: String
)

sealed interface PlayPurchaseEvent {
    data class VerifiedPurchase(
        val purchase: ActivePlayPurchase,
        val fromRestore: Boolean
    ) : PlayPurchaseEvent

    data class PendingPurchase(
        val tier: SubscriptionTier,
        val cycle: BillingCycle,
        val orderId: String?
    ) : PlayPurchaseEvent

    data object UserCanceled : PlayPurchaseEvent

    data class Error(
        val tier: SubscriptionTier?,
        val cycle: BillingCycle?,
        val message: String,
        val productsNotConfigured: Boolean = false
    ) : PlayPurchaseEvent

    data object NoActiveSubscriptionsToRestore : PlayPurchaseEvent
}

class PlayBillingManager(
    context: Context,
    private val backendUrlProvider: () -> String = { "" },
    private val idTokenProvider: suspend () -> String? = {
        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
    },
    private val httpClient: OkHttpClient = createDefaultHttpClient()
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _connectionStatus =
        MutableStateFlow<PlayBillingConnectionStatus>(PlayBillingConnectionStatus.Connecting)
    val connectionStatus: StateFlow<PlayBillingConnectionStatus> = _connectionStatus.asStateFlow()

    private val _offers =
        MutableStateFlow<Map<Pair<SubscriptionTier, BillingCycle>, PlayBillingOffer>>(emptyMap())
    val offers: StateFlow<Map<Pair<SubscriptionTier, BillingCycle>, PlayBillingOffer>> =
        _offers.asStateFlow()

    private val _activePurchases = MutableStateFlow<List<ActivePlayPurchase>>(emptyList())
    val activePurchases: StateFlow<List<ActivePlayPurchase>> = _activePurchases.asStateFlow()

    private val _events = MutableSharedFlow<PlayPurchaseEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PlayPurchaseEvent> = _events.asSharedFlow()

    private val cachedProductDetails = mutableMapOf<String, ProductDetails>()
    private var pendingSelectedTier: SubscriptionTier? = null
    private var pendingSelectedCycle: BillingCycle? = null
    private var reconnectAttempt = 0
    private var isDestroyed = false

    val isUsingBackendVerifier: Boolean
        get() = isValidBackendUrl(backendUrlProvider())

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .build()

    fun connectAndRefresh() {
        if (isDestroyed) return
        if (billingClient.isReady) {
            scope.launch {
                querySubscriptionsCatalog()
                refreshActivePurchases(userInitiatedRestore = false)
            }
            return
        }

        _connectionStatus.value = PlayBillingConnectionStatus.Connecting
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (isDestroyed) return
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    reconnectAttempt = 0
                    scope.launch {
                        querySubscriptionsCatalog()
                        refreshActivePurchases(userInitiatedRestore = false)
                    }
                } else {
                    val reason = friendlyBillingError(billingResult)
                    Log.w(TAG, "Billing setup failed (${billingResult.responseCode}): ${billingResult.debugMessage}")
                    _connectionStatus.value = PlayBillingConnectionStatus.Unavailable(reason)
                }
            }

            override fun onBillingServiceDisconnected() {
                if (isDestroyed) return
                val delayMillis = (1500L * (reconnectAttempt + 1)).coerceAtMost(8000L)
                reconnectAttempt++
                scope.launch {
                    delay(delayMillis)
                    if (!isDestroyed && !billingClient.isReady) {
                        connectAndRefresh()
                    }
                }
            }
        })
    }

    private suspend fun querySubscriptionsCatalog() {
        val productList = PlayBillingCatalog.subscriptionProductIds.map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        val result = billingClient.queryProductDetails(params)
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            val reason = friendlyBillingError(result.billingResult)
            Log.w(TAG, "queryProductDetails failed: ${result.billingResult.debugMessage}")
            _connectionStatus.value = PlayBillingConnectionStatus.Unavailable(reason)
            return
        }

        val detailsList = result.productDetailsList.orEmpty()
        cachedProductDetails.clear()
        val offerMap = mutableMapOf<Pair<SubscriptionTier, BillingCycle>, PlayBillingOffer>()

        for (details in detailsList) {
            cachedProductDetails[details.productId] = details
            val tier = PlayBillingCatalog.tierForProductId(details.productId) ?: continue
            val subOffers = details.subscriptionOfferDetails.orEmpty()

            for (cycle in BillingCycle.entries) {
                val targetBasePlan = PlayBillingCatalog.basePlanIdFor(cycle)
                val matchingOffer = subOffers.firstOrNull {
                    it.basePlanId.equals(targetBasePlan, ignoreCase = true)
                } ?: if (subOffers.size == 1 && cycle == BillingCycle.MONTHLY) {
                    subOffers.firstOrNull()
                } else {
                    null
                }

                val recurringPhase = matchingOffer?.pricingPhases?.pricingPhaseList?.lastOrNull()
                if (matchingOffer != null && recurringPhase != null) {
                    offerMap[tier to cycle] = PlayBillingOffer(
                        tier = tier,
                        cycle = cycle,
                        productId = details.productId,
                        basePlanId = matchingOffer.basePlanId,
                        offerToken = matchingOffer.offerToken,
                        formattedPrice = recurringPhase.formattedPrice,
                        priceAmountMicros = recurringPhase.priceAmountMicros,
                        priceCurrencyCode = recurringPhase.priceCurrencyCode
                    )
                }
            }
        }

        _offers.value = offerMap
        val missingProducts = PlayBillingCatalog.subscriptionProductIds.filter { it !in cachedProductDetails }
        _connectionStatus.value = if (offerMap.isEmpty() || missingProducts.size == PlayBillingCatalog.subscriptionProductIds.size) {
            PlayBillingConnectionStatus.ProductsNotConfigured(missingProducts)
        } else {
            PlayBillingConnectionStatus.Ready
        }
    }

    suspend fun launchSubscriptionPurchase(
        activity: Activity,
        tier: SubscriptionTier,
        cycle: BillingCycle,
        firebaseUid: String
    ): Result<Unit> {
        if (tier == SubscriptionTier.FREE) {
            return Result.failure(IllegalArgumentException("Free plan does not require Google Play checkout."))
        }

        if (!billingClient.isReady) {
            connectAndRefresh()
            delay(500L)
        }
        if (!billingClient.isReady) {
            return Result.failure(
                IllegalStateException(
                    "Google Play Billing is not ready on this device yet. Check Play Store sign-in and internet connection."
                )
            )
        }

        if (_offers.value[tier to cycle] == null) {
            querySubscriptionsCatalog()
        }

        val offer = _offers.value[tier to cycle]
        val productDetails = offer?.let { cachedProductDetails[it.productId] }
        if (offer == null || productDetails == null) {
            val expectedProductId = PlayBillingCatalog.productIdFor(tier) ?: "ovaai_${tier.id}"
            val expectedBasePlan = PlayBillingCatalog.basePlanIdFor(cycle)
            return Result.failure(
                IllegalStateException(
                    "Google Play subscription \"$expectedProductId\" ($expectedBasePlan) is not published on this store track yet. Upload to Play Internal Testing and activate base plans in Play Console."
                )
            )
        }

        pendingSelectedTier = tier
        pendingSelectedCycle = cycle

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)
            .setOfferToken(offer.offerToken)
            .build()

        val flowBuilder = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .setObfuscatedAccountId(sha256Hex(firebaseUid).take(64))

        val existingDifferentSub = _activePurchases.value.firstOrNull {
            it.productId != offer.productId
        }
        if (existingDifferentSub != null) {
            flowBuilder.setSubscriptionUpdateParams(
                BillingFlowParams.SubscriptionUpdateParams.newBuilder()
                    .setOldPurchaseToken(existingDifferentSub.purchaseToken)
                    .setSubscriptionReplacementMode(
                        BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.WITH_TIME_PRORATION
                    )
                    .build()
            )
        }

        val launchResult = billingClient.launchBillingFlow(activity, flowBuilder.build())
        return if (launchResult.responseCode == BillingClient.BillingResponseCode.OK) {
            Result.success(Unit)
        } else {
            pendingSelectedTier = null
            pendingSelectedCycle = null
            Result.failure(IllegalStateException(friendlyBillingError(launchResult)))
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases.isNullOrEmpty()) return
                scope.launch {
                    for (purchase in purchases) {
                        processPurchase(purchase, fromRestore = false)
                    }
                }
            }

            BillingClient.BillingResponseCode.USER_CANCELED -> {
                pendingSelectedTier = null
                pendingSelectedCycle = null
                _events.tryEmit(PlayPurchaseEvent.UserCanceled)
            }

            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                scope.launch {
                    refreshActivePurchases(userInitiatedRestore = true)
                }
            }

            else -> {
                val tier = pendingSelectedTier
                val cycle = pendingSelectedCycle
                pendingSelectedTier = null
                pendingSelectedCycle = null
                _events.tryEmit(
                    PlayPurchaseEvent.Error(
                        tier = tier,
                        cycle = cycle,
                        message = friendlyBillingError(billingResult)
                    )
                )
            }
        }
    }

    suspend fun refreshActivePurchases(userInitiatedRestore: Boolean) {
        if (!billingClient.isReady) {
            if (userInitiatedRestore) {
                _events.tryEmit(
                    PlayPurchaseEvent.Error(
                        tier = null,
                        cycle = null,
                        message = "Google Play Billing service is unavailable on this device."
                    )
                )
            }
            return
        }

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        val result = billingClient.queryPurchasesAsync(params)
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            if (userInitiatedRestore) {
                _events.tryEmit(
                    PlayPurchaseEvent.Error(
                        tier = null,
                        cycle = null,
                        message = friendlyBillingError(result.billingResult)
                    )
                )
            }
            return
        }

        val purchases = result.purchasesList
        if (purchases.isEmpty()) {
            _activePurchases.value = emptyList()
            if (userInitiatedRestore) {
                _events.tryEmit(PlayPurchaseEvent.NoActiveSubscriptionsToRestore)
            }
            return
        }

        val mapped = mutableListOf<ActivePlayPurchase>()
        for (purchase in purchases) {
            val active = processPurchase(purchase, fromRestore = true)
            if (active != null) mapped.add(active)
        }
        _activePurchases.value = mapped
    }

    private suspend fun processPurchase(
        purchase: Purchase,
        fromRestore: Boolean
    ): ActivePlayPurchase? {
        val productId = purchase.products.firstOrNull().orEmpty()
        val resolvedTier = PlayBillingCatalog.tierForProductId(productId)
            ?: pendingSelectedTier
            ?: return null
        val resolvedCycle = inferCycleForPurchase(productId, resolvedTier)
        val offer = _offers.value[resolvedTier to resolvedCycle]

        when (purchase.purchaseState) {
            Purchase.PurchaseState.PENDING -> {
                _events.tryEmit(
                    PlayPurchaseEvent.PendingPurchase(
                        tier = resolvedTier,
                        cycle = resolvedCycle,
                        orderId = purchase.orderId
                    )
                )
                return null
            }

            Purchase.PurchaseState.PURCHASED -> {
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    val ackResult = billingClient.acknowledgePurchase(ackParams)
                    if (ackResult.responseCode != BillingClient.BillingResponseCode.OK) {
                        Log.w(TAG, "acknowledgePurchase failed: ${ackResult.debugMessage}")
                        _events.tryEmit(
                            PlayPurchaseEvent.Error(
                                tier = resolvedTier,
                                cycle = resolvedCycle,
                                message = "Purchase succeeded, but Google Play acknowledgement failed (${friendlyBillingError(ackResult)}). Tap Restore Purchases."
                            )
                        )
                        return null
                    }
                }

                val referenceId = buildSafeReferenceId(purchase.orderId, purchase.purchaseToken)
                val activePurchase = ActivePlayPurchase(
                    tier = resolvedTier,
                    cycle = resolvedCycle,
                    productId = productId.ifBlank { PlayBillingCatalog.productIdFor(resolvedTier) ?: "ovaai_${resolvedTier.id}" },
                    basePlanId = offer?.basePlanId ?: PlayBillingCatalog.basePlanIdFor(resolvedCycle),
                    orderId = purchase.orderId,
                    purchaseToken = purchase.purchaseToken,
                    purchaseTimeMillis = purchase.purchaseTime,
                    isAcknowledged = true,
                    isAutoRenewing = purchase.isAutoRenewing,
                    referenceId = referenceId,
                    formattedAmount = offer?.formattedPrice.orEmpty(),
                    amountMicros = offer?.priceAmountMicros ?: 0L,
                    currency = offer?.priceCurrencyCode ?: "NGN"
                )

                val currentList = _activePurchases.value.filterNot { it.purchaseToken == activePurchase.purchaseToken }
                _activePurchases.value = currentList + activePurchase

                pendingSelectedTier = null
                pendingSelectedCycle = null

                _events.tryEmit(
                    PlayPurchaseEvent.VerifiedPurchase(
                        purchase = activePurchase,
                        fromRestore = fromRestore
                    )
                )
                return activePurchase
            }

            else -> return null
        }
    }

    private fun inferCycleForPurchase(productId: String, tier: SubscriptionTier): BillingCycle {
        if (productId.endsWith("_yearly")) return BillingCycle.YEARLY
        if (productId.endsWith("_monthly")) return BillingCycle.MONTHLY
        if (pendingSelectedTier == tier && pendingSelectedCycle != null) {
            return pendingSelectedCycle!!
        }
        return BillingCycle.MONTHLY
    }

    suspend fun verifyWithBackendIfConfigured(purchase: ActivePlayPurchase): Result<Boolean> =
        withContext(Dispatchers.IO) {
            val baseUrl = backendUrlProvider().trim().trimEnd('/')
            if (!isValidBackendUrl(baseUrl)) {
                return@withContext Result.success(false)
            }
            try {
                val idToken = idTokenProvider()?.takeIf { it.isNotBlank() }
                    ?: return@withContext Result.failure(
                        IllegalStateException("Sign in again before verifying your Google Play subscription.")
                    )

                val json = JSONObject()
                    .put("productId", purchase.productId)
                    .put("basePlanId", purchase.basePlanId)
                    .put("purchaseToken", purchase.purchaseToken)
                    .put("orderId", purchase.orderId ?: "")
                    .put("reference", purchase.referenceId)
                    .put("tier", purchase.tier.id)
                    .put("billingCycle", purchase.cycle.id)
                    .put("amountMicros", purchase.amountMicros)
                    .put("currency", purchase.currency)
                    .put("formattedAmount", purchase.formattedAmount)
                    .put("isAutoRenewing", purchase.isAutoRenewing)

                val req = Request.Builder()
                    .url("$baseUrl/verifyGooglePlayPurchase")
                    .addHeader("Authorization", "Bearer $idToken")
                    .post(json.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                httpClient.newCall(req).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val errMsg = runCatching {
                            JSONObject(rawBody).optString("error").takeIf { it.isNotBlank() }
                        }.getOrNull() ?: "Backend verification failed (${response.code})."
                        return@withContext Result.failure(IllegalStateException(errMsg))
                    }
                    Result.success(true)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    fun buildManageSubscriptionIntent(activeTier: SubscriptionTier?): Intent {
        val productId = activeTier?.let { PlayBillingCatalog.productIdFor(it) }
        val url = if (productId != null) {
            Uri.Builder()
                .scheme("https")
                .authority("play.google.com")
                .path("store/account/subscriptions")
                .appendQueryParameter("sku", productId)
                .appendQueryParameter("package", appContext.packageName)
                .build()
        } else {
            Uri.parse("https://play.google.com/store/account/subscriptions")
        }
        return Intent(Intent.ACTION_VIEW, url)
    }

    fun destroy() {
        isDestroyed = true
        scope.cancel()
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    private fun friendlyBillingError(result: BillingResult): String {
        val debug = result.debugMessage.takeIf { it.isNotBlank() }
        return when (result.responseCode) {
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ->
                "Google Play Billing is unavailable on this device (ensure Play Store is signed in and up to date)."
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.NETWORK_ERROR ->
                "Unable to reach Google Play. Check your internet connection and try again."
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE ->
                "This subscription plan is not yet active in Google Play Console."
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED ->
                "You already own this subscription on Google Play. Restoring your plan…"
            BillingClient.BillingResponseCode.DEVELOPER_ERROR ->
                debug ?: "Play Billing configuration mismatch. Verify app signing and Play Console product IDs."
            BillingClient.BillingResponseCode.USER_CANCELED ->
                "Purchase cancelled."
            else -> debug ?: "Google Play Billing error (${result.responseCode})."
        }
    }

    private fun buildSafeReferenceId(orderId: String?, purchaseToken: String): String {
        val cleanOrder = orderId
            ?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            ?.trim('_')
            ?.takeIf { it.length >= 6 }
        if (cleanOrder != null) {
            return "GP_${cleanOrder}".take(120)
        }
        return "GP_${sha256Hex(purchaseToken).take(24)}"
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "PlayBillingManager"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun isValidBackendUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return false
            val uri = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return false
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase()?.trimEnd('.')?.takeIf { it.isNotEmpty() } ?: return false
            if (host == "localhost" ||
                host.endsWith(".localhost") ||
                host.endsWith(".local") ||
                host.endsWith(".internal")
            ) {
                return false
            }
            if (isPrivateOrLoopbackIpLiteral(host)) return false
            return true
        }

        private fun isPrivateOrLoopbackIpLiteral(host: String): Boolean {
            val unbracketed = host.removePrefix("[").removeSuffix("]")
            if (unbracketed == "::1" || unbracketed == "::" || unbracketed.startsWith("fe80:") ||
                unbracketed.startsWith("fc") || unbracketed.startsWith("fd")
            ) {
                return true
            }
            val octets = unbracketed.split('.')
            if (octets.size != 4) return false
            val nums = octets.map { it.toIntOrNull() ?: return false }
            if (nums.any { it !in 0..255 }) return false
            val (a, b) = nums[0] to nums[1]
            return a == 0 ||
                a == 10 ||
                a == 127 ||
                (a == 100 && b in 64..127) ||
                (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168)
        }

        private fun createDefaultHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()
        }
    }
}
