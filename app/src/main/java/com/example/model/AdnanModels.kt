package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ServiceCategory(val label: String) {
    DATA("Data Bundles"),
    AIRTIME("Airtime"),
    ELECTRICITY("Electricity"),
    CABLE_TV("Cable TV"),
    EXAM_PIN("Exam PINs"),
    EDUCATION("Education"),
    WALLET_FUNDING("Wallet Funding");

    companion object {
        fun fromRaw(raw: String?): ServiceCategory =
            entries.firstOrNull { it.name == raw } ?: DATA
    }
}

enum class VtuServiceTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ServiceCategory,
    val billerCode: String,
) {
    MTN_DATA("mtn_data", "MTN Data", "SME, Gifting & CG", ServiceCategory.DATA, "MTN"),
    AIRTEL_DATA("airtel_data", "Airtel Data", "Fast 4G/5G plans", ServiceCategory.DATA, "AIRTEL"),
    GLO_DATA("glo_data", "Glo Data", "Mega data bundles", ServiceCategory.DATA, "GLO"),
    NINE_MOBILE_DATA("9mobile_data", "9mobile Data", "Affordable bundles", ServiceCategory.DATA, "9MOBILE"),
    AIRTIME("airtime", "Airtime", "Instant VTU top-up", ServiceCategory.AIRTIME, "AIRTIME"),
    ELECTRICITY("electricity", "Electricity", "Prepaid & Postpaid", ServiceCategory.ELECTRICITY, "ELECTRICITY"),
    DSTV("dstv", "DStv", "Compact, Confam & more", ServiceCategory.CABLE_TV, "DSTV"),
    GOTV("gotv", "GOtv", "Jolli, Max & Supa", ServiceCategory.CABLE_TV, "GOTV"),
    STARTIMES("startimes", "Startimes", "Nova, Basic & Smart", ServiceCategory.CABLE_TV, "STARTIMES"),
    EXAM_PINS("exam_pins", "Exam PINs", "WAEC, NECO & JAMB", ServiceCategory.EXAM_PIN, "EXAM_PIN"),
    EDUCATION("education", "Education", "Transcripts & e-Learning", ServiceCategory.EDUCATION, "EDUCATION"),
}

@Keep
@IgnoreExtraProperties
data class CustomerAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val walletBalanceKobo: Long = 0L,
    val totalFundedKobo: Long = 0L,
    val totalSpentKobo: Long = 0L,
    val virtualAccountBank: String = "",
    val virtualAccountNumber: String = "",
    val virtualAccountName: String = "",
    val virtualAccountProvider: String = "UNASSIGNED",
    val phoneVerified: Boolean = false,
    val accountStatus: String = "ACTIVE",
    val transactionPinHash: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CustomerNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val notifType: String = "SYSTEM",
    val unread: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VtuTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reference: String = "",
    val category: String = "DATA",
    val serviceCode: String = "",
    val title: String = "",
    val beneficiary: String = "",
    val provider: String = "VTPASS",
    val amountKobo: Long = 0L,
    val feeKobo: Long = 0L,
    val balanceBeforeKobo: Long = 0L,
    val balanceAfterKobo: Long = 0L,
    val txType: String = "DEBIT",
    val status: String = "SUCCESS",
    val tokenOrPin: String? = null,
    val receiptNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WalletLedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reference: String = "",
    val entryType: String = "CREDIT",
    val channel: String = "BANK_TRANSFER_DVA",
    val gateway: String = "PAYSTACK",
    val amountKobo: Long = 0L,
    val balanceBeforeKobo: Long = 0L,
    val balanceAfterKobo: Long = 0L,
    val narration: String = "",
    val verified: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ServicePlan(
    @DocumentId val id: String = "",
    val category: String = "DATA",
    val networkOrBiller: String = "MTN",
    val planCode: String = "",
    val name: String = "",
    val validity: String = "30 Days",
    val costPriceKobo: Long = 0L,
    val sellingPriceKobo: Long = 0L,
    val provider: String = "VTPASS",
    val active: Boolean = true,
    val sortOrder: Long = 1L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ServiceProviderConfig(
    @DocumentId val id: String = "",
    val code: String = "VTPASS",
    val displayName: String = "",
    val category: String = "VTU",
    val active: Boolean = true,
    val priority: Long = 1L,
    val healthStatus: String = "OPERATIONAL",
    val webhookEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SupportComplaint(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerEmail: String = "",
    val transactionRef: String = "",
    val subject: String = "",
    val description: String = "",
    val status: String = "OPEN",
    val adminReply: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetPath: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
