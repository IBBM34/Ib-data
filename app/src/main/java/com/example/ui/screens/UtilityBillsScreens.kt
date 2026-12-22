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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CableProvider
import com.example.data.model.ElectricityDisco
import com.example.data.model.NairaFormatter
import com.example.data.model.NigerianValidators
import com.example.data.model.ServiceCatalogItem
import com.example.ui.components.OrderConfirmationDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.VerificationResultUi

@Composable
fun ElectricityScreen(
    isSubmitting: Boolean,
    verification: VerificationResultUi,
    onVerifyMeter: (ElectricityDisco, String, String) -> Unit,
    onPay: (ElectricityDisco, String, String, Long) -> Unit
) {
    var selectedDisco by remember { mutableStateOf(ElectricityDisco.AEDC) }
    var meterType by remember { mutableStateOf("PREPAID") }
    var meterNumber by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("2000") }
    var showConfirm by remember { mutableStateOf(false) }

    val parsedAmount = amountText.toLongOrNull() ?: 0L

    if (showConfirm) {
        OrderConfirmationDialog(
            title = "Confirm Electricity Payment",
            details = listOf(
                "Provider" to selectedDisco.displayName,
                "Meter Type" to meterType,
                "Meter Number" to meterNumber.filter { it.isDigit() },
                "Amount" to NairaFormatter.formatKoboWithDecimals(parsedAmount * 100L)
            ),
            onConfirm = {
                showConfirm = false
                onPay(selectedDisco, meterType, meterNumber, parsedAmount)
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
            Text("Distribution Company (DisCo)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElectricityDisco.entries.forEach { disco ->
                    FilterChip(
                        selected = disco == selectedDisco,
                        onClick = { selectedDisco = disco },
                        label = { Text(disco.code) },
                        modifier = Modifier.testTag("disco_${disco.code}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${selectedDisco.displayName} • ${selectedDisco.region}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Text("Meter Type", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("PREPAID", "POSTPAID").forEach { type ->
                    FilterChip(
                        selected = meterType == type,
                        onClick = { meterType = type },
                        label = { Text(type) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = meterNumber,
                    onValueChange = { meterNumber = it.filter { ch -> ch.isDigit() }.take(13) },
                    label = { Text("Meter Number") },
                    leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("meter_number_input")
                )
                OutlinedButton(
                    onClick = { onVerifyMeter(selectedDisco, meterNumber, meterType) },
                    enabled = !verification.isLoading,
                    modifier = Modifier.height(54.dp).testTag("verify_meter_button")
                ) {
                    if (verification.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Verify")
                    }
                }
            }
        }

        if (verification.verifiedName != null || verification.note != null) {
            item {
                VerificationStatusCard(verification = verification)
            }
        }

        item {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(7) },
                label = { Text("Amount (₦500 – ₦250,000)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("electricity_amount_input")
            )
        }

        item {
            Button(
                onClick = { showConfirm = true },
                enabled = !isSubmitting && NigerianValidators.isValidMeterNumber(meterNumber) && parsedAmount in 500L..250000L,
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("pay_electricity_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                } else {
                    Text("Pay Electricity • ₦$parsedAmount", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun CableTvScreen(
    packages: List<ServiceCatalogItem>,
    isSubmitting: Boolean,
    verification: VerificationResultUi,
    onVerifySmartcard: (CableProvider, String) -> Unit,
    onSubscribe: (CableProvider, String, ServiceCatalogItem) -> Unit
) {
    var selectedProvider by remember { mutableStateOf(CableProvider.DSTV) }
    var smartcard by remember { mutableStateOf("") }
    var selectedPackage by remember { mutableStateOf<ServiceCatalogItem?>(null) }
    var confirmPkg by remember { mutableStateOf<ServiceCatalogItem?>(null) }

    val providerPackages = remember(packages, selectedProvider) {
        packages.filter { it.provider.equals(selectedProvider.code, ignoreCase = true) }
    }

    if (confirmPkg != null) {
        val pkg = confirmPkg!!
        OrderConfirmationDialog(
            title = "Confirm Cable TV Renewal",
            details = listOf(
                "Provider" to selectedProvider.displayName,
                "Smartcard / IUC" to smartcard.filter { it.isDigit() },
                "Bouquet" to pkg.name,
                "Validity" to pkg.validity,
                "Amount" to NairaFormatter.formatKoboWithDecimals(pkg.sellingPriceKobo)
            ),
            onConfirm = {
                confirmPkg = null
                onSubscribe(selectedProvider, smartcard, pkg)
            },
            onDismiss = { confirmPkg = null }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Select Cable Provider", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                CableProvider.entries.forEach { cp ->
                    FilterChip(
                        selected = cp == selectedProvider,
                        onClick = { selectedProvider = cp; selectedPackage = null },
                        label = { Text(cp.displayName) },
                        modifier = Modifier.testTag("cable_${cp.code}")
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = smartcard,
                    onValueChange = { smartcard = it.filter { ch -> ch.isDigit() }.take(12) },
                    label = { Text("Smartcard / IUC Number") },
                    leadingIcon = { Icon(Icons.Filled.Tv, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("smartcard_input")
                )
                OutlinedButton(
                    onClick = { onVerifySmartcard(selectedProvider, smartcard) },
                    enabled = !verification.isLoading,
                    modifier = Modifier.height(54.dp).testTag("verify_smartcard_button")
                ) {
                    if (verification.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Verify")
                    }
                }
            }
        }

        if (verification.verifiedName != null || verification.note != null) {
            item {
                VerificationStatusCard(verification = verification)
            }
        }

        item {
            Text("Subscription Bouquets", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }

        if (providerPackages.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No ${selectedProvider.displayName} bouquets loaded yet. Seed the catalog in Admin Dashboard or connect your VTU backend.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(providerPackages, key = { it.id }) { pkg ->
                val isSelected = selectedPackage?.id == pkg.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedPackage = pkg }
                        .testTag("cable_pkg_${pkg.providerPlanCode}"),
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
                            Text(pkg.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${pkg.allowance} • ${pkg.validity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = NairaFormatter.formatKobo(pkg.sellingPriceKobo),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = { if (selectedPackage != null) confirmPkg = selectedPackage },
                enabled = !isSubmitting && selectedPackage != null && NigerianValidators.isValidSmartcard(smartcard),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("renew_cable_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                } else {
                    Text(
                        text = selectedPackage?.let { "Renew ${it.name} • ${NairaFormatter.formatKobo(it.sellingPriceKobo)}" }
                            ?: "Select Bouquet & Enter Smartcard",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun VerificationStatusCard(verification: VerificationResultUi) {
    Surface(
        color = if (verification.isError) MaterialTheme.colorScheme.errorContainer
        else MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = null,
                tint = if (verification.isError) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                verification.verifiedName?.let {
                    Text(it, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                verification.subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
                verification.note?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
