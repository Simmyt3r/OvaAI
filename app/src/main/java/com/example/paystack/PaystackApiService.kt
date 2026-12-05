package com.example.paystack

import androidx.annotation.Keep
import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

@Keep
data class PaystackMetadata(
    @SerializedName("user_id") val userId: String,
    @SerializedName("tier") val tier: String,
    @SerializedName("billing_cycle") val billingCycle: String
)

@Keep
data class PaystackInitializeRequest(
    @SerializedName("email") val email: String,
    @SerializedName("amount") val amount: Long,
    @SerializedName("currency") val currency: String = "NGN",
    @SerializedName("reference") val reference: String,
    @SerializedName("callback_url") val callbackUrl: String,
    @SerializedName("metadata") val metadata: PaystackMetadata
)

@Keep
data class PaystackInitializeData(
    @SerializedName("authorization_url") val authorizationUrl: String?,
    @SerializedName("access_code") val accessCode: String?,
    @SerializedName("reference") val reference: String?
)

@Keep
data class PaystackInitializeResponse(
    @SerializedName("status") val status: Boolean,
    @SerializedName("message") val message: String?,
    @SerializedName("data") val data: PaystackInitializeData?
)

@Keep
data class PaystackVerifyData(
    @SerializedName("status") val status: String?,
    @SerializedName("reference") val reference: String?,
    @SerializedName("amount") val amount: Long?,
    @SerializedName("currency") val currency: String?,
    @SerializedName("channel") val channel: String?,
    @SerializedName("gateway_response") val gatewayResponse: String?,
    @SerializedName("metadata") val metadata: JsonElement? = null
)

@Keep
data class PaystackVerifyResponse(
    @SerializedName("status") val status: Boolean,
    @SerializedName("message") val message: String?,
    @SerializedName("data") val data: PaystackVerifyData?
)

interface PaystackApiService {
    @POST("transaction/initialize")
    suspend fun initializeTransaction(
        @Header("Authorization") authorization: String,
        @Body body: PaystackInitializeRequest
    ): Response<PaystackInitializeResponse>

    @GET("transaction/verify/{reference}")
    suspend fun verifyTransaction(
        @Header("Authorization") authorization: String,
        @Path("reference") reference: String
    ): Response<PaystackVerifyResponse>
}
