package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.formatNaira
import com.example.data.formatTimestamp
import com.example.model.CustomerNotification
import com.example.model.VtuServiceTile
import com.example.model.VtuTransaction
import com.example.ui.theme.AirtelRed
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.CablePurple
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EduIndigo
import com.example.ui.theme.ElectricityAmber
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ExamTeal
import com.example.ui.theme.GloGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MtnGold
import com.example.ui.theme.NineMobileEmerald

fun serviceAccentColor(billerOrCode: String): Color = when {
    billerOrCode.contains("MTN", ignoreCase = true) -> MtnGold
    billerOrCode.contains("AIRTEL", ignoreCase = true) -> AirtelRed
    billerOrCode.contains("GLO", ignoreCase = true) -> GloGreen
    billerOrCode.contains("9MOBILE", ignoreCase = true) -> NineMobileEmerald
    billerOrCode.contains("ELECTRIC", ignoreCase = true) -> ElectricityAmber
    billerOrCode.contains("DSTV", ignoreCase = true) ||
        billerOrCode.contains("GOTV", ignoreCase = true) ||
        billerOrCode.contains("STARTIMES", ignoreCase = true) ||
        billerOrCode.contains("CABLE", ignoreCase = true) -> CablePurple
    billerOrCode.contains("EXAM", ignoreCase = true) ||
        billerOrCode.contains("WAEC", ignoreCase = true) ||
        billerOrCode.contains("NECO", ignoreCase = true) ||
        billerOrCode.contains("JAMB", ignoreCase = true) -> ExamTeal
    billerOrCode.contains("EDU", ignoreCase = true) -> EduIndigo
    billerOrCode.contains("WALLET", ignoreCase = true) -> EmeraldSuccess
    else -> AzurePrimary
}

fun serviceIconFor(code: String): ImageVector = when {
    code.contains("DATA", ignoreCase = true) ||
        code.contains("MTN", ignoreCase = true) ||
        code.contains("AIRTEL", ignoreCase = true) ||
        code.contains("GLO", ignoreCase = true) ||
        code.contains("9MOBILE", ignoreCase = true) -> Icons.Filled.Wifi
    code.contains("AIRTIME", ignoreCase = true) -> Icons.Filled.PhoneAndroid
    code.contains("ELECTRIC", ignoreCase = true) -> Icons.Filled.Bolt
    code.contains("DSTV", ignoreCase = true) ||
        code.contains("GOTV", ignoreCase = true) ||
        code.contains("STARTIMES", ignoreCase = true) ||
        code.contains("CABLE", ignoreCase = true) -> Icons.Filled.LiveTv
    code.contains("EXAM", ignoreCase = true) ||
        code.contains("EDU", ignoreCase = true) -> Icons.Filled.School
    code.contains("WALLET", ignoreCase = true) -> Icons.Filled.AccountBalanceWallet
    else -> Icons.Filled.ReceiptLong
}

@Composable
fun ServiceTileCard(
    tile: VtuServiceTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = serviceAccentColor(tile.billerCode)
    val icon = serviceIconFor(tile.billerCode)
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tile.title,
                    tint = if (accent == MtnGold) Color(0xFFB45309) else accent,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(22.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = tile.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun StatusPill(status: String) {
    val (bg, fg) = when (status.uppercase()) {
        "SUCCESS", "OPERATIONAL", "ACTIVE", "RESOLVED", "CREDIT" ->
            EmeraldSuccess.copy(alpha = 0.14f) to EmeraldSuccess
        "PENDING", "DEGRADED", "IN_REVIEW", "OPEN" ->
            AmberWarning.copy(alpha = 0.16f) to Color(0xFFB45309)
        else -> CrimsonError.copy(alpha = 0.14f) to CrimsonError
    }
    Surface(color = bg, shape = CircleShape) {
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: VtuTransaction,
    onClick: () -> Unit,
) {
    val isCredit = tx.txType == "CREDIT"
    val accent = if (isCredit) EmeraldSuccess else serviceAccentColor(tx.serviceCode)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = serviceIconFor(tx.category),
                    contentDescription = tx.title,
                    tint = if (accent == MtnGold) Color(0xFFB45309) else accent,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(20.dp),
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${tx.beneficiary} • ${formatTimestamp(tx.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${if (isCredit) "+" else "-"}${formatNaira(tx.amountKobo)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                    color = if (isCredit) EmeraldSuccess else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                StatusPill(tx.status)
            }
        }
    }
}

@Composable
fun ReceiptDialog(
    tx: VtuTransaction,
    onDismiss: () -> Unit,
    onCopied: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Receipt verified",
                tint = EmeraldSuccess,
                modifier = Modifier.size(36.dp),
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Transaction Receipt", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = formatNaira(tx.amountKobo),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
                    color = AzurePrimary,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ReceiptField("Service", tx.title)
                ReceiptField("Beneficiary", tx.beneficiary)
                ReceiptField("Provider / Gateway", tx.provider)
                ReceiptField("Status", tx.status)
                ReceiptField("Reference", tx.reference, monospace = true)
                ReceiptField("Balance Before", formatNaira(tx.balanceBeforeKobo), monospace = true)
                ReceiptField("Balance After", formatNaira(tx.balanceAfterKobo), monospace = true)
                ReceiptField("Date", formatTimestamp(tx.createdAt))

                if (!tx.tokenOrPin.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Meter Token / Exam PIN", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = tx.tokenOrPin,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(tx.tokenOrPin))
                                    onCopied("Token/PIN copied")
                                }
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy token or PIN", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (!tx.receiptNote.isNullOrBlank()) {
                    Text(
                        text = tx.receiptNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val summary = "ADNAN DATA RECEIPT\nRef: ${tx.reference}\nService: ${tx.title}\nBeneficiary: ${tx.beneficiary}\nAmount: ${formatNaira(tx.amountKobo)}\nStatus: ${tx.status}" +
                        if (!tx.tokenOrPin.isNullOrBlank()) "\nToken/PIN: ${tx.tokenOrPin}" else ""
                    clipboard.setText(AnnotatedString(summary))
                    onCopied("Receipt copied to clipboard")
                }
            ) {
                Text("Copy Receipt")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun ReceiptField(label: String, value: String, monospace: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = if (monospace) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    notifications: List<CustomerNotification>,
    onMarkRead: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = AzurePrimary)
                Text("Notifications", style = MaterialTheme.typography.headlineSmall)
            }
            HorizontalDivider()
            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No notifications yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(notifications, key = { it.id }) { notif ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (notif.unread) onMarkRead(notif.id) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (notif.unread) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(notif.title, style = MaterialTheme.typography.titleSmall)
                                    if (notif.unread) {
                                        Surface(color = AzurePrimary, shape = CircleShape) {
                                            Text(
                                                "NEW",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(notif.body, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    formatTimestamp(notif.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
