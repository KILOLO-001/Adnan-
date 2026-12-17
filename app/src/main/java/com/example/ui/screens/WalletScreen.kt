package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.formatNaira
import com.example.data.formatTimestamp
import com.example.data.remote.InitializeFundingResponse
import com.example.data.remote.VtuApiClient
import com.example.model.CustomerAccount
import com.example.model.WalletLedgerEntry
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily

@Composable
fun WalletScreen(
    account: CustomerAccount?,
    ledger: List<WalletLedgerEntry>,
    pendingFunding: InitializeFundingResponse?,
    isBusy: Boolean,
    onRequestVirtualAccount: (gateway: String) -> Unit,
    onInitializeGatewayFunding: (gateway: String, channel: String, amountNaira: Long) -> Unit,
    onVerifyGatewayPayment: (gateway: String, reference: String) -> Unit,
    onSandboxCredit: (amountNaira: Long, channel: String, gateway: String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedGateway by remember { mutableStateOf("PAYSTACK") }
    var amountInput by remember { mutableStateOf("2000") }
    var verifyRefInput by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(listOf(CobaltPrimary, AzurePrimary)),
                        shape = RoundedCornerShape(22.dp),
                    )
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Adnan Data Wallet",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Text(
                        formatNaira(account?.walletBalanceKobo ?: 0L),
                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFontFamily),
                        color = Color.White,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Total Funded: ${formatNaira(account?.totalFundedKobo ?: 0L, false)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Text(
                            "Spent: ${formatNaira(account?.totalSpentKobo ?: 0L, false)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                }
            }
        }

        // Gateway Selector
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Payment Gateway", style = MaterialTheme.typography.titleMedium)
                        StatusPill(if (VtuApiClient.isBackendConfigured) "LIVE API" else "SANDBOX / DVA READY")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("PAYSTACK", "MONNIFY").forEach { gw ->
                            FilterChip(
                                selected = selectedGateway == gw,
                                onClick = { selectedGateway = gw },
                                label = { Text(gw) },
                            )
                        }
                    }

                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Bank DVA") },
                            icon = { Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Debit Card") },
                            icon = { Icon(Icons.Filled.CreditCard, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("USSD") },
                            icon = { Icon(Icons.Filled.Dialpad, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                    }

                    when (selectedTab) {
                        0 -> {
                            // Dedicated Virtual Bank Account
                            if (!account?.virtualAccountNumber.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "${account?.virtualAccountBank} (${account?.virtualAccountProvider})",
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                            Text(
                                                account?.virtualAccountNumber ?: "",
                                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                                                color = AzurePrimary,
                                            )
                                            Text(
                                                account?.virtualAccountName ?: "",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(account?.virtualAccountNumber ?: ""))
                                                onShowMessage("Virtual account number copied")
                                            }
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy DVA number")
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    "Generate a dedicated NUBAN virtual bank account via $selectedGateway. Any bank transfer to your account triggers a verified webhook and instantly credits your wallet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = { onRequestVirtualAccount(selectedGateway) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("generate_dva_button"),
                            ) {
                                Text(
                                    if (account?.virtualAccountNumber.isNullOrBlank()) {
                                        "Generate $selectedGateway Virtual Account"
                                    } else {
                                        "Switch / Refresh $selectedGateway Account"
                                    }
                                )
                            }
                        }

                        1, 2 -> {
                            val channel = if (selectedTab == 1) "DEBIT_CARD" else "USSD"
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = { amountInput = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Funding Amount (₦)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (selectedTab == 2) {
                                Text(
                                    "Supported Nigerian USSD: GTBank *737#, Access *901#, FirstBank *894#, Zenith *966#.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = {
                                    val amt = amountInput.toLongOrNull() ?: 0L
                                    onInitializeGatewayFunding(selectedGateway, channel, amt)
                                },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Pay via $selectedGateway ${if (selectedTab == 1) "Card" else "USSD"}")
                            }

                            if (pendingFunding != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Reference: ${pendingFunding.reference}", style = MaterialTheme.typography.labelLarge)
                                        if (!pendingFunding.ussdCode.isNullOrBlank()) {
                                            Text("Dial: ${pendingFunding.ussdCode}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily))
                                        }
                                        if (!pendingFunding.authorizationUrl.isNullOrBlank()) {
                                            Text("Checkout URL ready: ${pendingFunding.authorizationUrl}", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = verifyRefInput,
                                onValueChange = { verifyRefInput = it },
                                label = { Text("Verify Payment Reference") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = { onVerifyGatewayPayment(selectedGateway, verifyRefInput) },
                                enabled = !isBusy && verifyRefInput.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Verify & Credit Wallet")
                            }
                        }
                    }
                }
            }
        }

        // Explicit Emulator Sandbox Testing Card when external backend URL is not yet connected
        if (!VtuApiClient.isBackendConfigured) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Science, contentDescription = null, tint = EmeraldSuccess)
                            Text("Emulator Sandbox Wallet Credit (No Real Money)", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            "External Paystack/Monnify webhook URL is not set in BuildConfig.VTU_BACKEND_URL. Use this sandbox credit to test atomic wallet funding, ledger entries, and VTU purchases on the emulator.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1000L, 5000L, 10000L).forEach { preset ->
                                OutlinedButton(
                                    onClick = {
                                        onSandboxCredit(
                                            preset,
                                            when (selectedTab) {
                                                1 -> "DEBIT_CARD"
                                                2 -> "USSD"
                                                else -> "BANK_TRANSFER_DVA"
                                            },
                                            selectedGateway,
                                        )
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sandbox_credit_$preset"),
                                ) {
                                    Text("+₦$preset")
                                }
                            }
                        }
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }

        // Wallet Funding History
        item {
            Text("Wallet Funding & Ledger History", style = MaterialTheme.typography.titleLarge)
        }

        if (ledger.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        "No wallet ledger entries yet.",
                        modifier = Modifier.padding(20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(ledger, key = { it.id }) { entry ->
                val isCredit = entry.entryType == "CREDIT" || entry.entryType == "REVERSAL"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(entry.narration, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${entry.gateway} • ${entry.channel} • ${formatTimestamp(entry.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Ref: ${entry.reference}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${if (isCredit) "+" else "-"}${formatNaira(entry.amountKobo)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                color = if (isCredit) EmeraldSuccess else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            StatusPill(if (entry.verified) "VERIFIED" else "PENDING")
                        }
                    }
                }
            }
        }
    }
}
