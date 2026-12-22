package com.example.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface VtuBackendService {
    @GET("plans")
    suspend fun getDynamicPlans(
        @Header("Authorization") bearerToken: String,
        @Query("serviceType") serviceType: String? = null
    ): PlansResponseDto

    @POST("vtu/data")
    suspend fun purchaseData(
        @Header("Authorization") bearerToken: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: DataPurchaseRequestDto
    ): VtuExecutionResponseDto

    @POST("vtu/airtime")
    suspend fun purchaseAirtime(
        @Header("Authorization") bearerToken: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: AirtimePurchaseRequestDto
    ): VtuExecutionResponseDto

    @POST("vtu/recharge-pins")
    suspend fun generateRechargePins(
        @Header("Authorization") bearerToken: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: RechargePinRequestDto
    ): VtuExecutionResponseDto

    @POST("vtu/verify-meter")
    suspend fun verifyMeter(
        @Header("Authorization") bearerToken: String,
        @Body request: VerifyMeterRequestDto
    ): VerifyMeterResponseDto

    @POST("vtu/electricity")
    suspend fun payElectricity(
        @Header("Authorization") bearerToken: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: ElectricityPurchaseRequestDto
    ): VtuExecutionResponseDto

    @POST("vtu/verify-smartcard")
    suspend fun verifySmartcard(
        @Header("Authorization") bearerToken: String,
        @Body request: VerifySmartcardRequestDto
    ): VerifySmartcardResponseDto

    @POST("vtu/cable-tv")
    suspend fun subscribeCableTv(
        @Header("Authorization") bearerToken: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CablePurchaseRequestDto
    ): VtuExecutionResponseDto

    @POST("wallet/fund/initialize")
    suspend fun initializeWalletFunding(
        @Header("Authorization") bearerToken: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: FundWalletInitRequestDto
    ): FundWalletInitResponseDto

    @GET("transactions/{reference}/verify")
    suspend fun verifyTransactionStatus(
        @Header("Authorization") bearerToken: String,
        @Path("reference") reference: String
    ): VtuExecutionResponseDto
}
