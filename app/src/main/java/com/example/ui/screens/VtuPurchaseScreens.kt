package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.NairaFormatter
import com.example.data.model.NetworkProvider
import com.example.data.model.NigerianValidators
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.VtuTransaction
import com.example.ui.components.NetworkSelectorRow
import com.example.ui.components.OrderConfirmationDialog
import com.example.ui.components.TransactionItemCard
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun DataPurchaseScreen(
    plans: List<ServiceCatalogItem>,
    isSubmitting: Boolean,
    onPurchase: (ServiceCatalogItem, String) -> Unit
) {
    var phone by remember { mutableStateOf("") }
    var selectedNetwork by remember { mutableStateOf(NetworkProvider.MTN) }
    var autoDetectedHint by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var selectedPlan by remember { mutableStateOf<ServiceCatalogItem?>(null) }
    var confirmPlan by remember { mutableStateOf<ServiceCatalogItem?>(null) }

    val categories = listOf("ALL", "DAILY", "WEEKLY", "MONTHLY", "SME")
    val filteredPlans = remember(plans, selectedNetwork, selectedCategory) {
        plans.filter { plan ->
            plan.provider.equals(selectedNetwork.code, ignoreCase = true) &&
                (selectedCategory == "ALL" || plan.category.equals(selectedCategory, ignoreCase = true))
        }
    }

    if (confirmPlan != null) {
        val plan = confirmPlan!!
        OrderConfirmationDialog(
            title = "Confirm Data Purchase",
            details = listOf(
                "Network" to plan.provider,
                "Plan" to "${plan.name} (${plan.allowance})",
                "Validity" to plan.validity,
                "Recipient" to NigerianValidators.normalizePhone(phone),
                "Amount" to NairaFormatter.formatKoboWithDecimals(plan.sellingPriceKobo)
            ),
            onConfirm = {
                confirmPlan = null
                onPurchase(plan, phone)
            },
            onDismiss = { confirmPlan = null }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OutlinedTextField(
                value = phone,
                onValueChange = { raw ->
                    phone = raw.filter { it.isDigit() || it == '+' }.take(14)
                    val detected = NetworkProvider.detectFromPhone(phone)
                    if (detected != null) {
                        selectedNetwork = detected
                        autoDetectedHint = "Auto-detected: ${detected.displayName}"
                    } else {
                        autoDetectedHint = null
                    }
                },
                label = { Text("Recipient Phone Number") },
                placeholder = { Text("e.g. 08031234567") },
                supportingText = autoDetectedHint?.let { hint -> { Text(hint) } },
                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("data_phone_input")
            )
        }

        item {
            Text("Select Network", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            NetworkSelectorRow(
                selected = selectedNetwork,
                onSelect = { selectedNetwork = it; selectedPlan = null }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        if (filteredPlans.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "No ${selectedNetwork.code} $selectedCategory plans loaded yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Data plans are retrieved dynamically from the connected VTU provider backend or seeded by an Admin in the Admin Dashboard.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredPlans, key = { it.id }) { plan ->
                val isSelected = selectedPlan?.id == plan.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedPlan = plan }
                        .testTag("data_plan_${plan.providerPlanCode}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${plan.allowance} • ${plan.category}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${plan.name} • Valid ${plan.validity}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = NairaFormatter.formatKobo(plan.sellingPriceKobo),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    if (selectedPlan != null) confirmPlan = selectedPlan
                },
                enabled = !isSubmitting && selectedPlan != null && NigerianValidators.isValidNigerianPhone(phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("buy_data_submit_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                } else {
                    Text(
                        text = selectedPlan?.let { "Continue • ${NairaFormatter.formatKobo(it.sellingPriceKobo)}" }
                            ?: "Select Plan & Enter Phone",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun AirtimePurchaseScreen(
    isSubmitting: Boolean,
    onPurchase: (NetworkProvider, String, Long) -> Unit
) {
    var phone by remember { mutableStateOf("") }
    var selectedNetwork by remember { mutableStateOf(NetworkProvider.MTN) }
    var amountText by remember { mutableStateOf("500") }
    var showConfirm by remember { mutableStateOf(false) }

    val quickAmounts = listOf(100L, 200L, 500L, 1000L, 2000L, 5000L)
    val parsedAmount = amountText.toLongOrNull() ?: 0L

    if (showConfirm) {
        OrderConfirmationDialog(
            title = "Confirm Airtime VTU",
            details = listOf(
                "Network" to selectedNetwork.displayName,
                "Recipient" to NigerianValidators.normalizePhone(phone),
                "Amount" to NairaFormatter.formatKoboWithDecimals(parsedAmount * 100L),
                "Payment" to "IB DATA Wallet"
            ),
            onConfirm = {
                showConfirm = false
                onPurchase(selectedNetwork, phone, parsedAmount)
            },
            onDismiss = { showConfirm = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OutlinedTextField(
                value = phone,
                onValueChange = { raw ->
                    phone = raw.filter { it.isDigit() || it == '+' }.take(14)
                    NetworkProvider.detectFromPhone(phone)?.let { selectedNetwork = it }
                },
                label = { Text("Recipient Phone Number") },
                placeholder = { Text("e.g. 08031234567") },
                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("airtime_phone_input")
            )
        }

        item {
            Text("Select Network", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            NetworkSelectorRow(selected = selectedNetwork, onSelect = { selectedNetwork = it })
        }

        item {
            Text("Quick Amounts (₦)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickAmounts.forEach { amt ->
                    FilterChip(
                        selected = parsedAmount == amt,
                        onClick = { amountText = amt.toString() },
                        label = { Text("₦$amt") }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(6) },
                label = { Text("Amount (₦50 – ₦50,000)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("airtime_amount_input")
            )
        }

        item {
            Button(
                onClick = { showConfirm = true },
                enabled = !isSubmitting && NigerianValidators.isValidNigerianPhone(phone) && parsedAmount in 50L..50000L,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("buy_airtime_submit_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                } else {
                    Text("Buy Airtime • ₦$parsedAmount", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun RechargePinScreen(
    pinHistory: List<VtuTransaction>,
    isSubmitting: Boolean,
    onGenerate: (NetworkProvider, Long, Int) -> Unit,
    onOpenReceipt: (VtuTransaction) -> Unit
) {
    var selectedNetwork by remember { mutableStateOf(NetworkProvider.MTN) }
    var denomination by remember { mutableLongStateOf(200L) }
    var quantity by remember { mutableIntStateOf(1) }
    var showConfirm by remember { mutableStateOf(false) }

    val denominations = listOf(100L, 200L, 500L, 1000L)
    val totalNaira = denomination * quantity

    if (showConfirm) {
        OrderConfirmationDialog(
            title = "Generate Authorized Recharge PINs",
            details = listOf(
                "Network" to selectedNetwork.code,
                "Denomination" to "₦$denomination",
                "Quantity" to "$quantity PIN(s)",
                "Total Cost" to NairaFormatter.formatKoboWithDecimals(totalNaira * 100L)
            ),
            onConfirm = {
                showConfirm = false
                onGenerate(selectedNetwork, denomination, quantity)
            },
            onDismiss = { showConfirm = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "PINs & serial numbers are issued strictly by your authorized VTU PIN API provider after order confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        item {
            Text("Select Network", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            NetworkSelectorRow(selected = selectedNetwork, onSelect = { selectedNetwork = it })
        }

        item {
            Text("Denomination (₦)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                denominations.forEach { d ->
                    FilterChip(
                        selected = denomination == d,
                        onClick = { denomination = d },
                        label = { Text("₦$d") }
                    )
                }
            }
        }

        item {
            Text("Quantity (1 – 20)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { if (quantity > 1) quantity-- }) { Text("-") }
                Text(
                    text = "$quantity",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = { if (quantity < 20) quantity++ }) { Text("+") }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Total: ₦$totalNaira",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            Button(
                onClick = { showConfirm = true },
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("generate_pin_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                } else {
                    Text("Request $quantity x ₦$denomination e-PINs", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Text("Recharge PIN History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (pinHistory.isEmpty()) {
            item {
                Text(
                    "No recharge PIN batches requested yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(pinHistory, key = { it.reference }) { tx ->
                TransactionItemCard(tx = tx, onClick = { onOpenReceipt(tx) })
            }
        }
    }
}
