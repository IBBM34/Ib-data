package com.example.data.remote

import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

sealed interface BackendOutcome<out T> {
    data class Confirmed<T>(val data: T) : BackendOutcome<T>
    data class BackendUnconfigured(val guidance: String) : BackendOutcome<Nothing>
    data class Error(val message: String) : BackendOutcome<Nothing>
}

class VtuGatewayClient(
    baseUrl: String = BuildConfig.IB_DATA_API_BASE_URL
) {
    private val isConfigured: Boolean =
        baseUrl.isNotBlank() && !baseUrl.contains("api.ibdata.ng") && !baseUrl.contains("example.com")

    private val api: VtuBackendService? = if (isConfigured) {
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
        Retrofit.Builder()
            .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(VtuBackendService::class.java)
    } else null

    private suspend fun bearerToken(): String {
        val token = Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
            ?: throw IllegalStateException("Authenticated Firebase session required.")
        return "Bearer $token"
    }

    fun backendStatusMessage(): String = if (isConfigured) {
        "Connected to IB DATA Backend API"
    } else {
        "Backend API URL not configured. Set IB_DATA_API_BASE_URL & deploy /backend with VTU & Paystack/Flutterwave server keys."
    }

    suspend fun fetchDynamicPlans(serviceType: String? = null): BackendOutcome<List<RemoteDataPlanDto>> {
        val service = api ?: return BackendOutcome.BackendUnconfigured(backendStatusMessage())
        return try {
            val res = service.getDynamicPlans(bearerToken(), serviceType)
            BackendOutcome.Confirmed(res.plans)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BackendOutcome.Error(e.localizedMessage ?: "Failed to load provider plans")
        }
    }

    suspend fun purchaseData(request: DataPurchaseRequestDto): BackendOutcome<VtuExecutionResponseDto> {
        val service = api ?: return BackendOutcome.BackendUnconfigured(
            "Order recorded as PENDING. Deploy /backend and configure VTU provider credentials to confirm live fulfillment."
        )
        return executeSafely { service.purchaseData(bearerToken(), request.reference, request) }
    }

    suspend fun purchaseAirtime(request: AirtimePurchaseRequestDto): BackendOutcome<VtuExecutionResponseDto> {
        val service = api ?: return BackendOutcome.BackendUnconfigured(
            "Airtime order recorded as PENDING awaiting authorized VTU backend confirmation."
        )
        return executeSafely { service.purchaseAirtime(bearerToken(), request.reference, request) }
    }

    suspend fun generateRechargePins(request: RechargePinRequestDto): BackendOutcome<VtuExecutionResponseDto> {
        val service = api ?: return BackendOutcome.BackendUnconfigured(
            "Recharge PIN request recorded as PENDING. Authorized VTU PIN API backend must be configured to issue genuine carrier PINs."
        )
        return executeSafely { service.generateRechargePins(bearerToken(), request.reference, request) }
    }

    suspend fun verifyMeter(request: VerifyMeterRequestDto): BackendOutcome<VerifyMeterResponseDto> {
        val service = api ?: return BackendOutcome.BackendUnconfigured(
            "Live meter verification requires the IB DATA backend server with authorized VTU provider keys."
        )
        return executeSafely { service.verifyMeter(bearerToken(), request) }
    }

    suspend fun payElectricity(request: ElectricityPurchaseRequestDto): BackendOutcome<VtuExecutionResponseDto> {
        val service = api ?: return BackendOutcome.BackendUnconfigured(
            "Electricity payment recorded as PENDING. Prepaid meter tokens are issued only after provider confirmation."
        )
        return executeSafely { service.payElectricity(bearerToken(), request.reference, request) }
    }

    suspend fun verifySmartcard(request: VerifySmartcardRequestDto): BackendOutcome<VerifySmartcardResponseDto> {
        val service = api ?: return BackendOutcome.BackendUnconfigured(
            "Live smartcard/IUC verification requires the IB DATA backend server with authorized VTU provider keys."
        )
        return executeSafely { service.verifySmartcard(bearerToken(), request) }
    }

    suspend fun subscribeCableTv(request: CablePurchaseRequestDto): BackendOutcome<VtuExecutionResponseDto> {
        val service = api ?: return BackendOutcome.BackendUnconfigured(
            "Cable TV subscription recorded as PENDING awaiting authorized provider confirmation."
        )
        return executeSafely { service.subscribeCableTv(bearerToken(), request.reference, request) }
    }

    suspend fun initializeWalletFunding(request: FundWalletInitRequestDto): BackendOutcome<FundWalletInitResponseDto> {
        val service = api ?: return BackendOutcome.BackendUnconfigured(
            "Wallet funding request recorded as PENDING. Configure Paystack/Flutterwave secret keys in backend/.env to generate live checkout sessions."
        )
        return executeSafely { service.initializeWalletFunding(bearerToken(), request.reference, request) }
    }

    suspend fun verifyTransaction(reference: String): BackendOutcome<VtuExecutionResponseDto> {
        val service = api ?: return BackendOutcome.BackendUnconfigured(backendStatusMessage())
        return executeSafely { service.verifyTransactionStatus(bearerToken(), reference) }
    }

    private suspend fun <T> executeSafely(block: suspend () -> T): BackendOutcome<T> {
        return try {
            BackendOutcome.Confirmed(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BackendOutcome.Error(e.localizedMessage ?: "Provider communication failed")
        }
    }
}
