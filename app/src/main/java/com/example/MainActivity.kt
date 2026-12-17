package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AdnanRepository
import com.example.model.CustomerAccount
import com.example.model.UiState
import com.example.model.VtuServiceTile
import com.example.model.VtuTransaction
import com.example.ui.AdnanViewModel
import com.example.ui.ai.AdnanAiAssistantSheet
import com.example.ui.ai.AdnanAiAssistantViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.NotificationsSheet
import com.example.ui.components.ReceiptDialog
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.AdnanDataTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            AdnanDataTheme {
                AppContent()
            }
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    HOME(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    SERVICES(R.string.nav_services, Icons.Filled.GridView, Icons.Outlined.GridView, "nav_services"),
    WALLET(R.string.nav_wallet, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallet"),
    HISTORY(R.string.nav_history, Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    PROFILE(R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile"),
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AdnanMainShell(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AdnanMainShell(currentUserId: String) {
    val viewModel: AdnanViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AdnanViewModel(AdnanRepository(db), currentUserId)
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val customerState by viewModel.customerState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val ledgerState by viewModel.walletLedgerState.collectAsStateWithLifecycle()
    val catalogState by viewModel.catalogPlansState.collectAsStateWithLifecycle()
    val providersState by viewModel.providersState.collectAsStateWithLifecycle()
    val complaintsState by viewModel.complaintsState.collectAsStateWithLifecycle()

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val lastReceipt by viewModel.lastReceipt.collectAsStateWithLifecycle()
    val verifiedCustomerInfo by viewModel.verifiedCustomerInfo.collectAsStateWithLifecycle()
    val pendingFunding by viewModel.pendingFundingResponse.collectAsStateWithLifecycle()

    val adminCustomers by viewModel.adminCustomersState.collectAsStateWithLifecycle()
    val adminTransactions by viewModel.adminTransactionsState.collectAsStateWithLifecycle()
    val adminLedger by viewModel.adminLedgerState.collectAsStateWithLifecycle()
    val adminComplaints by viewModel.adminComplaintsState.collectAsStateWithLifecycle()
    val adminAuditLogs by viewModel.adminAuditLogsState.collectAsStateWithLifecycle()

    val aiViewModel: AdnanAiAssistantViewModel = viewModel()
    val aiMessages by aiViewModel.messages.collectAsStateWithLifecycle()
    val aiResponseState by aiViewModel.responseState.collectAsStateWithLifecycle()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var selectedServiceTile by remember { mutableStateOf<VtuServiceTile?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    var showAdminDashboard by remember { mutableStateOf(false) }
    var showAiAssistant by remember { mutableStateOf(false) }
    var inspectedReceipt by remember { mutableStateOf<VtuTransaction?>(null) }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    LaunchedEffect(lastReceipt) {
        if (lastReceipt != null) {
            selectedServiceTile = null
            inspectedReceipt = lastReceipt
            viewModel.clearReceipt()
        }
    }

    val account: CustomerAccount? = (customerState as? UiState.Success)?.data
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val ledger = (ledgerState as? UiState.Success)?.data.orEmpty()
    val plans = (catalogState as? UiState.Success)?.data.orEmpty()
    val providers = (providersState as? UiState.Success)?.data.orEmpty()
    val complaints = (complaintsState as? UiState.Success)?.data.orEmpty()

    if (showAdminDashboard && isAdmin) {
        AdminDashboardScreen(
            customers = adminCustomers,
            transactions = adminTransactions,
            ledger = adminLedger,
            plans = plans,
            providers = providers,
            complaints = adminComplaints,
            auditLogs = adminAuditLogs,
            isBusy = isBusy,
            onSeedCatalog = { viewModel.seedCatalog() },
            onUpsertPlan = { viewModel.upsertCatalogPlan(it) },
            onUpdateProvider = { viewModel.updateProviderConfig(it) },
            onToggleCustomerStatus = { viewModel.toggleCustomerStatus(it) },
            onAdjustCustomerWallet = { cust, delta, reason -> viewModel.adminAdjustWallet(cust, delta, reason) },
            onResolveComplaint = { ticket, status, reply -> viewModel.resolveComplaint(ticket, status, reply) },
            onOpenReceipt = { inspectedReceipt = it },
            onNavigateBack = { showAdminDashboard = false },
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            MainTab.entries.forEachIndexed { index, tab ->
                                val selected = selectedTabIndex == index
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectedTabIndex = index },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            MainTab.entries.forEachIndexed { index, tab ->
                                val selected = selectedTabIndex == index
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTabIndex = index },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                            if (customerState is UiState.Loading && account == null) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            } else {
                                when (MainTab.entries[selectedTabIndex]) {
                                    MainTab.HOME -> HomeDashboardScreen(
                                        account = account,
                                        transactions = transactions,
                                        notifications = notifications,
                                        isAdmin = isAdmin,
                                        onAddMoneyClick = { selectedTabIndex = MainTab.WALLET.ordinal },
                                        onSelectService = { tile ->
                                            selectedServiceTile = tile
                                            selectedTabIndex = MainTab.SERVICES.ordinal
                                        },
                                        onViewAllServices = { selectedTabIndex = MainTab.SERVICES.ordinal },
                                        onViewAllHistory = { selectedTabIndex = MainTab.HISTORY.ordinal },
                                        onOpenNotifications = { showNotifications = true },
                                        onOpenTransactionReceipt = { inspectedReceipt = it },
                                        onOpenAdminDashboard = { showAdminDashboard = true },
                                        onOpenAiAssistant = { showAiAssistant = true },
                                        onVerifyPhoneClick = { selectedTabIndex = MainTab.PROFILE.ordinal },
                                        onShowMessage = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        },
                                    )

                                    MainTab.SERVICES -> ServicesScreen(
                                        plans = plans,
                                        providers = providers,
                                        selectedTile = selectedServiceTile,
                                        account = account,
                                        verifiedCustomerInfo = verifiedCustomerInfo,
                                        isBusy = isBusy,
                                        onSelectTile = { selectedServiceTile = it },
                                        onOpenAiAssistant = { showAiAssistant = true },
                                        onVerifyCustomer = { prov, code, biller, varType ->
                                            viewModel.verifyBillCustomer(prov, code, biller, varType)
                                        },
                                        onClearVerified = { viewModel.clearVerifiedCustomer() },
                                        onConfirmPurchase = { plan, beneficiary, customAmount, pin ->
                                            if (account != null) {
                                                viewModel.purchaseService(plan, beneficiary, customAmount, pin, account)
                                            }
                                        },
                                    )

                                    MainTab.WALLET -> WalletScreen(
                                        account = account,
                                        ledger = ledger,
                                        pendingFunding = pendingFunding,
                                        isBusy = isBusy,
                                        onRequestVirtualAccount = { gw ->
                                            if (account != null) viewModel.requestVirtualAccount(gw, account)
                                        },
                                        onInitializeGatewayFunding = { gw, ch, amt ->
                                            viewModel.initializeGatewayFunding(
                                                gw,
                                                ch,
                                                amt,
                                                account?.email ?: "customer@adnandata.ng",
                                            )
                                        },
                                        onVerifyGatewayPayment = { gw, ref ->
                                            viewModel.verifyGatewayPayment(gw, ref)
                                        },
                                        onSandboxCredit = { amt, ch, gw ->
                                            viewModel.sandboxWalletCredit(amt, ch, gw)
                                        },
                                        onShowMessage = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        },
                                    )

                                    MainTab.HISTORY -> HistoryScreen(
                                        transactions = transactions,
                                        onOpenReceipt = { inspectedReceipt = it },
                                    )

                                    MainTab.PROFILE -> ProfileScreen(
                                        account = account,
                                        complaints = complaints,
                                        isAdmin = isAdmin,
                                        isBusy = isBusy,
                                        onVerifyPhone = { viewModel.verifyPhone(it) },
                                        onUpdatePin = { viewModel.setTransactionPin(it) },
                                        onSubmitComplaint = { ref, subj, desc ->
                                            viewModel.submitComplaint(
                                                account?.email ?: "customer@adnandata.ng",
                                                ref,
                                                subj,
                                                desc,
                                            )
                                        },
                                        onOpenAdminDashboard = { showAdminDashboard = true },
                                        onSignOut = {
                                            signOut(credentialManager, scope)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotifications) {
        NotificationsSheet(
            notifications = notifications,
            onMarkRead = { viewModel.markNotificationRead(it) },
            onDismiss = { showNotifications = false },
        )
    }

    if (inspectedReceipt != null) {
        ReceiptDialog(
            tx = inspectedReceipt!!,
            onDismiss = { inspectedReceipt = null },
            onCopied = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
        )
    }

    if (showAiAssistant) {
        AdnanAiAssistantSheet(
            messages = aiMessages,
            responseState = aiResponseState,
            plans = plans,
            walletBalanceKobo = account?.walletBalanceKobo,
            onSendPrompt = { prompt, catalog, balance ->
                aiViewModel.sendPrompt(prompt, catalog, balance)
            },
            onRetry = { aiViewModel.retryLastPrompt() },
            onClear = { aiViewModel.clearConversation() },
            onDismiss = { showAiAssistant = false },
        )
    }
}
