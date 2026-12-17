package com.example.data.remote

import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class VirtualAccountRequest(
    val gateway: String, // "PAYSTACK" or "MONNIFY"
    val fullName: String,
    val email: String,
    val phoneNumber: String,
)

@JsonClass(generateAdapter = true)
data class VirtualAccountResponse(
    val success: Boolean,
    val gateway: String,
    val bankName: String,
    val accountNumber: String,
    val accountName: String,
    val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class InitializeFundingRequest(
    val gateway: String, // "PAYSTACK" or "MONNIFY"
    val channel: String, // "DEBIT_CARD" or "USSD" or "BANK_TRANSFER_DVA"
    val amountKobo: Long,
    val email: String,
    val reference: String,
)

@JsonClass(generateAdapter = true)
data class InitializeFundingResponse(
    val success: Boolean,
    val reference: String,
    val authorizationUrl: String? = null,
    val ussdCode: String? = null,
    val status: String = "PENDING",
    val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class VerifyPaymentRequest(
    val gateway: String,
    val reference: String,
)

@JsonClass(generateAdapter = true)
data class VerifyPaymentResponse(
    val success: Boolean,
    val verified: Boolean,
    val amountKobo: Long,
    val newBalanceKobo: Long? = null,
    val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class VerifyCustomerBillRequest(
    val provider: String, // "VTPASS" or "CLUBKONNECT"
    val serviceCode: String, // e.g. "ikeja-electric", "dstv"
    val billersCode: String, // meter number or smartcard number
    val variationType: String? = null, // "prepaid" or "postpaid"
)

@JsonClass(generateAdapter = true)
data class VerifyCustomerBillResponse(
    val success: Boolean,
    val customerName: String,
    val address: String? = null,
    val currentBouquet: String? = null,
    val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class VtuPurchaseRequest(
    val requestId: String,
    val category: String,
    val serviceCode: String,
    val planCode: String,
    val beneficiary: String,
    val amountKobo: Long,
    val provider: String,
)

@JsonClass(generateAdapter = true)
data class VtuPurchaseResponse(
    val success: Boolean,
    val reference: String,
    val status: String,
    val tokenOrPin: String? = null,
    val message: String? = null,
)

interface VtuBackendApi {
    @POST("api/wallet/virtual-account")
    suspend fun generateVirtualAccount(
        @Header("Authorization") bearerToken: String,
        @Body request: VirtualAccountRequest,
    ): VirtualAccountResponse

    @POST("api/wallet/initialize-payment")
    suspend fun initializeFunding(
        @Header("Authorization") bearerToken: String,
        @Body request: InitializeFundingRequest,
    ): InitializeFundingResponse

    @POST("api/wallet/verify-payment")
    suspend fun verifyPayment(
        @Header("Authorization") bearerToken: String,
        @Body request: VerifyPaymentRequest,
    ): VerifyPaymentResponse

    @POST("api/vtu/verify-bill-customer")
    suspend fun verifyBillCustomer(
        @Header("Authorization") bearerToken: String,
        @Body request: VerifyCustomerBillRequest,
    ): VerifyCustomerBillResponse

    @POST("api/vtu/purchase")
    suspend fun executePurchase(
        @Header("Authorization") bearerToken: String,
        @Body request: VtuPurchaseRequest,
    ): VtuPurchaseResponse
}

object VtuApiClient {
    val isBackendConfigured: Boolean
        get() = BuildConfig.VTU_BACKEND_URL.isNotBlank()

    fun create(): VtuBackendApi? {
        val baseUrl = BuildConfig.VTU_BACKEND_URL.trim()
        if (baseUrl.isBlank()) return null
        val normalizedUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        return Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(VtuBackendApi::class.java)
    }
}
