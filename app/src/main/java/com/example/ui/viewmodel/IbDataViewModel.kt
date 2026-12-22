package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AccountStatus
import com.example.data.model.AdminAccount
import com.example.data.model.CableProvider
import com.example.data.model.ElectricityDisco
import com.example.data.model.NetworkProvider
import com.example.data.model.NigerianValidators
import com.example.data.model.PaymentMethod
import com.example.data.model.PlatformConfig
import com.example.data.model.ReferralRecord
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.ServiceType
import com.example.data.model.SupportTicket
import com.example.data.model.TransactionStatus
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.VtuTransaction
import com.example.data.remote.AirtimePurchaseRequestDto
import com.example.data.remote.BackendOutcome
import com.example.data.remote.CablePurchaseRequestDto
import com.example.data.remote.DataPurchaseRequestDto
import com.example.data.remote.ElectricityPurchaseRequestDto
import com.example.data.remote.FundWalletInitRequestDto
import com.example.data.remote.RechargePinRequestDto
import com.example.data.remote.VerifyMeterRequestDto
import com.example.data.remote.VerifySmartcardRequestDto
import com.example.data.remote.VtuGatewayClient
import com.example.data.repository.IbDataRepository
import com.example.data.repository.ThemePreferencesRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActionBanner(
    val message: String,
    val isError: Boolean = false
)

data class VerificationResultUi(
    val isLoading: Boolean = false,
    val verifiedName: String? = null,
    val subtitle: String? = null,
    val note: String? = null,
    val isError: Boolean = false
)

