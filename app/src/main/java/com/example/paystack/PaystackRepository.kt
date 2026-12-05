package com.example.paystack

import android.net.Uri
import com.example.BuildConfig
import com.example.model.BillingCycle
import com.example.model.SubscriptionTier
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.UUID
import java.util.concurrent.TimeUnit

data class PaystackInitializedCheckout(
    val reference: String,
    val authorizationUrl: String,
    val amountNgn: Int,
    val amountKobo: Long
)

data class PaystackVerifiedTransaction(
    val reference: String,
    val amountKobo: Long,
    val channel: String,
    val handledByBackend: Boolean = false
)

class PaystackRepository(
    private val apiService: PaystackApiService = createDefaultService(),
    private val httpClient: OkHttpClient = createDefaultHttpClient(),
    private val backendUrlProvider: () -> String = { "" },
    private val idTokenProvider: suspend () -> String? = {
        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
    },
    private val secretKeyProvider: () -> String = { BuildConfig.PAYSTACK_SECRET_KEY }
) {

    val isUsingBackendProxy: Boolean
        get() = isValidBackendProxyUrl(backendUrlProvider())

    fun isConfigured(): Boolean = isUsingBackendProxy || hasValidDirectSecretKey()

    private fun hasValidDirectSecretKey(): Boolean {
        val key = secretKeyProvider().trim()
        return key.isNotEmpty() &&
            key != DEFAULT_PLACEHOLDER &&
            key.startsWith("sk_")
    }

    suspend fun initializeTransaction(
        userId: String,
        email: String,
        tier: SubscriptionTier,
        cycle: BillingCycle
    ): Result<PaystackInitializedCheckout> = withContext(Dispatchers.IO) {
        try {
            require(tier != SubscriptionTier.FREE) { "Free plan does not require payment." }
            require(email.isNotBlank() && email.contains("@")) {
                "A valid Google account email is required for Paystack checkout."
            }

            if (isUsingBackendProxy) {
                return@withContext initializeViaBackendProxy(email, tier, cycle)
            }

            val secretKey = requireConfiguredKey()
            val amountNgn = tier.priceNgn(cycle)
            val amountKobo = tier.priceKobo(cycle)
            require(amountKobo > 0L) { "Invalid payment amount." }

            val shortToken = UUID.randomUUID().toString().replace("-", "").take(8)
            val reference = "BFS_${System.currentTimeMillis()}_$shortToken"

            val request = PaystackInitializeRequest(
                email = email.trim(),
                amount = amountKobo,
                currency = "NGN",
                reference = reference,
                callbackUrl = CALLBACK_URL,
                metadata = PaystackMetadata(
                    userId = userId,
                    tier = tier.id,
                    billingCycle = cycle.id
                )
            )

            val response = apiService.initializeTransaction("Bearer $secretKey", request)
            if (!response.isSuccessful) {
                val errorText = parseErrorMessage(response.errorBody()?.string())
                    ?: "Paystack initialization failed (${response.code()})."
                return@withContext Result.failure(IllegalStateException(errorText))
            }

            val body = response.body()
            val data = body?.data
            val rawAuthUrl = data?.authorizationUrl
            if (body?.status != true || rawAuthUrl.isNullOrBlank()) {
                return@withContext Result.failure(
                    IllegalStateException(body?.message ?: "Paystack did not return a checkout URL.")
                )
            }

            require(isTrustedPaystackCheckoutUrl(rawAuthUrl)) {
                "Untrusted Paystack checkout URL returned."
            }

            val finalReference = data.reference?.takeIf { SAFE_REF_REGEX.matches(it) } ?: reference
            Result.success(
                PaystackInitializedCheckout(
                    reference = finalReference,
                    authorizationUrl = rawAuthUrl,
                    amountNgn = amountNgn,
                    amountKobo = amountKobo
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun verifyTransaction(
        userId: String,
        reference: String,
        tier: SubscriptionTier,
        cycle: BillingCycle,
        expectedAmountKobo: Long
    ): Result<PaystackVerifiedTransaction> = withContext(Dispatchers.IO) {
        try {
            require(SAFE_REF_REGEX.matches(reference)) { "Invalid transaction reference." }

            if (isUsingBackendProxy) {
                return@withContext verifyViaBackendProxy(reference, tier, cycle, expectedAmountKobo)
            }

            val secretKey = requireConfiguredKey()
            val response = apiService.verifyTransaction("Bearer $secretKey", reference)
            if (!response.isSuccessful) {
                val errorText = parseErrorMessage(response.errorBody()?.string())
                    ?: "Could not verify payment (${response.code()})."
                return@withContext Result.failure(IllegalStateException(errorText))
            }

            val body = response.body()
            val data = body?.data
            if (body?.status != true || data == null) {
                return@withContext Result.failure(
                    IllegalStateException(body?.message ?: "Verification response was empty.")
                )
            }

            val txStatus = data.status?.lowercase().orEmpty()
            if (txStatus != "success") {
                val hint = data.gatewayResponse?.takeIf { it.isNotBlank() }
                    ?: "Payment status is '$txStatus'. Finish checkout and try verifying again."
                return@withContext Result.failure(IllegalStateException(hint))
            }

            if (!data.currency.equals("NGN", ignoreCase = true)) {
                return@withContext Result.failure(
                    IllegalStateException("Unexpected payment currency: ${data.currency ?: "unknown"}.")
                )
            }

            val paidAmount = data.amount ?: 0L
            if (paidAmount < expectedAmountKobo) {
                return@withContext Result.failure(
                    IllegalStateException("Paid amount did not match the selected plan price.")
                )
            }

            if (data.reference != reference) {
                return@withContext Result.failure(
                    IllegalStateException("Verified Paystack reference mismatch.")
                )
            }

            val metaObj = data.metadata?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@withContext Result.failure(
                    IllegalStateException("Transaction ownership metadata is missing.")
                )
            val metaUserId = metaObj.get("user_id")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
                .orEmpty()
            if (userId.isBlank() || metaUserId != userId) {
                return@withContext Result.failure(
                    IllegalStateException("Transaction does not belong to the signed-in user.")
                )
            }
            val metaTier = metaObj.get("tier")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
            if (!metaTier.isNullOrBlank() && metaTier != tier.id) {
                return@withContext Result.failure(
                    IllegalStateException("Transaction plan does not match your selection.")
                )
            }
            val metaCycle = metaObj.get("billing_cycle")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
            if (!metaCycle.isNullOrBlank() && metaCycle != cycle.id) {
                return@withContext Result.failure(
                    IllegalStateException("Transaction billing cycle does not match your selection.")
                )
            }

            val channel = data.channel
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.take(40)
                ?: "card"

            Result.success(
                PaystackVerifiedTransaction(
                    reference = reference,
                    amountKobo = expectedAmountKobo,
                    channel = channel,
                    handledByBackend = false
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun updateRenewalViaProxyIfEnabled(autoRenewEnabled: Boolean): Result<Boolean> =
        withContext(Dispatchers.IO) {
            if (!isUsingBackendProxy) return@withContext Result.success(false)
            try {
                val baseUrl = backendUrlProvider().trim().trimEnd('/')
                require(isValidBackendProxyUrl(baseUrl)) { "Invalid backend proxy URL." }
                val token = idTokenProvider()?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Google session expired. Sign in again.")
                val payload = JSONObject().put("autoRenewEnabled", autoRenewEnabled).toString()
                val req = Request.Builder()
                    .url("$baseUrl/updateSubscriptionRenewal")
                    .addHeader("Authorization", "Bearer $token")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                httpClient.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        val errMsg = parseJsonError(res.body?.string()) ?: "Failed to update renewal (${res.code})"
                        return@withContext Result.failure(IllegalStateException(errMsg))
                    }
                }
                Result.success(true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    private suspend fun initializeViaBackendProxy(
        email: String,
        tier: SubscriptionTier,
        cycle: BillingCycle
    ): Result<PaystackInitializedCheckout> {
        val baseUrl = backendUrlProvider().trim().trimEnd('/')
        require(isValidBackendProxyUrl(baseUrl)) { "Invalid backend proxy URL." }
        val token = idTokenProvider()?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Sign in again to start Paystack checkout."))
        val payload = JSONObject()
            .put("tier", tier.id)
            .put("billingCycle", cycle.id)
            .put("email", email.trim())
            .toString()

        val req = Request.Builder()
            .url("$baseUrl/initializePaystackCheckout")
            .addHeader("Authorization", "Bearer $token")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val err = parseJsonError(raw) ?: "Backend checkout init failed (${res.code})."
                return@use Result.failure(IllegalStateException(err))
            }
            val json = JSONObject(raw)
            val reference = json.optString("reference")
            val authUrl = json.optString("authorizationUrl")
            val amountNgn = json.optInt("amountNgn", tier.priceNgn(cycle))
            val amountKobo = json.optLong("amountKobo", tier.priceKobo(cycle))

            if (!SAFE_REF_REGEX.matches(reference) || !isTrustedPaystackCheckoutUrl(authUrl)) {
                return@use Result.failure(IllegalStateException("Invalid checkout URL returned by backend."))
            }
            Result.success(
                PaystackInitializedCheckout(
                    reference = reference,
                    authorizationUrl = authUrl,
                    amountNgn = amountNgn,
                    amountKobo = amountKobo
                )
            )
        }
    }

    private suspend fun verifyViaBackendProxy(
        reference: String,
        tier: SubscriptionTier,
        cycle: BillingCycle,
        expectedAmountKobo: Long
    ): Result<PaystackVerifiedTransaction> {
        val baseUrl = backendUrlProvider().trim().trimEnd('/')
        require(isValidBackendProxyUrl(baseUrl)) { "Invalid backend proxy URL." }
        val token = idTokenProvider()?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Sign in again to verify your payment."))
        val payload = JSONObject()
            .put("reference", reference)
            .put("tier", tier.id)
            .put("billingCycle", cycle.id)
            .toString()

        val req = Request.Builder()
            .url("$baseUrl/verifyPaystackPayment")
            .addHeader("Authorization", "Bearer $token")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val err = parseJsonError(raw) ?: "Payment verification failed (${res.code})."
                return@use Result.failure(IllegalStateException(err))
            }
            val json = JSONObject(raw)
            val channel = json.optString("channel", "card").ifBlank { "card" }.take(40)
            Result.success(
                PaystackVerifiedTransaction(
                    reference = reference,
                    amountKobo = expectedAmountKobo,
                    channel = channel,
                    handledByBackend = true
                )
            )
        }
    }

    private fun requireConfiguredKey(): String {
        val key = secretKeyProvider().trim()
        if (key.isEmpty() || key == DEFAULT_PLACEHOLDER || !key.startsWith("sk_")) {
            throw IllegalStateException(
                "Configure a Paystack Cloud Function URL or add PAYSTACK_SECRET_KEY in AI Studio Secrets."
            )
        }
        return key
    }

    private fun parseErrorMessage(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return try {
            JSONObject(raw).optString("message").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseJsonError(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return try {
            val json = JSONObject(raw)
            json.optString("error").takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val BASE_URL = "https://api.paystack.co/"
        const val CALLBACK_URL = "https://batchfilter.studio/paystack/callback"
        private const val DEFAULT_PLACEHOLDER = "PAYSTACK_SECRET_KEY_DEFAULT_VALUE"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val SAFE_REF_REGEX = Regex("^[a-zA-Z0-9_\\-]{6,128}$")

        fun isValidBackendProxyUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return false
            val parsed = Uri.parse(trimmed)
            if (!parsed.scheme.equals("https", ignoreCase = true)) return false
            if (!parsed.userInfo.isNullOrEmpty()) return false
            val host = parsed.host?.lowercase()?.trim()?.trimEnd('.') ?: return false
            if (host.isEmpty() || isDisallowedPrivateOrLocalHost(host)) return false
            return true
        }

        private fun isDisallowedPrivateOrLocalHost(host: String): Boolean {
            if (host == "localhost" ||
                host.endsWith(".localhost") ||
                host.endsWith(".local") ||
                host == "::1" ||
                host == "[::1]" ||
                host == "0.0.0.0" ||
                host == "127.0.0.1"
            ) {
                return true
            }
            val ipv4Match = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$").matchEntire(host)
            if (ipv4Match != null) {
                val a = ipv4Match.groupValues[1].toIntOrNull() ?: return true
                val b = ipv4Match.groupValues[2].toIntOrNull() ?: return true
                if (a == 10 || a == 127 || a == 0) return true
                if (a == 169 && b == 254) return true
                if (a == 192 && b == 168) return true
                if (a == 172 && b in 16..31) return true
            }
            return false
        }

        fun isTrustedPaystackCheckoutUrl(url: String): Boolean {
            val parsed = Uri.parse(url)
            if (!parsed.scheme.equals("https", ignoreCase = true)) return false
            val host = parsed.host?.lowercase() ?: return false
            return host == "paystack.com" ||
                host.endsWith(".paystack.com") ||
                host == "paystack.co" ||
                host.endsWith(".paystack.co")
        }

        fun isCallbackRedirectUrl(url: String): Boolean {
            val parsed = Uri.parse(url)
            return parsed.scheme.equals("https", ignoreCase = true) &&
                parsed.host.equals("batchfilter.studio", ignoreCase = true) &&
                parsed.path?.startsWith("/paystack/callback") == true
        }

        private fun createDefaultHttpClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build()

        private fun createDefaultService(): PaystackApiService {
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(createDefaultHttpClient())
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(PaystackApiService::class.java)
        }
    }
}
