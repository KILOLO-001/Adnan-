package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CustomerAccount
import com.example.model.SupportComplaint
import com.example.model.VtuTransaction
import com.example.ui.components.StatusPill
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    transactions: List<VtuTransaction>,
    onOpenReceipt: (VtuTransaction) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("ALL") }

    val filtered = remember(transactions, searchQuery, categoryFilter) {
        transactions.filter { tx ->
            val matchesCategory = categoryFilter == "ALL" || tx.category == categoryFilter
            val q = searchQuery.trim()
            val matchesSearch = q.isBlank() ||
                tx.title.contains(q, ignoreCase = true) ||
                tx.beneficiary.contains(q, ignoreCase = true) ||
                tx.reference.contains(q, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Transaction History", style = MaterialTheme.typography.headlineMedium)
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                label = { Text("Search by reference, phone, meter, or service") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "DATA", "AIRTIME", "ELECTRICITY", "CABLE_TV", "EXAM_PIN", "WALLET_FUNDING").forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = cat },
                        label = { Text(cat.replace("_", " ")) },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        "No matching transactions found.",
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { tx ->
                TransactionRowCard(tx = tx, onClick = { onOpenReceipt(tx) })
            }
        }
    }
}

@Composable
fun ProfileScreen(
    account: CustomerAccount?,
    complaints: List<SupportComplaint>,
    isAdmin: Boolean,
    isBusy: Boolean,
    onVerifyPhone: (String) -> Unit,
    onUpdatePin: (String) -> Unit,
    onSubmitComplaint: (txRef: String, subject: String, description: String) -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onSignOut: () -> Unit,
) {
    var phoneInput by remember(account?.phoneNumber) { mutableStateOf(account?.phoneNumber ?: "") }
    var pinInput by remember { mutableStateOf("") }
    var complaintRef by remember { mutableStateOf("") }
    var complaintSubject by remember { mutableStateOf("") }
    var complaintDesc by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Account & Security", style = MaterialTheme.typography.headlineMedium)
        }

        // Identity Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        color = AzurePrimary.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier.size(54.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = (account?.fullName?.firstOrNull() ?: 'A').uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = AzurePrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            account?.fullName?.ifBlank { "Adnan Customer" } ?: "Adnan Customer",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            account?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(account?.accountStatus ?: "ACTIVE")
                            if (account?.phoneVerified == true) {
                                StatusPill("PHONE VERIFIED")
                            }
                        }
                    }
                }
            }
        }

        // Admin Portal Entry
        if (isAdmin) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = AzurePrimary)
                            Text("Administrator Controls", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Manage customers, VTU pricing, VTPass/ClubKonnect providers, wallet funding, sales reports, and support tickets.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(
                            onClick = onOpenAdminDashboard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_admin_dashboard_button"),
                        ) {
                            Text(stringResource(R.string.open_admin_dashboard))
                        }
                    }
                }
            }
        }

        // Phone Verification
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Phone, contentDescription = null, tint = AzurePrimary)
                        Text(stringResource(R.string.verify_phone_title), style = MaterialTheme.typography.titleMedium)
                        if (account?.phoneVerified == true) {
                            Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                        }
                    }
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Nigerian Mobile Number (e.g. 08031234567)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_phone_input"),
                    )
                    Button(
                        onClick = { onVerifyPhone(phoneInput) },
                        enabled = !isBusy && phoneInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (account?.phoneVerified == true) "Update Verified Phone" else "Save & Verify Phone")
                    }
                }
            }
        }

        // 4-Digit Transaction PIN
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = AzurePrimary)
                        Text("4-Digit Transaction PIN", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        if (account?.transactionPinHash.isNullOrBlank()) {
                            "Set a 4-digit PIN to authorize VTU wallet purchases."
                        } else {
                            "Transaction PIN is active. Enter a new 4-digit PIN below to reset it."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4) pinInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("New 4-Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            onUpdatePin(pinInput)
                            pinInput = ""
                        },
                        enabled = !isBusy && pinInput.length == 4,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (account?.transactionPinHash.isNullOrBlank()) "Activate PIN" else "Reset PIN")
                    }
                }
            }
        }

        // Customer Support & Complaints
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = AzurePrimary)
                        Text("Submit Complaint / Dispute", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = complaintRef,
                        onValueChange = { complaintRef = it },
                        label = { Text("Transaction Reference (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = complaintSubject,
                        onValueChange = { complaintSubject = it },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = complaintDesc,
                        onValueChange = { complaintDesc = it },
                        label = { Text("Describe the issue") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            onSubmitComplaint(complaintRef, complaintSubject, complaintDesc)
                            complaintRef = ""
                            complaintSubject = ""
                            complaintDesc = ""
                        },
                        enabled = !isBusy && complaintSubject.trim().length >= 3 && complaintDesc.trim().length >= 5,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Submit Support Ticket")
                    }
                }
            }
        }

        if (complaints.isNotEmpty()) {
            item {
                Text("My Support Tickets", style = MaterialTheme.typography.titleMedium)
            }
            items(complaints, key = { it.id }) { ticket ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(ticket.subject, style = MaterialTheme.typography.titleSmall)
                            StatusPill(ticket.status)
                        }
                        Text(ticket.description, style = MaterialTheme.typography.bodySmall)
                        if (!ticket.adminReply.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    "Admin Reply: ${ticket.adminReply}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sign Out
        item {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sign_out), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
