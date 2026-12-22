package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CableProvider
import com.example.data.model.ElectricityDisco
import com.example.data.model.NetworkProvider
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.VtuTransaction
import com.example.ui.viewmodel.VerificationResultUi

enum class ServiceDestination(
    val title: String,
    val description: String,
    val icon: ImageVector
) {
    DATA("Mobile Data Subscription", "MTN, Airtel, Glo & 9mobile SME, Daily, Weekly & Monthly plans", Icons.Filled.Wifi),
    AIRTIME("Airtime Recharge", "Instant VTU top-up for all Nigerian GSM networks", Icons.Filled.PhoneAndroid),
    RECHARGE_PIN("Recharge Card PINs", "Authorized carrier e-PIN generation with serial & export", Icons.Filled.ConfirmationNumber),
    ELECTRICITY("Electricity Bill Payment", "AEDC, EKEDC, IKEDC, IBEDC, PHED, KEDCO, BEDC, JED & EEDC", Icons.Filled.Bolt),
    CABLE_TV("Cable TV Subscription", "DStv, GOtv & StarTimes smartcard verification & renewal", Icons.Filled.Tv)
}

@Composable
fun ServicesHubScreen(
    activeDestination: ServiceDestination?,
    catalog: List<ServiceCatalogItem>,
    pinHistory: List<VtuTransaction>,
    isSubmitting: Boolean,
    meterVerification: VerificationResultUi,
    smartcardVerification: VerificationResultUi,
    onSelectDestination: (ServiceDestination?) -> Unit,
    onBuyData: (ServiceCatalogItem, String) -> Unit,
    onBuyAirtime: (NetworkProvider, String, Long) -> Unit,
    onGeneratePins: (NetworkProvider, Long, Int) -> Unit,
    onVerifyMeter: (ElectricityDisco, String, String) -> Unit,
    onPayElectricity: (ElectricityDisco, String, String, Long) -> Unit,
    onVerifySmartcard: (CableProvider, String) -> Unit,
    onSubscribeCable: (CableProvider, String, ServiceCatalogItem) -> Unit,
    onOpenReceipt: (VtuTransaction) -> Unit
) {
    if (activeDestination != null) {
        BackHandler { onSelectDestination(null) }
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onSelectDestination(null) },
                    modifier = Modifier.testTag("service_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Services"
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = activeDestination.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            when (activeDestination) {
                ServiceDestination.DATA -> DataPurchaseScreen(
                    plans = catalog.filter { it.serviceType == "DATA" && it.active },
                    isSubmitting = isSubmitting,
                    onPurchase = onBuyData
                )
                ServiceDestination.AIRTIME -> AirtimePurchaseScreen(
                    isSubmitting = isSubmitting,
                    onPurchase = onBuyAirtime
                )
                ServiceDestination.RECHARGE_PIN -> RechargePinScreen(
                    pinHistory = pinHistory,
                    isSubmitting = isSubmitting,
                    onGenerate = onGeneratePins,
                    onOpenReceipt = onOpenReceipt
                )
                ServiceDestination.ELECTRICITY -> ElectricityScreen(
                    isSubmitting = isSubmitting,
                    verification = meterVerification,
                    onVerifyMeter = onVerifyMeter,
                    onPay = onPayElectricity
                )
                ServiceDestination.CABLE_TV -> CableTvScreen(
                    packages = catalog.filter { it.serviceType == "CABLE" && it.active },
                    isSubmitting = isSubmitting,
                    verification = smartcardVerification,
                    onVerifySmartcard = onVerifySmartcard,
                    onSubscribe = onSubscribeCable
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "VTU & Bill Payment Services",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Select a Nigerian telecom or utility service below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(ServiceDestination.entries) { destination ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDestination(destination) }
                        .testTag("hub_service_${destination.name}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.title,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = destination.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = destination.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
