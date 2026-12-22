package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdminAccount
import com.example.data.model.NairaFormatter
import com.example.data.model.PlatformConfig
import com.example.data.model.ReferralRecord
import com.example.data.model.SupportTicket
import com.example.data.model.UserProfile
import com.example.ui.theme.Gold500
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.ReceiptExporter

@Composable
fun ProfileAndSupportScreen(
    profile: UserProfile?,
    adminAccount: AdminAccount?,
    platformConfig: PlatformConfig,
    referrals: List<ReferralRecord>,
    tickets: List<SupportTicket>,
    darkModeEnabled: Boolean,
    isSubmitting: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSubmitTicket: (subject: String, txRef: String, message: String) -> Unit,
    onOpenAdminPanel: () -> Unit,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val whatsappDigits = stringResource(R.string.whatsapp_support_number)
    var showSupportDialog by remember { mutableStateOf(false) }
    var legalDialogTitle by remember { mutableStateOf<String?>(null) }
    var legalDialogBody by remember { mutableStateOf("") }

    if (showSupportDialog) {
        SupportTicketDialog(
            isSubmitting = isSubmitting,
            onSubmit = { subj, ref, msg ->
                onSubmitTicket(subj, ref, msg)
                showSupportDialog = false
            },
            onDismiss = { showSupportDialog = false }
        )
    }

    if (legalDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { legalDialogTitle = null },
            title = { Text(legalDialogTitle!!) },
            text = { Text(legalDialogBody, style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { legalDialogTitle = null }) { Text("Close") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Header Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = profile?.fullName ?: "IB DATA Customer",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = profile?.email.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!profile?.phoneNumber.isNullOrBlank()) {
                        Text(
                            text = "Phone: ${profile?.phoneNumber}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = profile?.accountStatus ?: "ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (adminAccount != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = adminAccount.role,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Admin Panel Entry (RBAC-gated)
        if (adminAccount != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    border = BorderStroke(1.dp, Gold500)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("IB DATA Admin Dashboard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Manage users, plans, margins, refunds & reports", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Button(
                            onClick = onOpenAdminPanel,
                            modifier = Modifier.testTag("open_admin_dashboard_button")
                        ) {
                            Text("Open")
                        }
                    }
                }
            }
        }

        // Referral Dashboard Card
        item {
            val code = profile?.referralCode.orEmpty()
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Redeem, contentDescription = null, tint = Gold500)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Refer & Earn (${platformConfig.referralCommissionPercent}%)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Invite friends to IB DATA and earn ${platformConfig.referralCommissionPercent}% commission when they fund and transact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Your Code", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = code.ifBlank { "Generating…" },
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total Earned", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = NairaFormatter.formatKobo(profile?.referralEarningsKobo ?: 0L),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                ReceiptExporter.copyToClipboard(context, "IB DATA Referral Code", code)
                                onMessage("Referral code copied: $code")
                            },
                            modifier = Modifier.weight(1f).testTag("copy_referral_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Code")
                        }
                        Button(
                            onClick = {
                                ReceiptExporter.shareText(
                                    context,
                                    "Join IB DATA",
                                    "Buy cheap MTN, Airtel, Glo & 9mobile data, pay NEPA & DStv on IB DATA! Use my referral code: $code"
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("share_referral_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Link")
                        }
                    }
                    if (referrals.isNotEmpty()) {
                        Text("Recent Referrals (${referrals.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        referrals.take(3).forEach { r ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(r.referredLabel, style = MaterialTheme.typography.bodySmall)
                                Text("${NairaFormatter.formatKobo(r.commissionKobo)} (${r.status})", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        // Preferences
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("App Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dark Mode", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = darkModeEnabled,
                            onCheckedChange = onToggleDarkMode,
                            modifier = Modifier.testTag("profile_dark_mode_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Transaction & Promo Notifications", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = profile?.notificationsEnabled ?: true,
                            onCheckedChange = onToggleNotifications,
                            modifier = Modifier.testTag("profile_notifications_switch")
                        )
                    }
                }
            }
        }

        // Customer Support & Legal
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Support & Policies", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { showSupportDialog = true },
                            modifier = Modifier.weight(1f).testTag("open_support_ticket_button")
                        ) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Ticket")
                        }
                        OutlinedButton(
                            onClick = {
                                ReceiptExporter.openWhatsAppSupport(
                                    context,
                                    whatsappDigits,
                                    "Hello IB DATA Support, my account email is ${profile?.email.orEmpty()}."
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("whatsapp_support_button")
                        ) {
                            Text("WhatsApp")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(
                            onClick = {
                                legalDialogTitle = "Privacy Policy"
                                legalDialogBody = "IB DATA collects only your Google-verified name, email, Nigerian phone number, and transaction records strictly for VTU fulfillment, receipts, and fraud prevention. Card PINs, CVVs, and raw payment card data are never collected or stored."
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Policy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Privacy Policy")
                        }
                        TextButton(
                            onClick = {
                                legalDialogTitle = "Terms and Conditions"
                                legalDialogBody = "All VTU, recharge PIN, electricity, and cable TV orders are processed via authorized Nigerian aggregators. Orders remain PENDING until provider confirmation. Failed debits are eligible for authorized admin wallet refunds."
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Terms")
                        }
                    }
                }
            }
        }

        if (tickets.isNotEmpty()) {
            item {
                Text("My Support Tickets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(tickets, key = { it.id }) { ticket ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ticket.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(ticket.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(ticket.message, style = MaterialTheme.typography.bodySmall)
                        if (!ticket.adminReply.isNullOrBlank()) {
                            Text("Support Reply: ${ticket.adminReply}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SupportTicketDialog(
    isSubmitting: Boolean,
    onSubmit: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var txRef by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Submit Support Ticket") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ticket_subject_input")
                )
                OutlinedTextField(
                    value = txRef,
                    onValueChange = { txRef = it },
                    label = { Text("Transaction Ref (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Describe the issue") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("ticket_message_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(subject, txRef, message) },
                enabled = !isSubmitting && subject.trim().length >= 3 && message.trim().length >= 5,
                modifier = Modifier.testTag("submit_ticket_button")
            ) {
                Text("Submit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
