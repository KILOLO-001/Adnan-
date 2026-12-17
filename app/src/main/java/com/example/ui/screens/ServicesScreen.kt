package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.formatNaira
import com.example.data.remote.VerifyCustomerBillResponse
import com.example.model.CustomerAccount
import com.example.model.ServiceCategory
import com.example.model.ServicePlan
import com.example.model.ServiceProviderConfig
import com.example.model.VtuServiceTile
import com.example.ui.components.ServiceTileCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServicesScreen(
    plans: List<ServicePlan>,
    providers: List<ServiceProviderConfig>,
    selectedTile: VtuServiceTile?,
    account: CustomerAccount?,
    verifiedCustomerInfo: VerifyCustomerBillResponse?,
    isBusy: Boolean,
    onSelectTile: (VtuServiceTile?) -> Unit,
    onOpenAiAssistant: () -> Unit,
    onVerifyCustomer: (provider: String, serviceCode: String, billersCode: String, variationType: String?) -> Unit,
    onClearVerified: () -> Unit,
    onConfirmPurchase: (plan: ServicePlan, beneficiary: String, customAmountNaira: Long?, pinInput: String?) -> Unit,
) {
    var selectedFilter by remember { mutableStateOf<ServiceCategory?>(null) }
    val allTiles = remember { VtuServiceTile.entries }
    val visibleTiles = remember(selectedFilter) {
        if (selectedFilter == null) allTiles else allTiles.filter { it.category == selectedFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("VTU & Digital Services", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Instant delivery via VTPass & ClubKonnect with atomic wallet protection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onOpenAiAssistant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("services_ask_ai_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ask AI")
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("All (11)") },
                )
                listOf(
                    ServiceCategory.DATA,
                    ServiceCategory.AIRTIME,
                    ServiceCategory.ELECTRICITY,
                    ServiceCategory.CABLE_TV,
                    ServiceCategory.EXAM_PIN,
                    ServiceCategory.EDUCATION,
                ).forEach { cat ->
                    FilterChip(
                        selected = selectedFilter == cat,
                        onClick = { selectedFilter = if (selectedFilter == cat) null else cat },
                        label = { Text(cat.label) },
                    )
                }
            }
        }

        // Provider Live Status strip
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("VTU Providers", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        providers.filter { it.category == "VTU" }.forEach { prov ->
                            StatusPill("${prov.code}: ${if (prov.active) prov.healthStatus else "OFF"}")
                        }
                    }
                }
            }
        }

        items(visibleTiles.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { tile ->
                    ServiceTileCard(
                        tile = tile,
                        onClick = {
                            onClearVerified()
                            onSelectTile(tile)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("service_tile_${tile.id}"),
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }

    if (selectedTile != null && account != null) {
        val matchingPlans = remember(plans, selectedTile) {
            plans.filter {
                it.active && (
                    it.networkOrBiller.equals(selectedTile.billerCode, ignoreCase = true) ||
                        (selectedTile.category == ServiceCategory.AIRTIME && it.category == "AIRTIME") ||
                        (selectedTile.category == ServiceCategory.ELECTRICITY && it.category == "ELECTRICITY") ||
                        (selectedTile.category == ServiceCategory.EXAM_PIN && it.category == "EXAM_PIN") ||
                        (selectedTile.category == ServiceCategory.EDUCATION && it.category == "EDUCATION")
                    )
            }
        }
        PurchaseServiceSheet(
            tile = selectedTile,
            plans = matchingPlans,
            account = account,
            verifiedCustomerInfo = verifiedCustomerInfo,
            isBusy = isBusy,
            onVerifyCustomer = onVerifyCustomer,
            onConfirmPurchase = onConfirmPurchase,
            onDismiss = {
                onClearVerified()
                onSelectTile(null)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PurchaseServiceSheet(
    tile: VtuServiceTile,
    plans: List<ServicePlan>,
    account: CustomerAccount,
    verifiedCustomerInfo: VerifyCustomerBillResponse?,
    isBusy: Boolean,
    onVerifyCustomer: (provider: String, serviceCode: String, billersCode: String, variationType: String?) -> Unit,
    onConfirmPurchase: (plan: ServicePlan, beneficiary: String, customAmountNaira: Long?, pinInput: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedPlan by remember(plans) { mutableStateOf(plans.firstOrNull()) }
    var beneficiary by remember(tile, account) {
        mutableStateOf(
            if (tile.category == ServiceCategory.DATA || tile.category == ServiceCategory.AIRTIME) {
                account.phoneNumber
            } else {
                ""
            }
        )
    }
    var airtimeNetwork by remember { mutableStateOf("MTN") }
    var customAmountText by remember { mutableStateOf("") }
    var meterType by remember { mutableStateOf("prepaid") }
    var pinInput by remember { mutableStateOf("") }

    val needsVerification = tile.category == ServiceCategory.ELECTRICITY || tile.category == ServiceCategory.CABLE_TV
    val allowsCustomAmount = tile.category == ServiceCategory.AIRTIME || tile.category == ServiceCategory.ELECTRICITY

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(tile.title, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Wallet: ${formatNaira(account.walletBalanceKobo)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        color = AzurePrimary,
                    )
                }
                StatusPill(selectedPlan?.provider ?: "VTPASS")
            }

            HorizontalDivider()

            if (tile.category == ServiceCategory.AIRTIME) {
                Text("Select Network", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("MTN", "AIRTEL", "GLO", "9MOBILE").forEach { net ->
                        FilterChip(
                            selected = airtimeNetwork == net,
                            onClick = { airtimeNetwork = net },
                            label = { Text(net) },
                        )
                    }
                }
            }

            if (tile.category == ServiceCategory.ELECTRICITY) {
                Text("Meter Type", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("prepaid", "postpaid").forEach { type ->
                        FilterChip(
                            selected = meterType == type,
                            onClick = { meterType = type },
                            label = { Text(type.replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            val beneficiaryLabel = when (tile.category) {
                ServiceCategory.DATA, ServiceCategory.AIRTIME -> "Recipient Phone Number (e.g. 0803...)"
                ServiceCategory.ELECTRICITY -> "Meter Number"
                ServiceCategory.CABLE_TV -> "Smartcard / IUC Number"
                ServiceCategory.EXAM_PIN -> "Candidate Phone / Email"
                ServiceCategory.EDUCATION -> "Candidate / Student ID"
                else -> "Recipient"
            }

            OutlinedTextField(
                value = beneficiary,
                onValueChange = { beneficiary = it },
                label = { Text(beneficiaryLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (tile.category == ServiceCategory.EDUCATION) KeyboardType.Text else KeyboardType.Phone
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("purchase_beneficiary_input"),
            )

            if (needsVerification && selectedPlan != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = {
                            onVerifyCustomer(
                                selectedPlan!!.provider,
                                selectedPlan!!.planCode,
                                beneficiary,
                                if (tile.category == ServiceCategory.ELECTRICITY) meterType else null,
                            )
                        },
                        enabled = !isBusy && beneficiary.trim().length >= 6,
                    ) {
                        Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verify Customer")
                    }

                    if (verifiedCustomerInfo != null) {
                        Surface(
                            color = EmeraldSuccess.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = verifiedCustomerInfo.customerName,
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSuccess,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            Text("Choose Plan / Package", style = MaterialTheme.typography.labelLarge)
            if (plans.isEmpty()) {
                Text(
                    "No active plans available for this service right now.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    plans.forEach { plan ->
                        val isSelected = selectedPlan?.id == plan.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedPlan = plan },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) AzurePrimary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(plan.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${plan.validity} • via ${plan.provider}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = formatNaira(plan.sellingPriceKobo),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                        color = AzurePrimary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (isSelected) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AzurePrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (allowsCustomAmount) {
                OutlinedTextField(
                    value = customAmountText,
                    onValueChange = { customAmountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Custom Amount in ₦ (optional, overrides preset)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (!account.transactionPinHash.isNullOrBlank()) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4) pinInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("4-Digit Transaction PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val customAmount = customAmountText.toLongOrNull()
            val effectivePlan = selectedPlan?.let {
                if (tile.category == ServiceCategory.AIRTIME) {
                    it.copy(name = "$airtimeNetwork ${it.name}", networkOrBiller = airtimeNetwork)
                } else it
            }
            val displayChargeKobo = if (customAmount != null && customAmount > 0L) {
                customAmount * 100L
            } else {
                effectivePlan?.sellingPriceKobo ?: 0L
            }

            Button(
                onClick = {
                    if (effectivePlan != null) {
                        onConfirmPurchase(
                            effectivePlan,
                            beneficiary,
                            customAmount,
                            pinInput.ifBlank { null },
                        )
                    }
                },
                enabled = !isBusy && effectivePlan != null && beneficiary.trim().length >= 6 && displayChargeKobo > 0L,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_purchase_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Processing Atomic Order...")
                } else {
                    Text(
                        text = "Confirm & Pay ${formatNaira(displayChargeKobo)}",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
