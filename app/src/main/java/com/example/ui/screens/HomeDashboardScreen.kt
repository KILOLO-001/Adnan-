package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.formatNaira
import com.example.model.CustomerAccount
import com.example.model.CustomerNotification
import com.example.model.VtuServiceTile
import com.example.model.VtuTransaction
import com.example.ui.ai.AdnanAiBannerCard
import com.example.ui.components.ServiceTileCard
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.MonoFontFamily

@Composable
fun HomeDashboardScreen(
    account: CustomerAccount?,
    transactions: List<VtuTransaction>,
    notifications: List<CustomerNotification>,
    isAdmin: Boolean,
    onAddMoneyClick: () -> Unit,
    onSelectService: (VtuServiceTile) -> Unit,
    onViewAllServices: () -> Unit,
    onViewAllHistory: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenTransactionReceipt: (VtuTransaction) -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onVerifyPhoneClick: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    var hideBalance by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val unreadCount = notifications.count { it.unread }
    val featuredServices = remember {
        listOf(
            VtuServiceTile.MTN_DATA,
            VtuServiceTile.AIRTEL_DATA,
            VtuServiceTile.GLO_DATA,
            VtuServiceTile.NINE_MOBILE_DATA,
            VtuServiceTile.AIRTIME,
            VtuServiceTile.ELECTRICITY,
            VtuServiceTile.DSTV,
            VtuServiceTile.EXAM_PINS,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header Welcome Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome back,",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = account?.fullName?.ifBlank { "Adnan Customer" } ?: "Adnan Customer",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isAdmin) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier
                                .clickable(onClick = onOpenAdminDashboard)
                                .testTag("admin_badge_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Filled.AdminPanelSettings,
                                    contentDescription = "Open Admin",
                                    tint = AzurePrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    "ADMIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AzurePrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("notifications_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge { Text(unreadCount.toString()) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = stringResource(R.string.notifications_title),
                            )
                        }
                    }
                }
            }
        }

        // Phone Verification Prompt if unverified
        if (account != null && !account.phoneVerified) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onVerifyPhoneClick),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = Color(0xFFB45309))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Verify your Nigerian phone number",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFF78350F),
                            )
                            Text(
                                "Required to generate dedicated Paystack/Monnify virtual accounts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF92400E),
                            )
                        }
                    }
                }
            }
        }

        // Hero Wallet Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_banner_1797489414122),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    CobaltPrimary.copy(alpha = 0.85f),
                                    AzurePrimary.copy(alpha = 0.90f),
                                )
                            )
                        )
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.wallet_balance_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                                Text(
                                    text = if (hideBalance) "₦ ••••••" else formatNaira(account?.walletBalanceKobo ?: 0L),
                                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFontFamily),
                                    color = Color.White,
                                )
                            }

                            IconButton(
                                onClick = { hideBalance = !hideBalance },
                                modifier = Modifier.testTag("toggle_balance_button"),
                            ) {
                                Icon(
                                    imageVector = if (hideBalance) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = "Toggle wallet balance visibility",
                                    tint = Color.White,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!account?.virtualAccountNumber.isNullOrBlank()) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.clickable {
                                        clipboard.setText(AnnotatedString(account?.virtualAccountNumber ?: ""))
                                        onShowMessage("Account number copied")
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Column {
                                            Text(
                                                text = account?.virtualAccountBank ?: "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.85f),
                                            )
                                            Text(
                                                text = account?.virtualAccountNumber ?: "",
                                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                                color = Color.White,
                                            )
                                        }
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = "Copy virtual account",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Instant DVA & Card Funding",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                            }

                            Button(
                                onClick = onAddMoneyClick,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = CobaltPrimary,
                                ),
                                modifier = Modifier.testTag("add_money_button"),
                            ) {
                                Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.add_money), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Adnan AI Advisor Card
        item {
            AdnanAiBannerCard(onOpenAiAssistant = onOpenAiAssistant)
        }

        // Available Services Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.available_services), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onViewAllServices) {
                    Text("All 11 Services")
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                featuredServices.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { tile ->
                            ServiceTileCard(
                                tile = tile,
                                onClick = { onSelectService(tile) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_service_${tile.id}"),
                            )
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.recent_transactions), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onViewAllHistory) {
                    Text("View History")
                }
            }
        }

        if (transactions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("No transactions yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Fund your wallet and pick any VTU service above to get started.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(transactions.take(5), key = { it.id }) { tx ->
                TransactionRowCard(tx = tx, onClick = { onOpenTransactionReceipt(tx) })
            }
        }
    }
}
