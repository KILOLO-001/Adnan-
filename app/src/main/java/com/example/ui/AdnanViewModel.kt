package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdnanRepository
import com.example.data.remote.InitializeFundingResponse
import com.example.data.remote.VerifyCustomerBillResponse
import com.example.data.unwrapFirestoreMessage
import com.example.model.AdminAuditLog
import com.example.model.CustomerAccount
import com.example.model.CustomerNotification
import com.example.model.ServicePlan
import com.example.model.ServiceProviderConfig
import com.example.model.SupportComplaint
import com.example.model.UiState
import com.example.model.VtuTransaction
import com.example.model.WalletLedgerEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class AdnanViewModel(
    private val repository: AdnanRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _lastReceipt = MutableStateFlow<VtuTransaction?>(null)
    val lastReceipt: StateFlow<VtuTransaction?> = _lastReceipt.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _verifiedCustomerInfo = MutableStateFlow<VerifyCustomerBillResponse?>(null)
    val verifiedCustomerInfo: StateFlow<VerifyCustomerBillResponse?> = _verifiedCustomerInfo.asStateFlow()

    private val _pendingFundingResponse = MutableStateFlow<InitializeFundingResponse?>(null)
    val pendingFundingResponse: StateFlow<InitializeFundingResponse?> = _pendingFundingResponse.asStateFlow()

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            repository.ensureCustomerAccount(
                userId = currentUserId,
                fullName = user?.displayName ?: "Adnan Customer",
                email = user?.email ?: "customer@adnandata.ng",
            )
            val admin = repository.checkIsAdmin(currentUserId)
            _isAdmin.value = admin
            if (admin) {
                repository.ensureDefaultCatalogIfAdmin()
            }
        }
    }

    val customerState: StateFlow<UiState<CustomerAccount?>> = repository.observeCustomerAccount(currentUserId)
        .map<CustomerAccount?, UiState<CustomerAccount?>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.unwrapFirestoreMessage("Failed to load customer account"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<CustomerNotification>>> = repository.observeCustomerNotifications(currentUserId)
        .map<List<CustomerNotification>, UiState<List<CustomerNotification>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.unwrapFirestoreMessage("Failed to load notifications"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val transactionsState: StateFlow<UiState<List<VtuTransaction>>> = repository.observeCustomerTransactions(currentUserId)
        .map<List<VtuTransaction>, UiState<List<VtuTransaction>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.unwrapFirestoreMessage("Failed to load transactions"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val walletLedgerState: StateFlow<UiState<List<WalletLedgerEntry>>> = repository.observeCustomerWalletLedger(currentUserId)
        .map<List<WalletLedgerEntry>, UiState<List<WalletLedgerEntry>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.unwrapFirestoreMessage("Failed to load wallet ledger"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val catalogPlansState: StateFlow<UiState<List<ServicePlan>>> = repository.observeCatalogPlans()
        .map<List<ServicePlan>, UiState<List<ServicePlan>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.unwrapFirestoreMessage("Failed to load service plans"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val providersState: StateFlow<UiState<List<ServiceProviderConfig>>> = repository.observeServiceProviders()
        .map<List<ServiceProviderConfig>, UiState<List<ServiceProviderConfig>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.unwrapFirestoreMessage("Failed to load providers"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val complaintsState: StateFlow<UiState<List<SupportComplaint>>> = repository.observeCustomerComplaints(currentUserId)
        .map<List<SupportComplaint>, UiState<List<SupportComplaint>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.unwrapFirestoreMessage("Failed to load support tickets"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    // Admin streams — gated behind _isAdmin so non-admins NEVER execute admin-only list queries
    @OptIn(ExperimentalCoroutinesApi::class)
    val adminCustomersState: StateFlow<List<CustomerAccount>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllCustomers().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val adminTransactionsState: StateFlow<List<VtuTransaction>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllTransactions().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val adminLedgerState: StateFlow<List<WalletLedgerEntry>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllWalletLedger().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val adminComplaintsState: StateFlow<List<SupportComplaint>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllComplaints().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val adminAuditLogsState: StateFlow<List<AdminAuditLog>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAuditLogs().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun clearReceipt() {
        _lastReceipt.value = null
    }

    fun clearVerifiedCustomer() {
        _verifiedCustomerInfo.value = null
    }

    fun verifyPhone(phone: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updatePhoneAndVerify(phone)
                .onSuccess { _actionMessage.value = "Phone number verified successfully." }
                .onFailure { _actionMessage.value = it.message ?: "Phone verification failed" }
            _isBusy.value = false
        }
    }

    fun setTransactionPin(pin: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateTransactionPin(pin)
                .onSuccess { _actionMessage.value = "4-digit transaction PIN updated." }
                .onFailure { _actionMessage.value = it.message ?: "Failed to update PIN" }
            _isBusy.value = false
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notifId)
        }
    }

    fun requestVirtualAccount(gateway: String, account: CustomerAccount) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.requestVirtualAccount(gateway, account)
                .onSuccess { _actionMessage.value = it }
                .onFailure { _actionMessage.value = it.message ?: "Virtual account provisioning failed" }
            _isBusy.value = false
        }
    }

    fun initializeGatewayFunding(gateway: String, channel: String, amountNaira: Long, email: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.initializeGatewayFunding(gateway, channel, amountNaira, email)
                .onSuccess {
                    _pendingFundingResponse.value = it
                    _actionMessage.value = "Initialized $gateway $channel payment (${it.reference})."
                }
                .onFailure { _actionMessage.value = it.message ?: "Gateway initialization failed" }
            _isBusy.value = false
        }
    }

    fun verifyGatewayPayment(gateway: String, reference: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.verifyGatewayPayment(gateway, reference)
                .onSuccess { _actionMessage.value = it }
                .onFailure { _actionMessage.value = it.message ?: "Payment verification failed" }
            _isBusy.value = false
        }
    }

    fun sandboxWalletCredit(amountNaira: Long, channel: String, gateway: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.recordSandboxWalletCredit(amountNaira, channel, gateway)
                .onSuccess { ref -> _actionMessage.value = "Sandbox top-up credited ($ref)." }
                .onFailure { _actionMessage.value = it.message ?: "Sandbox credit failed" }
            _isBusy.value = false
        }
    }

    fun verifyBillCustomer(provider: String, serviceCode: String, billersCode: String, variationType: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.verifyMeterOrSmartcard(provider, serviceCode, billersCode, variationType)
                .onSuccess { _verifiedCustomerInfo.value = it }
                .onFailure { _actionMessage.value = it.message ?: "Verification failed" }
            _isBusy.value = false
        }
    }

    fun purchaseService(
        plan: ServicePlan,
        beneficiary: String,
        customAmountNaira: Long?,
        pinInput: String?,
        account: CustomerAccount,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val idempotencyKey = "${plan.networkOrBiller}_${UUID.randomUUID().toString().take(8).uppercase()}"
            repository.purchaseService(plan, beneficiary, customAmountNaira, idempotencyKey, pinInput, account)
                .onSuccess { tx ->
                    _lastReceipt.value = tx
                    _actionMessage.value = "${plan.name} delivered to $beneficiary."
                }
                .onFailure { _actionMessage.value = it.message ?: "Purchase failed" }
            _isBusy.value = false
        }
    }

    fun submitComplaint(email: String, txRef: String, subject: String, description: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitComplaint(email, txRef, subject, description)
                .onSuccess { _actionMessage.value = "Support ticket submitted." }
                .onFailure { _actionMessage.value = it.message ?: "Failed to submit ticket" }
            _isBusy.value = false
        }
    }

    // --- Admin Actions ---

    fun seedCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.ensureDefaultCatalogIfAdmin()
                .onSuccess { _actionMessage.value = "Service catalog synced." }
                .onFailure { _actionMessage.value = it.message ?: "Failed to sync catalog" }
            _isBusy.value = false
        }
    }

    fun upsertCatalogPlan(plan: ServicePlan) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.upsertCatalogPlan(plan)
                .onSuccess { _actionMessage.value = "${plan.name} saved." }
                .onFailure { _actionMessage.value = it.message ?: "Failed to save plan" }
            _isBusy.value = false
        }
    }

    fun updateProviderConfig(provider: ServiceProviderConfig) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProviderConfig(provider)
                .onSuccess { _actionMessage.value = "${provider.displayName} updated." }
                .onFailure { _actionMessage.value = it.message ?: "Failed to update provider" }
            _isBusy.value = false
        }
    }

    fun toggleCustomerStatus(customer: CustomerAccount) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.toggleCustomerStatus(customer)
                .onSuccess { _actionMessage.value = "Customer status updated." }
                .onFailure { _actionMessage.value = it.message ?: "Failed to update customer" }
            _isBusy.value = false
        }
    }

    fun adminAdjustWallet(customer: CustomerAccount, deltaNaira: Long, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminAdjustWallet(customer, deltaNaira, reason)
                .onSuccess { _actionMessage.value = "Wallet adjusted for ${customer.fullName}." }
                .onFailure { _actionMessage.value = it.message ?: "Adjustment failed" }
            _isBusy.value = false
        }
    }

    fun resolveComplaint(ticket: SupportComplaint, newStatus: String, reply: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.resolveComplaint(ticket, newStatus, reply)
                .onSuccess { _actionMessage.value = "Ticket updated to $newStatus." }
                .onFailure { _actionMessage.value = it.message ?: "Failed to update ticket" }
            _isBusy.value = false
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
