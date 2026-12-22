package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AccountStatus
import com.example.data.model.AdminAccount
import com.example.data.model.AuditLog
import com.example.data.model.NairaFormatter
import com.example.data.model.PlatformConfig
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.SupportTicket
import com.example.data.model.TicketStatus
import com.example.data.model.TransactionStatus
import com.example.data.model.UserProfile
import com.example.data.model.VtuTransaction
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.ReceiptExporter

private enum class AdminSection(val label: String) {
    OVERVIEW("Overview"),
    USERS("Users"),
    CATALOG("Plans & Margins"),
    TRANSACTIONS("Transactions"),
    SUPPORT("Support & Logs")
}

@Composable
fun AdminDashboardScreen(
    adminAccount: AdminAccount,
    adminViewModel: AdminViewModel,
    platformConfig: PlatformConfig,
    catalog: List<ServiceCatalogItem>,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val usersState by adminViewModel.allUsersState.collectAsStateWithLifecycle()
    val txState by adminViewModel.allTransactionsState.collectAsStateWithLifecycle()
    val ticketsState by adminViewModel.allTicketsState.collectAsStateWithLifecycle()
    val logsState by adminViewModel.auditLogsState.collectAsStateWithLifecycle()
    val banner by adminViewModel.adminBanner.collectAsStateWithLifecycle()
    val isBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()

    var section by remember { mutableStateOf(AdminSection.OVERVIEW) }
    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val transactions = (txState as? UiState.Success)?.data ?: emptyList()
    val tickets = (ticketsState as? UiState.Success)?.data ?: emptyList()
    val logs = (logsState as? UiState.Success)?.data ?: emptyList()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("IB DATA Admin Panel", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${adminAccount.role} • ${adminAccount.email}", style = MaterialTheme.typography.labelSmall)
            }
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.padding(end = 12.dp), strokeWidth = 2.dp)
            }
        }

        banner?.let { b ->
            Surface(
                color = if (b.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(b.message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { adminViewModel.clearBanner() }) { Text("Dismiss") }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminSection.entries.forEach { tab ->
                FilterChip(
                    selected = section == tab,
                    onClick = { section = tab },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("admin_tab_${tab.name}")
                )
            }
        }

        when (section) {
            AdminSection.OVERVIEW -> AdminOverviewTab(users, transactions, tickets)
            AdminSection.USERS -> AdminUsersTab(
                users = users,
                onToggleSuspend = { uid, suspend -> adminViewModel.toggleUserSuspension(uid, suspend) },
                onSendNotice = { uid, title, msg -> adminViewModel.sendNotification(uid, title, msg) }
            )
            AdminSection.CATALOG -> AdminCatalogTab(
                catalog = catalog,
                config = platformConfig,
                onSeedCatalog = { adminViewModel.seedNigerianCatalog() },
                onSavePlan = { adminViewModel.upsertServiceItem(it) },
                onDeletePlan = { adminViewModel.deleteServiceItem(it) },
                onSaveConfig = { adminViewModel.updatePlatformConfig(it) }
            )
            AdminSection.TRANSACTIONS -> AdminTransactionsTab(
                transactions = transactions,
                onRefund = { adminViewModel.processRefund(it) }
            )
            AdminSection.SUPPORT -> AdminSupportAndLogsTab(
                tickets = tickets,
                logs = logs,
                onReplyTicket = { id, status, reply -> adminViewModel.replyTicket(id, status, reply) }
            )
        }
    }
}

