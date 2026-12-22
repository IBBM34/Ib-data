package com.example.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class RemoteDataPlanDto(
    val id: String,
    val serviceType: String,
    val provider: String,
    val category: String,
    val name: String,
    val allowance: String,
    val validity: String,
    val sellingPriceKobo: Long,
    val providerPlanCode: String,
    val active: Boolean = true
)

@JsonClass(generateAdapter = true)
data class PlansResponseDto(
    val status: String,
    val plans: List<RemoteDataPlanDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DataPurchaseRequestDto(
    val reference: String,
    val network: String,
    val phoneNumber: String,
    val planCode: String,
    val expectedAmountKobo: Long
)

@JsonClass(generateAdapter = true)
data class AirtimePurchaseRequestDto(
    val reference: String,
    val network: String,
    val phoneNumber: String,
    val amountKobo: Long
)

@JsonClass(generateAdapter = true)
data class RechargePinRequestDto(
    val reference: String,
    val network: String,
    val denominationKobo: Long,
    val quantity: Int
)

@JsonClass(generateAdapter = true)
data class VerifyMeterRequestDto(
    val disco: String,
    val meterNumber: String,
    val meterType: String
)

@JsonClass(generateAdapter = true)
data class VerifyMeterResponseDto(
    val status: String,
    val customerName: String = "",
    val address: String = "",
    val meterType: String = "",
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class ElectricityPurchaseRequestDto(
    val reference: String,
    val disco: String,
    val meterNumber: String,
    val meterType: String,
    val amountKobo: Long,
    val customerPhone: String
)

@JsonClass(generateAdapter = true)
data class VerifySmartcardRequestDto(
    val provider: String,
    val smartcardNumber: String
)

@JsonClass(generateAdapter = true)
data class VerifySmartcardResponseDto(
    val status: String,
    val customerName: String = "",
    val currentBouquet: String = "",
    val dueDate: String = "",
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class CablePurchaseRequestDto(
    val reference: String,
    val provider: String,
    val smartcardNumber: String,
    val packageCode: String,
    val expectedAmountKobo: Long
)

@JsonClass(generateAdapter = true)
data class FundWalletInitRequestDto(
    val reference: String,
    val gateway: String,
    val amountKobo: Long,
    val email: String
)

@JsonClass(generateAdapter = true)
data class FundWalletInitResponseDto(
    val status: String,
    val authorizationUrl: String = "",
    val reference: String = "",
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class VtuExecutionResponseDto(
    val status: String,
    val reference: String,
    val transactionStatus: String,
    val tokenOrPins: String? = null,
    val providerMessage: String = ""
)
