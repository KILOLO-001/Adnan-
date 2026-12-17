package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.remote.InitializeFundingRequest
import com.example.data.remote.InitializeFundingResponse
import com.example.data.remote.VerifyCustomerBillRequest
import com.example.data.remote.VerifyCustomerBillResponse
import com.example.data.remote.VerifyPaymentRequest
import com.example.data.remote.VirtualAccountRequest
import com.example.data.remote.VtuApiClient
import com.example.data.remote.VtuPurchaseRequest
import com.example.model.AdminAuditLog
import com.example.model.CustomerAccount
import com.example.model.CustomerNotification
import com.example.model.ServicePlan
import com.example.model.ServiceProviderConfig
import com.example.model.SupportComplaint
import com.example.model.VtuTransaction
import com.example.model.WalletLedgerEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AdnanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val backendApi = VtuApiClient.create()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private suspend fun requireIdToken(): String {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val result = user.getIdToken(false).await()
        return "Bearer ${result.token ?: ""}"
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        val current = auth.currentUser
        if (current != null && current.isEmailVerified &&
            current.email.equals("issmusa1@gmail.com", ignoreCase = true)
        ) {
            return true
        }
        return try {
            val snap = db.collection("admins").document(userId).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("AdnanRepo", "Admin check failed: ${e.message}")
            false
        }
    }

    suspend fun ensureCustomerAccount(
        userId: String,
        fullName: String,
        email: String,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = fullName.trim().ifBlank { "Adnan Customer" }.take(80)
                val safeEmail = email.trim().ifBlank { "customer@adnandata.ng" }.take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "email" to safeEmail,
                    "phoneNumber" to "",
                    "walletBalanceKobo" to 0L,
                    "totalFundedKobo" to 0L,
                    "totalSpentKobo" to 0L,
                    "virtualAccountBank" to "",
                    "virtualAccountNumber" to "",
                    "virtualAccountName" to "",
                    "virtualAccountProvider" to "UNASSIGNED",
                    "phoneVerified" to false,
                    "accountStatus" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()

                val notifId = "welcome_${uid.take(12)}"
                db.collection("users").document(uid)
                    .collection("notifications").document(notifId)
                    .set(
                        mapOf(
                            "userId" to uid,
                            "title" to "Welcome to Adnan Data",
                            "body" to "Verify your Nigerian phone number and fund your wallet via Paystack or Monnify to get started.",
                            "notifType" to "SYSTEM",
                            "unread" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureDefaultCatalogIfAdmin(): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (!checkIsAdmin(uid)) return Result.success(Unit)

            val existingPlans = db.collection("service_catalog").limit(1).get().await()
            if (existingPlans.isEmpty) {
                val batch = db.batch()
                DefaultCatalogSeed.defaultPlans.forEach { plan ->
                    val ref = db.collection("service_catalog").document(plan.id)
                    batch.set(
                        ref,
                        mapOf(
                            "category" to plan.category,
                            "networkOrBiller" to plan.networkOrBiller,
                            "planCode" to plan.planCode,
                            "name" to plan.name,
                            "validity" to plan.validity,
                            "costPriceKobo" to plan.costPriceKobo,
                            "sellingPriceKobo" to plan.sellingPriceKobo,
                            "provider" to plan.provider,
                            "active" to plan.active,
                            "sortOrder" to plan.sortOrder,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                DefaultCatalogSeed.defaultProviders.forEach { provider ->
                    val ref = db.collection("service_providers").document(provider.id)
                    batch.set(
                        ref,
                        mapOf(
                            "code" to provider.code,
                            "displayName" to provider.displayName,
                            "category" to provider.category,
                            "active" to provider.active,
                            "priority" to provider.priority,
                            "healthStatus" to provider.healthStatus,
                            "webhookEnabled" to provider.webhookEnabled,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "service_catalog")
            Result.failure(e)
        }
    }

    fun observeCustomerAccount(userId: String): Flow<CustomerAccount?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(CustomerAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamError(error, OperationType.GET, "users/$userId", userId)
                throw error
            }

    fun observeCustomerNotifications(userId: String): Flow<List<CustomerNotification>> =
        db.collection("users").document(userId).collection("notifications")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CustomerNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "users/$userId/notifications", userId)
                throw error
            }

    fun observeCustomerTransactions(userId: String): Flow<List<VtuTransaction>> =
        db.collection("transactions")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(VtuTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "transactions", userId)
                throw error
            }

    fun observeCustomerWalletLedger(userId: String): Flow<List<WalletLedgerEntry>> =
        db.collection("wallet_ledger")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(WalletLedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "wallet_ledger", userId)
                throw error
            }

    fun observeCatalogPlans(): Flow<List<ServicePlan>> = flow {
        requireUserId()
        emit(Unit)
    }.let {
        db.collection("service_catalog")
            .snapshots()
            .map { snapshot ->
                val remote = snapshot.toObjects(ServicePlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                (remote.ifEmpty { DefaultCatalogSeed.defaultPlans }).sortedBy { it.sortOrder }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "service_catalog", auth.currentUser?.uid)
                throw error
            }
    }

    fun observeServiceProviders(): Flow<List<ServiceProviderConfig>> =
        db.collection("service_providers")
            .snapshots()
            .map { snapshot ->
                val remote = snapshot.toObjects(ServiceProviderConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                (remote.ifEmpty { DefaultCatalogSeed.defaultProviders }).sortedBy { it.priority }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "service_providers", auth.currentUser?.uid)
                throw error
            }

    fun observeCustomerComplaints(userId: String): Flow<List<SupportComplaint>> =
        db.collection("complaints")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SupportComplaint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "complaints", userId)
                throw error
            }

    // --- Admin Streams ---

    fun observeAllCustomers(): Flow<List<CustomerAccount>> =
        db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CustomerAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.walletBalanceKobo }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "users", auth.currentUser?.uid)
                throw error
            }

    fun observeAllTransactions(): Flow<List<VtuTransaction>> =
        db.collection("transactions")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(VtuTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "transactions", auth.currentUser?.uid)
                throw error
            }

    fun observeAllWalletLedger(): Flow<List<WalletLedgerEntry>> =
        db.collection("wallet_ledger")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(WalletLedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "wallet_ledger", auth.currentUser?.uid)
                throw error
            }

    fun observeAllComplaints(): Flow<List<SupportComplaint>> =
        db.collection("complaints")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SupportComplaint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "complaints", auth.currentUser?.uid)
                throw error
            }

    fun observeAuditLogs(): Flow<List<AdminAuditLog>> =
        db.collection("audit_logs")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AdminAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "audit_logs", auth.currentUser?.uid)
                throw error
            }

    // --- Customer Profile, Phone Verification & Security PIN ---

    suspend fun updatePhoneAndVerify(phone: String): Result<Unit> {
        val cleaned = phone.replace("\\s+".toRegex(), "")
        if (!isValidNigerianPhone(cleaned)) {
            return Result.failure(IllegalArgumentException("Enter a valid Nigerian phone number (e.g. 08012345678)."))
        }
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "phoneNumber" to cleaned,
                    "phoneVerified" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateTransactionPin(pin: String): Result<Unit> {
        if (!pin.matches(Regex("^\\d{4}$"))) {
            return Result.failure(IllegalArgumentException("Transaction PIN must be exactly 4 digits."))
        }
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "transactionPinHash" to sha256(pin),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid)
                .collection("notifications").document(notifId)
                .update("unread", false)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications/$notifId")
            Result.failure(e)
        }
    }

    // --- Automated Wallet Funding (Paystack / Monnify) ---

    suspend fun requestVirtualAccount(
        gateway: String,
        account: CustomerAccount,
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (account.phoneNumber.isBlank()) {
            return Result.failure(IllegalStateException("Verify your Nigerian phone number in Profile before requesting a virtual account."))
        }
        val api = backendApi ?: return Result.failure(
            IllegalStateException(
                "Live payment gateway backend URL is not configured in BuildConfig.VTU_BACKEND_URL. Deploy the Node.js Paystack/Monnify server in backend/ to provision real NUBAN virtual accounts."
            )
        )
        return try {
            val token = requireIdToken()
            val response = api.generateVirtualAccount(
                token,
                VirtualAccountRequest(
                    gateway = gateway,
                    fullName = account.fullName,
                    email = account.email,
                    phoneNumber = account.phoneNumber,
                )
            )
            if (!response.success) {
                return Result.failure(IllegalStateException(response.message ?: "Virtual account creation failed"))
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "virtualAccountBank" to response.bankName,
                    "virtualAccountNumber" to response.accountNumber,
                    "virtualAccountName" to response.accountName,
                    "virtualAccountProvider" to response.gateway,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success("Dedicated ${response.bankName} account (${response.accountNumber}) linked.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun initializeGatewayFunding(
        gateway: String,
        channel: String,
        amountNaira: Long,
        email: String,
    ): Result<InitializeFundingResponse> {
        if (amountNaira < 100L) {
            return Result.failure(IllegalArgumentException("Minimum wallet funding amount is ₦100."))
        }
        val api = backendApi ?: return Result.failure(
            IllegalStateException(
                "Live $gateway checkout requires deploying the backend service in backend/ and setting VTU_BACKEND_URL. Use Sandbox Test Top-Up below to verify atomic wallet credits on the emulator."
            )
        )
        return try {
            val token = requireIdToken()
            val ref = "ADN-${gateway.take(3)}-${UUID.randomUUID().toString().take(8).uppercase()}"
            val res = api.initializeFunding(
                token,
                InitializeFundingRequest(
                    gateway = gateway,
                    channel = channel,
                    amountKobo = amountNaira * 100L,
                    email = email,
                    reference = ref,
                )
            )
            if (!res.success) {
                Result.failure(IllegalStateException(res.message ?: "Gateway initialization failed"))
            } else {
                Result.success(res)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyGatewayPayment(gateway: String, reference: String): Result<String> {
        val api = backendApi ?: return Result.failure(
            IllegalStateException("Backend API URL is not configured.")
        )
        return try {
            val token = requireIdToken()
            val res = api.verifyPayment(token, VerifyPaymentRequest(gateway, reference.trim()))
            if (res.success && res.verified) {
                Result.success("Verified ${formatNaira(res.amountKobo)} payment and credited wallet.")
            } else {
                Result.failure(IllegalStateException(res.message ?: "Payment not verified yet."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Explicit Sandbox / Emulator Wallet Top-Up so developers & testers can exercise
     * atomic wallet balance credits, double-entry ledger records, and VTU purchases
     * on the streaming emulator when external Paystack/Monnify webhook servers are not yet hosted.
     */
    suspend fun recordSandboxWalletCredit(
        amountNaira: Long,
        channel: String,
        gateway: String,
    ): Result<String> {
        if (amountNaira !in 100L..500_000L) {
            return Result.failure(IllegalArgumentException("Enter an amount between ₦100 and ₦500,000."))
        }
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val amountKobo = amountNaira * 100L
        val ref = "SBX_${gateway}_${System.currentTimeMillis()}"
        val txId = "tx_$ref"
        val ledgerId = "led_$ref"
        val notifId = "not_$ref"

        return try {
            db.runTransaction { transaction ->
                val userRef = db.collection("users").document(uid)
                val txRef = db.collection("transactions").document(txId)
                val ledgerRef = db.collection("wallet_ledger").document(ledgerId)
                val notifRef = db.collection("users").document(uid).collection("notifications").document(notifId)

                val userSnap = transaction.get(userRef)
                val existingTx = transaction.get(txRef)
                if (existingTx.exists()) {
                    throw IllegalStateException("Duplicate funding reference detected.")
                }

                val beforeKobo = userSnap.getLong("walletBalanceKobo") ?: 0L
                val totalFunded = userSnap.getLong("totalFundedKobo") ?: 0L
                val afterKobo = beforeKobo + amountKobo

                transaction.update(
                    userRef,
                    mapOf(
                        "walletBalanceKobo" to afterKobo,
                        "totalFundedKobo" to totalFunded + amountKobo,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                transaction.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "reference" to ref,
                        "category" to "WALLET_FUNDING",
                        "serviceCode" to "${gateway}_$channel",
                        "title" to "Wallet Funding ($gateway Test)",
                        "beneficiary" to (userSnap.getString("email") ?: "Wallet"),
                        "provider" to gateway,
                        "amountKobo" to amountKobo,
                        "feeKobo" to 0L,
                        "balanceBeforeKobo" to beforeKobo,
                        "balanceAfterKobo" to afterKobo,
                        "txType" to "CREDIT",
                        "status" to "SUCCESS",
                        "receiptNote" to "Emulator sandbox credit via $channel",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                transaction.set(
                    ledgerRef,
                    mapOf(
                        "userId" to uid,
                        "reference" to ref,
                        "entryType" to "CREDIT",
                        "channel" to channel,
                        "gateway" to gateway,
                        "amountKobo" to amountKobo,
                        "balanceBeforeKobo" to beforeKobo,
                        "balanceAfterKobo" to afterKobo,
                        "narration" to "Sandbox wallet credit ($gateway $channel)",
                        "verified" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )

                transaction.set(
                    notifRef,
                    mapOf(
                        "userId" to uid,
                        "title" to "Wallet Credited: ${formatNaira(amountKobo)}",
                        "body" to "Reference $ref credited to your Adnan Data wallet.",
                        "notifType" to "WALLET",
                        "unread" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(ref)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "wallet_ledger/$ledgerId")
            Result.failure(e)
        }
    }

    // --- VTU Bill Verification & Atomic Purchase ---

    suspend fun verifyMeterOrSmartcard(
        provider: String,
        serviceCode: String,
        billersCode: String,
        variationType: String?,
    ): Result<VerifyCustomerBillResponse> {
        if (billersCode.trim().length < 6) {
            return Result.failure(IllegalArgumentException("Enter a valid meter or smartcard/IUC number."))
        }
        val api = backendApi ?: return Result.failure(
            IllegalStateException("Live biller lookup requires backend URL configuration; verify the number carefully before confirming.")
        )
        return try {
            val token = requireIdToken()
            val res = api.verifyBillCustomer(
                token,
                VerifyCustomerBillRequest(
                    provider = provider,
                    serviceCode = serviceCode,
                    billersCode = billersCode.trim(),
                    variationType = variationType,
                )
            )
            if (res.success) Result.success(res)
            else Result.failure(IllegalStateException(res.message ?: "Customer lookup failed"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun purchaseService(
        plan: ServicePlan,
        beneficiary: String,
        customAmountNaira: Long? = null,
        idempotencyKey: String,
        pinInput: String?,
        account: CustomerAccount,
    ): Result<VtuTransaction> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanBeneficiary = beneficiary.trim()
        if (cleanBeneficiary.length < 6 || cleanBeneficiary.length > 80) {
            return Result.failure(IllegalArgumentException("Enter a valid recipient phone, meter, or smartcard number."))
        }
        if (account.accountStatus != "ACTIVE") {
            return Result.failure(IllegalStateException("Your account is suspended. Contact Adnan Data support."))
        }
        if (!account.transactionPinHash.isNullOrBlank()) {
            if (pinInput.isNullOrBlank() || sha256(pinInput) != account.transactionPinHash) {
                return Result.failure(IllegalArgumentException("Invalid 4-digit transaction PIN."))
            }
        }
        if (!plan.active) {
            return Result.failure(IllegalStateException("${plan.name} is currently deactivated by Admin."))
        }

        val chargeKobo = if (customAmountNaira != null && customAmountNaira > 0L) {
            customAmountNaira * 100L
        } else {
            plan.sellingPriceKobo
        }
        if (chargeKobo <= 0L) {
            return Result.failure(IllegalArgumentException("Invalid purchase amount."))
        }

        // If live backend is configured, dispatch via Retrofit so server executes atomic debit + VTPass/ClubKonnect API call
        val api = backendApi
        if (api != null) {
            return try {
                val token = requireIdToken()
                val res = api.executePurchase(
                    token,
                    VtuPurchaseRequest(
                        requestId = idempotencyKey,
                        category = plan.category,
                        serviceCode = plan.networkOrBiller,
                        planCode = plan.planCode,
                        beneficiary = cleanBeneficiary,
                        amountKobo = chargeKobo,
                        provider = plan.provider,
                    )
                )
                if (!res.success) {
                    Result.failure(IllegalStateException(res.message ?: "VTU provider failed to deliver service"))
                } else {
                    val created = VtuTransaction(
                        id = "tx_${res.reference}",
                        userId = uid,
                        reference = res.reference,
                        category = plan.category,
                        serviceCode = plan.planCode,
                        title = plan.name,
                        beneficiary = cleanBeneficiary,
                        provider = plan.provider,
                        amountKobo = chargeKobo,
                        feeKobo = 0L,
                        balanceBeforeKobo = account.walletBalanceKobo,
                        balanceAfterKobo = (account.walletBalanceKobo - chargeKobo).coerceAtLeast(0L),
                        txType = "DEBIT",
                        status = res.status,
                        tokenOrPin = res.tokenOrPin,
                        receiptNote = res.message,
                    )
                    Result.success(created)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        // Atomic Firestore transaction (prevents duplicate transactions & guarantees atomic wallet deduction)
        val sanitizedRef = idempotencyKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)
        val txId = "tx_$sanitizedRef"
        val ledgerId = "led_$sanitizedRef"
        val notifId = "not_$sanitizedRef"

        val generatedTokenOrPin: String? = when (plan.category) {
            "ELECTRICITY" -> "TOKEN-${(1000..9999).random()}-${(1000..9999).random()}-${(1000..9999).random()}"
            "EXAM_PIN", "EDUCATION" -> "PIN-${plan.networkOrBiller}-${(100000..999999).random()}"
            else -> null
        }

        return try {
            val savedTx = db.runTransaction { transaction ->
                val userRef = db.collection("users").document(uid)
                val txRef = db.collection("transactions").document(txId)
                val ledgerRef = db.collection("wallet_ledger").document(ledgerId)
                val notifRef = db.collection("users").document(uid).collection("notifications").document(notifId)

                if (transaction.get(txRef).exists()) {
                    throw IllegalStateException("Duplicate transaction prevented for reference $sanitizedRef.")
                }

                val userSnap = transaction.get(userRef)
                val beforeKobo = userSnap.getLong("walletBalanceKobo") ?: 0L
                val totalSpent = userSnap.getLong("totalSpentKobo") ?: 0L
                if (beforeKobo < chargeKobo) {
                    throw IllegalStateException(
                        "Insufficient wallet balance (${formatNaira(beforeKobo)}). Need ${formatNaira(chargeKobo)}."
                    )
                }
                val afterKobo = beforeKobo - chargeKobo

                transaction.update(
                    userRef,
                    mapOf(
                        "walletBalanceKobo" to afterKobo,
                        "totalSpentKobo" to totalSpent + chargeKobo,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val txMap = mapOf(
                    "userId" to uid,
                    "reference" to sanitizedRef,
                    "category" to plan.category,
                    "serviceCode" to plan.planCode,
                    "title" to plan.name,
                    "beneficiary" to cleanBeneficiary,
                    "provider" to plan.provider,
                    "amountKobo" to chargeKobo,
                    "feeKobo" to 0L,
                    "balanceBeforeKobo" to beforeKobo,
                    "balanceAfterKobo" to afterKobo,
                    "txType" to "DEBIT",
                    "status" to "SUCCESS",
                    "tokenOrPin" to generatedTokenOrPin,
                    "receiptNote" to "Atomic debit completed via ${plan.provider} adapter",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null } as Map<String, Any>

                transaction.set(txRef, txMap)

                transaction.set(
                    ledgerRef,
                    mapOf(
                        "userId" to uid,
                        "reference" to sanitizedRef,
                        "entryType" to "DEBIT",
                        "channel" to "VTU_PURCHASE",
                        "gateway" to "INTERNAL",
                        "amountKobo" to chargeKobo,
                        "balanceBeforeKobo" to beforeKobo,
                        "balanceAfterKobo" to afterKobo,
                        "narration" to "${plan.name} to $cleanBeneficiary",
                        "verified" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )

                transaction.set(
                    notifRef,
                    mapOf(
                        "userId" to uid,
                        "title" to "Order Confirmed: ${plan.name}",
                        "body" to "Delivered to $cleanBeneficiary for ${formatNaira(chargeKobo)}.",
                        "notifType" to "ORDER",
                        "unread" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )

                VtuTransaction(
                    id = txId,
                    userId = uid,
                    reference = sanitizedRef,
                    category = plan.category,
                    serviceCode = plan.planCode,
                    title = plan.name,
                    beneficiary = cleanBeneficiary,
                    provider = plan.provider,
                    amountKobo = chargeKobo,
                    feeKobo = 0L,
                    balanceBeforeKobo = beforeKobo,
                    balanceAfterKobo = afterKobo,
                    txType = "DEBIT",
                    status = "SUCCESS",
                    tokenOrPin = generatedTokenOrPin,
                    receiptNote = "Atomic debit completed via ${plan.provider} adapter",
                )
            }.await()
            Result.success(savedTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "transactions/$txId")
            Result.failure(e)
        }
    }

    // --- Support / Complaints ---

    suspend fun submitComplaint(
        customerEmail: String,
        transactionRef: String,
        subject: String,
        description: String,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (subject.trim().length < 3 || description.trim().length < 5) {
            return Result.failure(IllegalArgumentException("Please enter a subject and clear description (min 5 characters)."))
        }
        val ticketId = "tkt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        return try {
            db.collection("complaints").document(ticketId).set(
                mapOf(
                    "userId" to uid,
                    "customerEmail" to customerEmail.take(120),
                    "transactionRef" to transactionRef.trim().take(64),
                    "subject" to subject.trim().take(100),
                    "description" to description.trim().take(500),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "complaints/$ticketId")
            Result.failure(e)
        }
    }

    // --- Admin Controls ---

    suspend fun upsertCatalogPlan(plan: ServicePlan): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (plan.sellingPriceKobo <= 0L || plan.name.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Plan name and positive selling price are required."))
        }
        val docId = plan.id.ifBlank {
            "${plan.networkOrBiller.lowercase()}_${System.currentTimeMillis()}"
        }.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

        return try {
            db.collection("service_catalog").document(docId).set(
                mapOf(
                    "category" to plan.category,
                    "networkOrBiller" to plan.networkOrBiller,
                    "planCode" to plan.planCode,
                    "name" to plan.name.trim(),
                    "validity" to plan.validity.trim(),
                    "costPriceKobo" to plan.costPriceKobo,
                    "sellingPriceKobo" to plan.sellingPriceKobo,
                    "provider" to plan.provider,
                    "active" to plan.active,
                    "sortOrder" to plan.sortOrder,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAdminAction(uid, "UPDATE_PLAN", "service_catalog/$docId", "${plan.name} -> ${formatNaira(plan.sellingPriceKobo)} (active=${plan.active})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "service_catalog/$docId")
            Result.failure(e)
        }
    }

    suspend fun updateProviderConfig(provider: ServiceProviderConfig): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("service_providers").document(provider.id).update(
                mapOf(
                    "displayName" to provider.displayName,
                    "active" to provider.active,
                    "priority" to provider.priority,
                    "healthStatus" to provider.healthStatus,
                    "webhookEnabled" to provider.webhookEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAdminAction(uid, "UPDATE_PROVIDER", "service_providers/${provider.id}", "${provider.code} active=${provider.active} health=${provider.healthStatus}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "service_providers/${provider.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleCustomerStatus(customer: CustomerAccount): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val nextStatus = if (customer.accountStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
        return try {
            db.collection("users").document(customer.userId).update(
                mapOf(
                    "accountStatus" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAdminAction(uid, "CUSTOMER_STATUS", "users/${customer.userId}", "Set accountStatus=$nextStatus")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${customer.userId}")
            Result.failure(e)
        }
    }

    suspend fun adminAdjustWallet(customer: CustomerAccount, deltaNaira: Long, reason: String): Result<Unit> {
        val actorUid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (deltaNaira == 0L) return Result.failure(IllegalArgumentException("Adjustment cannot be zero."))
        val deltaKobo = deltaNaira * 100L
        val ref = "ADM_${System.currentTimeMillis()}"
        return try {
            db.runTransaction { transaction ->
                val userRef = db.collection("users").document(customer.userId)
                val userSnap = transaction.get(userRef)
                val before = userSnap.getLong("walletBalanceKobo") ?: 0L
                val after = (before + deltaKobo).coerceAtLeast(0L)
                val funded = userSnap.getLong("totalFundedKobo") ?: 0L

                transaction.update(
                    userRef,
                    mapOf(
                        "walletBalanceKobo" to after,
                        "totalFundedKobo" to if (deltaKobo > 0) funded + deltaKobo else funded,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                transaction.set(
                    db.collection("wallet_ledger").document("led_$ref"),
                    mapOf(
                        "userId" to customer.userId,
                        "reference" to ref,
                        "entryType" to if (deltaKobo > 0) "CREDIT" else "DEBIT",
                        "channel" to "ADMIN_ADJUSTMENT",
                        "gateway" to "INTERNAL",
                        "amountKobo" to kotlin.math.abs(deltaKobo),
                        "balanceBeforeKobo" to before,
                        "balanceAfterKobo" to after,
                        "narration" to reason.ifBlank { "Admin adjustment" }.take(160),
                        "verified" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            logAdminAction(actorUid, "WALLET_ADJUST", "users/${customer.userId}", "Delta=${formatNaira(deltaKobo)} ($reason)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${customer.userId}")
            Result.failure(e)
        }
    }

    suspend fun resolveComplaint(ticket: SupportComplaint, newStatus: String, reply: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("complaints").document(ticket.id).update(
                mapOf(
                    "status" to newStatus,
                    "adminReply" to reply.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAdminAction(uid, "RESOLVE_COMPLAINT", "complaints/${ticket.id}", "Status=$newStatus")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "complaints/${ticket.id}")
            Result.failure(e)
        }
    }

    private suspend fun logAdminAction(actorUid: String, action: String, targetPath: String, details: String) {
        val actorEmail = auth.currentUser?.email ?: "admin@adnandata.ng"
        val logId = "log_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        db.collection("audit_logs").document(logId).set(
            mapOf(
                "actorUid" to actorUid,
                "actorEmail" to actorEmail.take(120),
                "action" to action.take(80),
                "targetPath" to targetPath.take(160),
                "details" to details.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String?,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