@Composable
private fun AdminOverviewTab(
    users: List<UserProfile>,
    transactions: List<VtuTransaction>,
    tickets: List<SupportTicket>
) {
    val context = LocalContext.current
    val totalWalletKobo = users.sumOf { it.walletBalanceKobo }
    val successful = transactions.filter { it.status == TransactionStatus.SUCCESSFUL.name }
    val failedCount = transactions.count { it.status == TransactionStatus.FAILED.name }
    val pendingCount = transactions.count { it.status == TransactionStatus.PENDING.name }
    val totalRevenueKobo = successful.sumOf { it.amountKobo }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminKpiCard("Registered Users", "${users.size}", Modifier.weight(1f))
                AdminKpiCard("Total Transactions", "${transactions.size}", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminKpiCard("Successful Revenue", NairaFormatter.formatKobo(totalRevenueKobo), Modifier.weight(1f))
                AdminKpiCard("Total Wallet Liability", NairaFormatter.formatKobo(totalWalletKobo), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminKpiCard("Successful", "${successful.size}", Modifier.weight(1f))
                AdminKpiCard("Pending", "$pendingCount", Modifier.weight(1f))
                AdminKpiCard("Failed", "$failedCount", Modifier.weight(1f))
            }
        }
        item {
            AdminKpiCard("Open Support Tickets", "${tickets.count { it.status != TicketStatus.RESOLVED.name }}", Modifier.fillMaxWidth())
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export Financial Reports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val csv = ReceiptExporter.buildCsvFinancialReport(transactions)
                                ReceiptExporter.shareText(context, "IB_DATA_Financial_Report.csv", csv)
                            },
                            modifier = Modifier.weight(1f).testTag("export_csv_report_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Excel / CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                val html = ReceiptExporter.buildHtmlPrintableReport(transactions, totalRevenueKobo)
                                ReceiptExporter.shareText(context, "IB_DATA_Report_Printable.html", html)
                            },
                            modifier = Modifier.weight(1f).testTag("export_pdf_report_button")
                        ) {
                            Text("Printable / PDF")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AdminUsersTab(
    users: List<UserProfile>,
    onToggleSuspend: (String, Boolean) -> Unit,
    onSendNotice: (String, String, String) -> Unit
) {
    var targetNoticeUid by remember { mutableStateOf<String?>(null) }
    var noticeTitle by remember { mutableStateOf("") }
    var noticeBody by remember { mutableStateOf("") }

    if (targetNoticeUid != null) {
        AlertDialog(
            onDismissRequest = { targetNoticeUid = null },
            title = { Text("Send Customer Notification") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = noticeTitle, onValueChange = { noticeTitle = it }, label = { Text("Title") })
                    OutlinedTextField(value = noticeBody, onValueChange = { noticeBody = it }, label = { Text("Message") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSendNotice(targetNoticeUid!!, noticeTitle, noticeBody)
                    targetNoticeUid = null
                    noticeTitle = ""
                    noticeBody = ""
                }) { Text("Send") }
            },
            dismissButton = { TextButton(onClick = { targetNoticeUid = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(users, key = { it.userId }) { u ->
            val suspended = u.accountStatus == AccountStatus.SUSPENDED.name
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(u.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${u.email} • ${u.phoneNumber.ifBlank { "No phone" }}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            NairaFormatter.formatKobo(u.walletBalanceKobo),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onToggleSuspend(u.userId, !suspended) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (suspended) "Activate" else "Suspend")
                        }
                        Button(
                            onClick = { targetNoticeUid = u.userId },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Notify")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCatalogTab(
    catalog: List<ServiceCatalogItem>,
    config: PlatformConfig,
    onSeedCatalog: () -> Unit,
    onSavePlan: (ServiceCatalogItem) -> Unit,
    onDeletePlan: (String) -> Unit,
    onSaveConfig: (PlatformConfig) -> Unit
) {
    var providerName by remember(config) { mutableStateOf(config.activeVtuProvider) }
    var profitMargin by remember(config) { mutableStateOf(config.profitMarginPercent.toString()) }
    var referralPct by remember(config) { mutableStateOf(config.referralCommissionPercent.toString()) }
    var announcementTitle by remember(config) { mutableStateOf(config.announcementTitle) }
    var announcementBody by remember(config) { mutableStateOf(config.announcementBody) }
    var maintenanceMode by remember(config) { mutableStateOf(config.maintenanceMode) }
    var showAddPlanDialog by remember { mutableStateOf(false) }

    if (showAddPlanDialog) {
        AddPlanDialog(
            onSave = {
                onSavePlan(it)
                showAddPlanDialog = false
            },
            onDismiss = { showAddPlanDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Provider, Margins & Announcements", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = providerName, onValueChange = { providerName = it }, label = { Text("VTU Provider Name") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = profitMargin,
                            onValueChange = { profitMargin = it },
                            label = { Text("Profit Margin %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = referralPct,
                            onValueChange = { referralPct = it },
                            label = { Text("Referral Comm %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = announcementTitle, onValueChange = { announcementTitle = it }, label = { Text("Announcement Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = announcementBody, onValueChange = { announcementBody = it }, label = { Text("Announcement Body") }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Maintenance Mode")
                        Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
                    }
                    Button(
                        onClick = {
                            onSaveConfig(
                                config.copy(
                                    activeVtuProvider = providerName,
                                    profitMarginPercent = profitMargin.toDoubleOrNull() ?: config.profitMarginPercent,
                                    referralCommissionPercent = referralPct.toDoubleOrNull() ?: config.referralCommissionPercent,
                                    announcementTitle = announcementTitle,
                                    announcementBody = announcementBody,
                                    maintenanceMode = maintenanceMode
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Settings") }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onSeedCatalog,
                    modifier = Modifier.weight(1f).testTag("seed_catalog_button")
                ) {
                    Text("Seed Nigerian Catalog")
                }
                OutlinedButton(
                    onClick = { showAddPlanDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Plan")
                }
            }
        }

        items(catalog, key = { it.id }) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.provider} • ${item.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${item.serviceType} (${item.category}) • Sell: ${NairaFormatter.formatKobo(item.sellingPriceKobo)}", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { onDeletePlan(item.id) }) { Text("Delete") }
                }
            }
        }
    }
}

@Composable
private fun AddPlanDialog(onSave: (ServiceCatalogItem) -> Unit, onDismiss: () -> Unit) {
    var provider by remember { mutableStateOf("MTN") }
    var category by remember { mutableStateOf("SME") }
    var name by remember { mutableStateOf("") }
    var allowance by remember { mutableStateOf("") }
    var validity by remember { mutableStateOf("30 Days") }
    var costNaira by remember { mutableStateOf("260") }
    var sellNaira by remember { mutableStateOf("290") }
    var planCode by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Service Plan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = provider, onValueChange = { provider = it.uppercase() }, label = { Text("Provider (MTN/AIRTEL/GLO/9MOBILE/DSTV)") })
                OutlinedTextField(value = category, onValueChange = { category = it.uppercase() }, label = { Text("Category (SME/DAILY/WEEKLY/MONTHLY/BOUQUET)") })
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Plan Name") })
                OutlinedTextField(value = allowance, onValueChange = { allowance = it }, label = { Text("Allowance (e.g. 2GB)") })
                OutlinedTextField(value = validity, onValueChange = { validity = it }, label = { Text("Validity (e.g. 30 Days)") })
                OutlinedTextField(value = costNaira, onValueChange = { costNaira = it.filter(Char::isDigit) }, label = { Text("Base Cost (₦)") })
                OutlinedTextField(value = sellNaira, onValueChange = { sellNaira = it.filter(Char::isDigit) }, label = { Text("Selling Price (₦)") })
                OutlinedTextField(value = planCode, onValueChange = { planCode = it }, label = { Text("Provider Plan Code") })
            }
        },
        confirmButton = {
            Button(onClick = {
                val serviceType = if (provider in listOf("DSTV", "GOTV", "STARTIMES")) "CABLE" else "DATA"
                onSave(
                    ServiceCatalogItem(
                        serviceType = serviceType,
                        provider = provider,
                        category = category,
                        name = name,
                        allowance = allowance.ifBlank { name },
                        validity = validity,
                        baseCostKobo = (costNaira.toLongOrNull() ?: 100L) * 100L,
                        sellingPriceKobo = (sellNaira.toLongOrNull() ?: 120L) * 100L,
                        providerPlanCode = planCode.ifBlank { "${provider}_${name}".replace(" ", "_") },
                        active = true
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AdminTransactionsTab(
    transactions: List<VtuTransaction>,
    onRefund: (VtuTransaction) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(transactions, key = { it.reference }) { tx ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${tx.provider} • ${tx.planOrPackageName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${tx.customerEmail} • ${tx.reference}", style = MaterialTheme.typography.labelSmall)
                        }
                        StatusPill(statusRaw = tx.status)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            NairaFormatter.formatKoboWithDecimals(tx.amountKobo),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.Bold
                        )
                        if (tx.status == TransactionStatus.FAILED.name || tx.status == TransactionStatus.PENDING.name) {
                            OutlinedButton(onClick = { onRefund(tx) }) {
                                Text("Authorize Refund")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSupportAndLogsTab(
    tickets: List<SupportTicket>,
    logs: List<AuditLog>,
    onReplyTicket: (String, TicketStatus, String) -> Unit
) {
    var replyingTicket by remember { mutableStateOf<SupportTicket?>(null) }
    var replyText by remember { mutableStateOf("") }

    if (replyingTicket != null) {
        AlertDialog(
            onDismissRequest = { replyingTicket = null },
            title = { Text("Resolve Ticket") },
            text = {
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    label = { Text("Support Response") },
                    minLines = 3
                )
            },
            confirmButton = {
                Button(onClick = {
                    onReplyTicket(replyingTicket!!.id, TicketStatus.RESOLVED, replyText)
                    replyingTicket = null
                    replyText = ""
                }) { Text("Mark Resolved") }
            },
            dismissButton = { TextButton(onClick = { replyingTicket = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Customer Support Complaints (${tickets.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(tickets, key = { it.id }) { t ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${t.subject} (${t.status})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${t.customerEmail}: ${t.message}", style = MaterialTheme.typography.bodySmall)
                    if (t.status != TicketStatus.RESOLVED.name) {
                        TextButton(onClick = { replyingTicket = t }) { Text("Reply & Resolve") }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Immutable Admin Audit Logs (${logs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(logs.take(30), key = { it.id }) { log ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("${log.action} • ${log.targetId}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("${log.adminEmail}: ${log.details}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