class IbDataViewModel(
    private val repository: IbDataRepository,
    private val gatewayClient: VtuGatewayClient,
    private val themePrefs: ThemePreferencesRepository,
    val currentUserId: String
) : ViewModel() {

    private val _actionBanner = MutableStateFlow<ActionBanner?>(null)
    val actionBanner: StateFlow<ActionBanner?> = _actionBanner.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _latestReceipt = MutableStateFlow<VtuTransaction?>(null)
    val latestReceipt: StateFlow<VtuTransaction?> = _latestReceipt.asStateFlow()

    private val _meterVerification = MutableStateFlow(VerificationResultUi())
    val meterVerification: StateFlow<VerificationResultUi> = _meterVerification.asStateFlow()

    private val _smartcardVerification = MutableStateFlow(VerificationResultUi())
    val smartcardVerification: StateFlow<VerificationResultUi> = _smartcardVerification.asStateFlow()

    val darkModeEnabled: StateFlow<Boolean> = themePrefs.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val hideBalance: StateFlow<Boolean> = themePrefs.hideBalanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    private fun <T> Flow<T>.toUiStateFlow(tagLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tagLabel", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $tagLabel"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("user profile")

    val transactionsState: StateFlow<UiState<List<VtuTransaction>>> =
        repository.observeTransactions(currentUserId).toUiStateFlow("transactions")

    val notificationsState: StateFlow<UiState<List<UserNotification>>> =
        repository.observeNotifications(currentUserId).toUiStateFlow("notifications")

    val referralsState: StateFlow<UiState<List<ReferralRecord>>> =
        repository.observeReferrals(currentUserId).toUiStateFlow("referrals")

    val supportTicketsState: StateFlow<UiState<List<SupportTicket>>> =
        repository.observeUserSupportTickets(currentUserId).toUiStateFlow("support tickets")

    val serviceCatalogState: StateFlow<UiState<List<ServiceCatalogItem>>> =
        repository.observeServiceCatalog(currentUserId).toUiStateFlow("service catalog")

    val platformConfigState: StateFlow<UiState<PlatformConfig>> =
        repository.observePlatformConfig(currentUserId).toUiStateFlow("platform config")

    val adminAccountState: StateFlow<UiState<AdminAccount?>> =
        repository.observeAdminAccount(currentUserId).toUiStateFlow("admin account")

    init {
        viewModelScope.launch {
            repository.ensureUserProfileInitialized(darkModeEnabled.value)
                .onFailure { err ->
                    _actionBanner.value = ActionBanner(
                        err.localizedMessage ?: "Unable to initialize customer profile",
                        isError = true
                    )
                }
        }
    }

    fun clearBanner() {
        _actionBanner.value = null
    }

    fun showBanner(message: String, isError: Boolean = false) {
        _actionBanner.value = ActionBanner(message, isError)
    }

    fun clearLatestReceipt() {
        _latestReceipt.value = null
    }

    fun openReceipt(tx: VtuTransaction) {
        _latestReceipt.value = tx
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            themePrefs.setDarkMode(enabled)
            val profile = (userProfileState.value as? UiState.Success)?.data ?: return@launch
            repository.updateUserPreferences(profile.notificationsEnabled, enabled)
        }
    }

    fun toggleHideBalance(hidden: Boolean) {
        viewModelScope.launch { themePrefs.setHideBalance(hidden) }
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateUserPreferences(enabled, darkModeEnabled.value)
                .onSuccess { showBanner(if (enabled) "Notifications enabled" else "Notifications muted") }
                .onFailure { showBanner(it.localizedMessage ?: "Failed to update preference", true) }
        }
    }

    fun completeOnboarding(fullName: String, phoneNumber: String, referralCode: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.completeCustomerOnboarding(fullName, phoneNumber, referralCode)
                .onSuccess { showBanner("Profile verified and saved.") }
                .onFailure { showBanner(it.localizedMessage ?: "Could not save profile", true) }
            _isSubmitting.value = false
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun submitSupportTicket(subject: String, txRef: String, message: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.submitSupportTicket(subject, txRef, message)
                .onSuccess { showBanner("Support ticket submitted. Our team will respond shortly.") }
                .onFailure { showBanner(it.localizedMessage ?: "Unable to submit ticket", true) }
            _isSubmitting.value = false
        }
    }

    fun verifyMeter(disco: ElectricityDisco, meterNumber: String, meterType: String) {
        val cleanMeter = meterNumber.filter { it.isDigit() }
        if (!NigerianValidators.isValidMeterNumber(cleanMeter)) {
            _meterVerification.value = VerificationResultUi(
                note = "Enter a valid 10–13 digit meter number.",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            _meterVerification.value = VerificationResultUi(isLoading = true)
            when (val res = gatewayClient.verifyMeter(VerifyMeterRequestDto(disco.code, cleanMeter, meterType))) {
                is BackendOutcome.Confirmed -> {
                    _meterVerification.value = VerificationResultUi(
                        verifiedName = res.data.customerName,
                        subtitle = "${res.data.address} (${res.data.meterType})",
                        note = "Meter verified with ${disco.code}"
                    )
                }
                is BackendOutcome.BackendUnconfigured -> {
                    _meterVerification.value = VerificationResultUi(
                        note = res.guidance,
                        isError = false
                    )
                }
                is BackendOutcome.Error -> {
                    _meterVerification.value = VerificationResultUi(
                        note = res.message,
                        isError = true
                    )
                }
            }
        }
    }

    fun verifySmartcard(provider: CableProvider, smartcardNumber: String) {
        val cleanCard = smartcardNumber.filter { it.isDigit() }
        if (!NigerianValidators.isValidSmartcard(cleanCard)) {
            _smartcardVerification.value = VerificationResultUi(
                note = "Enter a valid 10–12 digit smartcard/IUC number.",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            _smartcardVerification.value = VerificationResultUi(isLoading = true)
            when (val res = gatewayClient.verifySmartcard(VerifySmartcardRequestDto(provider.code, cleanCard))) {
                is BackendOutcome.Confirmed -> {
                    _smartcardVerification.value = VerificationResultUi(
                        verifiedName = res.data.customerName,
                        subtitle = "Current: ${res.data.currentBouquet} | Due: ${res.data.dueDate}",
                        note = "Smartcard verified for ${provider.displayName}"
                    )
                }
                is BackendOutcome.BackendUnconfigured -> {
                    _smartcardVerification.value = VerificationResultUi(
                        note = res.guidance,
                        isError = false
                    )
                }
                is BackendOutcome.Error -> {
                    _smartcardVerification.value = VerificationResultUi(
                        note = res.message,
                        isError = true
                    )
                }
            }
        }
    }

    fun clearVerifications() {
        _meterVerification.value = VerificationResultUi()
        _smartcardVerification.value = VerificationResultUi()
    }

    private fun checkActiveAccountAndBalance(profile: UserProfile?, amountKobo: Long, requireWalletBalance: Boolean): String? {
        if (profile == null) return "Customer profile is still loading."
        if (profile.accountStatus == AccountStatus.SUSPENDED.name) {
            return "Your account is currently suspended. Please contact IB DATA Support."
        }
        if (requireWalletBalance && profile.walletBalanceKobo < amountKobo) {
            return "Insufficient wallet balance. Please fund your wallet first."
        }
        return null
    }

    fun purchaseData(plan: ServiceCatalogItem, recipientPhone: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val normalizedPhone = NigerianValidators.normalizePhone(recipientPhone)
        if (!NigerianValidators.isValidNigerianPhone(normalizedPhone)) {
            showBanner("Enter a valid 11-digit Nigerian recipient number.", true)
            return
        }
        checkActiveAccountAndBalance(profile, plan.sellingPriceKobo, requireWalletBalance = true)?.let {
            showBanner(it, true)
            return
        }
        val activeProfile = profile!!
        val ref = NigerianValidators.generateIdempotencyReference("DATA")
        viewModelScope.launch {
            _isSubmitting.value = true
            val pendingTx = VtuTransaction(
                userId = activeProfile.userId,
                customerName = activeProfile.fullName,
                customerEmail = activeProfile.email,
                reference = ref,
                serviceType = ServiceType.DATA.name,
                provider = plan.provider,
                planOrPackageName = "${plan.name} (${plan.validity})",
                recipientTarget = normalizedPhone,
                amountKobo = plan.sellingPriceKobo,
                paymentMethod = PaymentMethod.WALLET.name,
                status = TransactionStatus.PENDING.name,
                providerResponseMessage = "Submitted with idempotency key $ref"
            )
            val createRes = repository.createIdempotentTransaction(pendingTx)
            if (createRes.isFailure) {
                showBanner(createRes.exceptionOrNull()?.localizedMessage ?: "Failed to record order", true)
                _isSubmitting.value = false
                return@launch
            }

            val outcome = gatewayClient.purchaseData(
                DataPurchaseRequestDto(
                    reference = ref,
                    network = plan.provider,
                    phoneNumber = normalizedPhone,
                    planCode = plan.providerPlanCode,
                    expectedAmountKobo = plan.sellingPriceKobo
                )
            )
            handleExecutionOutcome(pendingTx, outcome)
            _isSubmitting.value = false
        }
    }

    fun purchaseAirtime(network: NetworkProvider, recipientPhone: String, amountNaira: Long) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val normalizedPhone = NigerianValidators.normalizePhone(recipientPhone)
        if (!NigerianValidators.isValidNigerianPhone(normalizedPhone)) {
            showBanner("Enter a valid 11-digit Nigerian phone number.", true)
            return
        }
        if (amountNaira !in 50L..50000L) {
            showBanner("Airtime amount must be between ₦50 and ₦50,000.", true)
            return
        }
        val amountKobo = amountNaira * 100L
        checkActiveAccountAndBalance(profile, amountKobo, requireWalletBalance = true)?.let {
            showBanner(it, true)
            return
        }
        val activeProfile = profile!!
        val ref = NigerianValidators.generateIdempotencyReference("AIR")
        viewModelScope.launch {
            _isSubmitting.value = true
            val pendingTx = VtuTransaction(
                userId = activeProfile.userId,
                customerName = activeProfile.fullName,
                customerEmail = activeProfile.email,
                reference = ref,
                serviceType = ServiceType.AIRTIME.name,
                provider = network.code,
                planOrPackageName = "${network.code} Airtime VTU",
                recipientTarget = normalizedPhone,
                amountKobo = amountKobo,
                paymentMethod = PaymentMethod.WALLET.name,
                status = TransactionStatus.PENDING.name,
                providerResponseMessage = "Awaiting carrier VTU confirmation"
            )
            val createRes = repository.createIdempotentTransaction(pendingTx)
            if (createRes.isFailure) {
                showBanner(createRes.exceptionOrNull()?.localizedMessage ?: "Failed to record order", true)
                _isSubmitting.value = false
                return@launch
            }
            val outcome = gatewayClient.purchaseAirtime(
                AirtimePurchaseRequestDto(ref, network.code, normalizedPhone, amountKobo)
            )
            handleExecutionOutcome(pendingTx, outcome)
            _isSubmitting.value = false
        }
    }

    fun generateRechargePins(network: NetworkProvider, denominationNaira: Long, quantity: Int) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        if (quantity !in 1..20) {
            showBanner("Quantity must be between 1 and 20 PINs.", true)
            return
        }
        val denomKobo = denominationNaira * 100L
        val totalKobo = denomKobo * quantity
        checkActiveAccountAndBalance(profile, totalKobo, requireWalletBalance = true)?.let {
            showBanner(it, true)
            return
        }
        val activeProfile = profile!!
        val ref = NigerianValidators.generateIdempotencyReference("PIN")
        viewModelScope.launch {
            _isSubmitting.value = true
            val pendingTx = VtuTransaction(
                userId = activeProfile.userId,
                customerName = activeProfile.fullName,
                customerEmail = activeProfile.email,
                reference = ref,
                serviceType = ServiceType.RECHARGE_PIN.name,
                provider = network.code,
                planOrPackageName = "${network.code} ₦$denominationNaira x$quantity ePIN",
                recipientTarget = activeProfile.phoneNumber.ifBlank { activeProfile.email },
                amountKobo = totalKobo,
                paymentMethod = PaymentMethod.WALLET.name,
                status = TransactionStatus.PENDING.name,
                providerResponseMessage = "Authorized PIN API confirmation required"
            )
            val createRes = repository.createIdempotentTransaction(pendingTx)
            if (createRes.isFailure) {
                showBanner(createRes.exceptionOrNull()?.localizedMessage ?: "Failed to record PIN request", true)
                _isSubmitting.value = false
                return@launch
            }
            val outcome = gatewayClient.generateRechargePins(
                RechargePinRequestDto(ref, network.code, denomKobo, quantity)
            )
            handleExecutionOutcome(pendingTx, outcome)
            _isSubmitting.value = false
        }
    }

    fun payElectricity(disco: ElectricityDisco, meterType: String, meterNumber: String, amountNaira: Long) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val cleanMeter = meterNumber.filter { it.isDigit() }
        if (!NigerianValidators.isValidMeterNumber(cleanMeter)) {
            showBanner("Enter a valid 10–13 digit meter number.", true)
            return
        }
        if (amountNaira !in 500L..250000L) {
            showBanner("Electricity payment must be between ₦500 and ₦250,000.", true)
            return
        }
        val amountKobo = amountNaira * 100L
        checkActiveAccountAndBalance(profile, amountKobo, requireWalletBalance = true)?.let {
            showBanner(it, true)
            return
        }
        val activeProfile = profile!!
        val ref = NigerianValidators.generateIdempotencyReference("ELEC")
        viewModelScope.launch {
            _isSubmitting.value = true
            val pendingTx = VtuTransaction(
                userId = activeProfile.userId,
                customerName = activeProfile.fullName,
                customerEmail = activeProfile.email,
                reference = ref,
                serviceType = ServiceType.ELECTRICITY.name,
                provider = disco.code,
                planOrPackageName = "${disco.code} $meterType Electricity",
                recipientTarget = cleanMeter,
                amountKobo = amountKobo,
                paymentMethod = PaymentMethod.WALLET.name,
                status = TransactionStatus.PENDING.name,
                providerResponseMessage = "Awaiting DisCo token confirmation"
            )
            val createRes = repository.createIdempotentTransaction(pendingTx)
            if (createRes.isFailure) {
                showBanner(createRes.exceptionOrNull()?.localizedMessage ?: "Failed to record electricity order", true)
                _isSubmitting.value = false
                return@launch
            }
            val outcome = gatewayClient.payElectricity(
                ElectricityPurchaseRequestDto(
                    reference = ref,
                    disco = disco.code,
                    meterNumber = cleanMeter,
                    meterType = meterType,
                    amountKobo = amountKobo,
                    customerPhone = activeProfile.phoneNumber
                )
            )
            handleExecutionOutcome(pendingTx, outcome)
            _isSubmitting.value = false
        }
    }

    fun subscribeCableTv(provider: CableProvider, smartcard: String, pkg: ServiceCatalogItem) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val cleanCard = smartcard.filter { it.isDigit() }
        if (!NigerianValidators.isValidSmartcard(cleanCard)) {
            showBanner("Enter a valid 10–12 digit smartcard/IUC number.", true)
            return
        }
        checkActiveAccountAndBalance(profile, pkg.sellingPriceKobo, requireWalletBalance = true)?.let {
            showBanner(it, true)
            return
        }
        val activeProfile = profile!!
        val ref = NigerianValidators.generateIdempotencyReference("CABLE")
        viewModelScope.launch {
            _isSubmitting.value = true
            val pendingTx = VtuTransaction(
                userId = activeProfile.userId,
                customerName = activeProfile.fullName,
                customerEmail = activeProfile.email,
                reference = ref,
                serviceType = ServiceType.CABLE_TV.name,
                provider = provider.code,
                planOrPackageName = pkg.name,
                recipientTarget = cleanCard,
                amountKobo = pkg.sellingPriceKobo,
                paymentMethod = PaymentMethod.WALLET.name,
                status = TransactionStatus.PENDING.name,
                providerResponseMessage = "Awaiting Cable TV provider confirmation"
            )
            val createRes = repository.createIdempotentTransaction(pendingTx)
            if (createRes.isFailure) {
                showBanner(createRes.exceptionOrNull()?.localizedMessage ?: "Failed to record cable order", true)
                _isSubmitting.value = false
                return@launch
            }
            val outcome = gatewayClient.subscribeCableTv(
                CablePurchaseRequestDto(
                    reference = ref,
                    provider = provider.code,
                    smartcardNumber = cleanCard,
                    packageCode = pkg.providerPlanCode,
                    expectedAmountKobo = pkg.sellingPriceKobo
                )
            )
            handleExecutionOutcome(pendingTx, outcome)
            _isSubmitting.value = false
        }
    }

    fun initiateWalletFunding(amountNaira: Long, gateway: PaymentMethod) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val config = (platformConfigState.value as? UiState.Success)?.data ?: PlatformConfig()
        val amountKobo = amountNaira * 100L
        if (amountKobo < config.minFundingKobo || amountKobo > config.maxFundingKobo) {
            showBanner(
                "Funding amount must be within configured gateway limits (₦${config.minFundingKobo / 100} – ₦${config.maxFundingKobo / 100}).",
                true
            )
            return
        }
        if (profile == null) {
            showBanner("Profile still loading.", true)
            return
        }
        val ref = NigerianValidators.generateIdempotencyReference("FUND")
        viewModelScope.launch {
            _isSubmitting.value = true
            val pendingTx = VtuTransaction(
                userId = profile.userId,
                customerName = profile.fullName,
                customerEmail = profile.email,
                reference = ref,
                serviceType = ServiceType.WALLET_FUND.name,
                provider = gateway.label,
                planOrPackageName = "Wallet Top-Up via ${gateway.label}",
                recipientTarget = profile.email,
                amountKobo = amountKobo,
                paymentMethod = gateway.name,
                status = TransactionStatus.PENDING.name,
                providerResponseMessage = "Awaiting ${gateway.label} checkout & webhook verification"
            )
            val createRes = repository.createIdempotentTransaction(pendingTx)
            if (createRes.isFailure) {
                showBanner(createRes.exceptionOrNull()?.localizedMessage ?: "Unable to create funding reference", true)
                _isSubmitting.value = false
                return@launch
            }

            when (val res = gatewayClient.initializeWalletFunding(
                FundWalletInitRequestDto(ref, gateway.name, amountKobo, profile.email)
            )) {
                is BackendOutcome.Confirmed -> {
                    val updated = pendingTx.copy(
                        providerResponseMessage = "Checkout initialized: ${res.data.authorizationUrl}"
                    )
                    repository.updateTransactionFromProvider(ref, TransactionStatus.PENDING, null, updated.providerResponseMessage)
                    _latestReceipt.value = updated
                    showBanner("Checkout initialized for ${gateway.label}. Complete payment to credit wallet via webhook.")
                }
                is BackendOutcome.BackendUnconfigured -> {
                    val updated = pendingTx.copy(providerResponseMessage = res.guidance)
                    repository.updateTransactionFromProvider(ref, TransactionStatus.PENDING, null, res.guidance)
                    _latestReceipt.value = updated
                    showBanner(res.guidance, isError = false)
                }
                is BackendOutcome.Error -> {
                    repository.updateTransactionFromProvider(ref, TransactionStatus.FAILED, null, res.message)
                    _latestReceipt.value = pendingTx.copy(status = TransactionStatus.FAILED.name, providerResponseMessage = res.message)
                    showBanner(res.message, isError = true)
                }
            }
            _isSubmitting.value = false
        }
    }

    private suspend fun handleExecutionOutcome(
        pendingTx: VtuTransaction,
        outcome: BackendOutcome<com.example.data.remote.VtuExecutionResponseDto>
    ) {
        when (outcome) {
            is BackendOutcome.Confirmed -> {
                val status = TransactionStatus.fromRaw(outcome.data.transactionStatus)
                repository.updateTransactionFromProvider(
                    reference = pendingTx.reference,
                    newStatus = status,
                    tokenOrPins = outcome.data.tokenOrPins,
                    providerMessage = outcome.data.providerMessage
                )
                val finalTx = pendingTx.copy(
                    status = status.name,
                    tokenOrPins = outcome.data.tokenOrPins,
                    providerResponseMessage = outcome.data.providerMessage
                )
                _latestReceipt.value = finalTx
                showBanner("Transaction ${status.label}: ${outcome.data.providerMessage}", status == TransactionStatus.FAILED)
            }
            is BackendOutcome.BackendUnconfigured -> {
                repository.updateTransactionFromProvider(
                    reference = pendingTx.reference,
                    newStatus = TransactionStatus.PENDING,
                    tokenOrPins = null,
                    providerMessage = outcome.guidance
                )
                val finalTx = pendingTx.copy(
                    status = TransactionStatus.PENDING.name,
                    providerResponseMessage = outcome.guidance
                )
                _latestReceipt.value = finalTx
                showBanner(outcome.guidance, isError = false)
            }
            is BackendOutcome.Error -> {
                repository.updateTransactionFromProvider(
                    reference = pendingTx.reference,
                    newStatus = TransactionStatus.FAILED,
                    tokenOrPins = null,
                    providerMessage = outcome.message
                )
                val finalTx = pendingTx.copy(
                    status = TransactionStatus.FAILED.name,
                    providerResponseMessage = outcome.message
                )
                _latestReceipt.value = finalTx
                showBanner(outcome.message, isError = true)
            }
        }
    }

    private companion object {
        const val TAG = "IbDataViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
