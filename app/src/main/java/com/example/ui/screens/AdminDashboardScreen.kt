package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.formatNaira
import com.example.data.formatTimestamp
import com.example.model.AdminAuditLog
import com.example.model.CustomerAccount
import com.example.model.ServicePlan
import com.example.model.ServiceProviderConfig
import com.example.model.SupportComplaint
import com.example.model.VtuTransaction
import com.example.model.WalletLedgerEntry
import com.example.ui.components.StatusPill
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    customers: List<CustomerAccount>,
    transactions: List<VtuTransaction>,
    ledger: List<WalletLedgerEntry>,
    plans: List<ServicePlan>,
    providers: List<ServiceProviderConfig>,
    complaints: List<SupportComplaint>,
    auditLogs: List<AdminAuditLog>,
    isBusy: Boolean,
    onSeedCatalog: () -> Unit,
    onUpsertPlan: (ServicePlan) -> Unit,
    onUpdateProvider: (ServiceProviderConfig) -> Unit,
    onToggleCustomerStatus: (CustomerAccount) -> Unit,
    onAdjustCustomerWallet: (CustomerAccount, Long, String) -> Unit,
    onResolveComplaint: (SupportComplaint, String, String) -> Unit,
    onOpenReceipt: (VtuTransaction) -> Unit,
    onNavigateBack: () -> Unit,
) {
    BackHandler { onNavigateBack() }

    var activeTab by remember { mutableIntStateOf(0) }
    var editingPlan by remember { mutableStateOf<ServicePlan?>(null) }
    var adjustingCustomer by remember { mutableStateOf<CustomerAccount?>(null) }
    var resolvingTicket by remember { mutableStateOf<SupportComplaint?>(null) }

    val tabs = listOf("Reports", "Customers", "Transactions", "Catalog", "Providers", "Complaints", "Audit")

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.admin_app_name), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Customer App")
                    }
                },
                actions = {
                    IconButton(onClick = onSeedCatalog, enabled = !isBusy) {
                        Icon(Icons.Filled.Sync, contentDescription = "Sync default catalog")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CobaltPrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            )
        },
        floatingActionButton = {
            if (activeTab == 3) {
                FloatingActionButton(
                    onClick = {
                        editingPlan = ServicePlan(
                            id = "",
                            category = "DATA",
                            networkOrBiller = "MTN",
                            planCode = "MTN-NEW",
                            name = "New Data Plan",
                            validity = "30 Days",
                            costPriceKobo = 25000L,
                            sellingPriceKobo = 28000L,
                            provider = "VTPASS",
                            active = true,
                            sortOrder = (plans.size + 1).toLong(),
                        )
                    }
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Service Plan")
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            ScrollableTabRow(selectedTabIndex = activeTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = activeTab == index,
                        onClick = { activeTab = index },
                        text = { Text(title) },
                    )
                }
            }

            when (activeTab) {
                0 -> AdminReportsTab(customers, transactions, ledger, complaints)
                1 -> AdminCustomersTab(
                    customers = customers,
                    onToggleStatus = onToggleCustomerStatus,
                    onAdjustWallet = { adjustingCustomer = it },
                )
                2 -> AdminTransactionsTab(transactions, ledger, onOpenReceipt)
                3 -> AdminCatalogTab(
                    plans = plans,
                    onEditPlan = { editingPlan = it },
                    onTogglePlanActive = { plan -> onUpsertPlan(plan.copy(active = !plan.active)) },
                )
                4 -> AdminProvidersTab(providers, onUpdateProvider)
                5 -> AdminComplaintsTab(complaints, onResolveClick = { resolvingTicket = it })
                6 -> AdminAuditTab(auditLogs)
            }
        }
    }

    if (editingPlan != null) {
        EditPlanDialog(
            initial = editingPlan!!,
            onSave = {
                onUpsertPlan(it)
                editingPlan = null
            },
            onDismiss = { editingPlan = null },
        )
    }

    if (adjustingCustomer != null) {
        AdjustWalletDialog(
            customer = adjustingCustomer!!,
            onConfirm = { delta, reason ->
                onAdjustCustomerWallet(adjustingCustomer!!, delta, reason)
                adjustingCustomer = null
            },
            onDismiss = { adjustingCustomer = null },
        )
    }

    if (resolvingTicket != null) {
        ResolveComplaintDialog(
            ticket = resolvingTicket!!,
            onConfirm = { status, reply ->
                onResolveComplaint(resolvingTicket!!, status, reply)
                resolvingTicket = null
            },
            onDismiss = { resolvingTicket = null },
        )
    }
}

