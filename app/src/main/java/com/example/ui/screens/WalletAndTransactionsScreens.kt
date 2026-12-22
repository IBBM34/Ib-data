package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.NairaFormatter
import com.example.data.model.PaymentMethod
import com.example.data.model.PlatformConfig
import com.example.data.model.ServiceType
import com.example.data.model.TransactionStatus
import com.example.data.model.UserProfile
import com.example.data.model.VtuTransaction
import com.example.ui.components.OrderConfirmationDialog
import com.example.ui.components.TransactionItemCard
import com.example.ui.theme.Emerald950
import com.example.ui.theme.Gold500
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PureWhite

@Composable
fun WalletScreen(
    profile: UserProfile?,
    platformConfig: PlatformConfig,
    transactions: List<VtuTransaction>,
    isSubmitting: Boolean,
    onInitiateFunding: (Long, PaymentMethod) -> Unit,
    onOpenReceipt: (VtuTransaction) -> Unit
) {
    var amountText by remember { mutableStateOf("2000") }
    var selectedGateway by remember { mutableStateOf(PaymentMethod.PAYSTACK) }
    var showConfirm by remember { mutableStateOf(false) }

    val parsedAmount = amountText.toLongOrNull() ?: 0L
    val minNaira = platformConfig.minFundingKobo / 100L
    val maxNaira = platformConfig.maxFundingKobo / 100L
    val walletTransactions = remember(transactions) {
        transactions.filter {
            it.serviceType == ServiceType.WALLET_FUND.name ||
                it.serviceType == ServiceType.REFUND.name ||
                it.serviceType == ServiceType.REFERRAL_BONUS.name
        }
    }

    if (showConfirm) {
        OrderConfirmationDialog(
            title = "Initialize Wallet Funding",
            details = listOf(
                "Gateway" to selectedGateway.label,
                "Amount" to NairaFormatter.formatKoboWithDecimals(parsedAmount * 100L),
                "Customer" to (profile?.email ?: "")
            ),
            confirmLabel = "Proceed to Gateway",
            onConfirm = {
                showConfirm = false
                onInitiateFunding(parsedAmount, selectedGateway)
            },
            onDismiss = { showConfirm = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_wallet_hero_bg),
                        contentDescription = null,
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Emerald950.copy(alpha = 0.50f))
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "IB DATA Naira Wallet",
                            style = MaterialTheme.typography.labelLarge,
                            color = PureWhite.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = NairaFormatter.formatKoboWithDecimals(profile?.walletBalanceKobo ?: 0L),
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            Column {
                                Text("Total Spent", style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.75f))
                                Text(
                                    NairaFormatter.formatKobo(profile?.totalSpentKobo ?: 0L),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = Gold500,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column {
                                Text("Referral Earnings", style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.75f))
                                Text(
                                    NairaFormatter.formatKobo(profile?.referralEarningsKobo ?: 0L),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = Gold500,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Fund Wallet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }

                    Text("Select Payment Gateway", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(PaymentMethod.PAYSTACK, PaymentMethod.FLUTTERWAVE).forEach { gw ->
                            FilterChip(
                                selected = selectedGateway == gw,
                                onClick = { selectedGateway = gw },
                                label = { Text(gw.label) },
                                modifier = Modifier.testTag("gateway_${gw.name}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1000L, 2000L, 5000L, 10000L, 25000L).forEach { amt ->
                            FilterChip(
                                selected = parsedAmount == amt,
                                onClick = { amountText = amt.toString() },
                                label = { Text("₦$amt") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(7) },
                        label = { Text("Amount (₦$minNaira – ₦$maxNaira)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("fund_amount_input")
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "PCI-compliant checkout: IB DATA never collects or stores card numbers, CVVs, or PINs. Credits are verified via backend webhook.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }

                    Button(
                        onClick = { showConfirm = true },
                        enabled = !isSubmitting && parsedAmount in minNaira..maxNaira,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("fund_wallet_submit_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        } else {
                            Text("Fund ₦$parsedAmount via ${selectedGateway.label}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text("Wallet Credits & Refunds", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        if (walletTransactions.isEmpty()) {
            item {
                Text(
                    "No wallet funding or refund entries yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(walletTransactions, key = { it.reference }) { tx ->
                TransactionItemCard(tx = tx, onClick = { onOpenReceipt(tx) })
            }
        }
    }
}

@Composable
fun TransactionsScreen(
    transactions: List<VtuTransaction>,
    onTransactionClick: (VtuTransaction) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<TransactionStatus?>(null) }

    val filtered = remember(transactions, query, selectedStatus) {
        transactions.filter { tx ->
            val matchesStatus = selectedStatus == null || tx.status.equals(selectedStatus!!.name, ignoreCase = true)
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                tx.reference.contains(q, ignoreCase = true) ||
                tx.provider.contains(q, ignoreCase = true) ||
                tx.recipientTarget.contains(q, ignoreCase = true) ||
                tx.planOrPackageName.contains(q, ignoreCase = true)
            matchesStatus && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Transaction History", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search by reference, phone, meter, provider…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("transactions_search_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedStatus == null,
                    onClick = { selectedStatus = null },
                    label = { Text("All (${transactions.size})") }
                )
                TransactionStatus.entries.forEach { st ->
                    FilterChip(
                        selected = selectedStatus == st,
                        onClick = { selectedStatus = st },
                        label = { Text(st.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No matching transactions found.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filtered, key = { it.reference }) { tx ->
                TransactionItemCard(tx = tx, onClick = { onTransactionClick(tx) })
            }
        }
    }
}