@Composable
private fun AdminReportsTab(
    customers: List<CustomerAccount>,
    transactions: List<VtuTransaction>,
    ledger: List<WalletLedgerEntry>,
    complaints: List<SupportComplaint>,
) {
    val totalWalletLiability = customers.sumOf { it.walletBalanceKobo }
    val vtuSales = transactions.filter { it.txType == "DEBIT" && it.status == "SUCCESS" }.sumOf { it.amountKobo }
    val totalFunding = ledger.filter { it.entryType == "CREDIT" && it.verified }.sumOf { it.amountKobo }
    val openComplaints = complaints.count { it.status != "RESOLVED" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Sales & Platform Summary", style = MaterialTheme.typography.titleLarge)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Total Customers", customers.size.toString(), Modifier.weight(1f))
                MetricCard("Wallet Float", formatNaira(totalWalletLiability, false), Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("VTU Sales Volume", formatNaira(vtuSales, false), Modifier.weight(1f))
                MetricCard("Verified Funding", formatNaira(totalFunding, false), Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Total Orders", transactions.size.toString(), Modifier.weight(1f))
                MetricCard("Open Complaints", openComplaints.toString(), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                color = AzurePrimary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun AdminCustomersTab(
    customers: List<CustomerAccount>,
    onToggleStatus: (CustomerAccount) -> Unit,
    onAdjustWallet: (CustomerAccount) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(customers, key = { it.userId }) { customer ->
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(customer.fullName, style = MaterialTheme.typography.titleSmall)
                            Text(customer.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (customer.phoneNumber.isNotBlank()) {
                                Text(customer.phoneNumber, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                formatNaira(customer.walletBalanceKobo),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                color = EmeraldSuccess,
                            )
                            StatusPill(customer.accountStatus)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onAdjustWallet(customer) }, modifier = Modifier.weight(1f)) {
                            Text("Adjust Wallet")
                        }
                        OutlinedButton(onClick = { onToggleStatus(customer) }, modifier = Modifier.weight(1f)) {
                            Text(if (customer.accountStatus == "ACTIVE") "Suspend" else "Activate")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminTransactionsTab(
    transactions: List<VtuTransaction>,
    ledger: List<WalletLedgerEntry>,
    onOpenReceipt: (VtuTransaction) -> Unit,
) {
    var fundingOnly by remember { mutableStateOf(false) }
    val visibleTx = if (fundingOnly) transactions.filter { it.category == "WALLET_FUNDING" } else transactions

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !fundingOnly,
                    onClick = { fundingOnly = false },
                    label = { Text("All (${transactions.size})") },
                )
                FilterChip(
                    selected = fundingOnly,
                    onClick = { fundingOnly = true },
                    label = { Text("Wallet Funding (${ledger.count { it.entryType == "CREDIT" }})") },
                )
            }
        }
        items(visibleTx, key = { it.id }) { tx ->
            TransactionRowCard(tx = tx, onClick = { onOpenReceipt(tx) })
        }
    }
}

@Composable
private fun AdminCatalogTab(
    plans: List<ServicePlan>,
    onEditPlan: (ServicePlan) -> Unit,
    onTogglePlanActive: (ServicePlan) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(plans, key = { it.id }) { plan ->
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(plan.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${plan.category} • ${plan.networkOrBiller} • ${plan.provider}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Sell: ${formatNaira(plan.sellingPriceKobo)}  |  Cost: ${formatNaira(plan.costPriceKobo)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = AzurePrimary,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onEditPlan(plan) }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit plan price", modifier = Modifier.size(20.dp))
                        }
                        Switch(
                            checked = plan.active,
                            onCheckedChange = { onTogglePlanActive(plan) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminProvidersTab(
    providers: List<ServiceProviderConfig>,
    onUpdateProvider: (ServiceProviderConfig) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(providers, key = { it.id }) { provider ->
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(provider.displayName, style = MaterialTheme.typography.titleSmall)
                            Text("${provider.code} • ${provider.category}", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = provider.active,
                            onCheckedChange = { onUpdateProvider(provider.copy(active = it)) },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("OPERATIONAL", "DEGRADED", "MAINTENANCE").forEach { status ->
                            FilterChip(
                                selected = provider.healthStatus == status,
                                onClick = { onUpdateProvider(provider.copy(healthStatus = status)) },
                                label = { Text(status) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminComplaintsTab(
    complaints: List<SupportComplaint>,
    onResolveClick: (SupportComplaint) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (complaints.isEmpty()) {
            item {
                Text("No customer complaints submitted.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(complaints, key = { it.id }) { ticket ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ticket.subject, style = MaterialTheme.typography.titleSmall)
                            StatusPill(ticket.status)
                        }
                        Text("${ticket.customerEmail} • Ref: ${ticket.transactionRef.ifBlank { "N/A" }}", style = MaterialTheme.typography.labelSmall)
                        Text(ticket.description, style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { onResolveClick(ticket) }) {
                            Text("Update / Reply")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminAuditTab(logs: List<AdminAuditLog>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (logs.isEmpty()) {
            item { Text("No audit logs yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(logs, key = { it.id }) { log ->
                Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${log.action} • ${log.actorEmail}", style = MaterialTheme.typography.labelLarge)
                        Text(log.details, style = MaterialTheme.typography.bodySmall)
                        Text("${log.targetPath} • ${formatTimestamp(log.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditPlanDialog(
    initial: ServicePlan,
    onSave: (ServicePlan) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var sellingNaira by remember { mutableStateOf((initial.sellingPriceKobo / 100L).toString()) }
    var costNaira by remember { mutableStateOf((initial.costPriceKobo / 100L).toString()) }
    var provider by remember { mutableStateOf(initial.provider) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Plan Pricing") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Plan Name") })
                OutlinedTextField(
                    value = sellingNaira,
                    onValueChange = { sellingNaira = it.filter { c -> c.isDigit() } },
                    label = { Text("Selling Price (₦)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = costNaira,
                    onValueChange = { costNaira = it.filter { c -> c.isDigit() } },
                    label = { Text("Cost Price (₦)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("VTPASS", "CLUBKONNECT").forEach { prov ->
                        FilterChip(selected = provider == prov, onClick = { provider = prov }, label = { Text(prov) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sell = (sellingNaira.toLongOrNull() ?: 100L) * 100L
                    val cost = (costNaira.toLongOrNull() ?: 0L) * 100L
                    onSave(initial.copy(name = name, sellingPriceKobo = sell, costPriceKobo = cost, provider = provider))
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AdjustWalletDialog(
    customer: CustomerAccount,
    onConfirm: (Long, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by remember { mutableStateOf("500") }
    var reason by remember { mutableStateOf("Admin wallet credit") }
    var isCredit by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust ${customer.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isCredit, onClick = { isCredit = true }, label = { Text("Credit (+)") })
                    FilterChip(selected = !isCredit, onClick = { isCredit = false }, label = { Text("Debit (-)") })
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                    label = { Text("Amount (₦)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    onConfirm(if (isCredit) amt else -amt, reason)
                }
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ResolveComplaintDialog(
    ticket: SupportComplaint,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var status by remember { mutableStateOf(ticket.status) }
    var reply by remember { mutableStateOf(ticket.adminReply ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Resolve Ticket") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("OPEN", "IN_REVIEW", "RESOLVED").forEach { s ->
                        FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it },
                    label = { Text("Admin Reply") },
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(status, reply) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
