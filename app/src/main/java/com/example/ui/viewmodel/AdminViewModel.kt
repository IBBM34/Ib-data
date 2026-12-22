package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AuditLog
import com.example.data.model.PlatformConfig
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.SupportTicket
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.example.data.model.VtuTransaction
import com.example.data.repository.IbDataRepository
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
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: IbDataRepository,
    private val adminUid: String
) : ViewModel() {

    private val _adminBanner = MutableStateFlow<ActionBanner?>(null)
    val adminBanner: StateFlow<ActionBanner?> = _adminBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private fun <T> Flow<T>.toAdminStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Admin error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeAllUsers(adminUid).toAdminStateFlow("users")

    val allTransactionsState: StateFlow<UiState<List<VtuTransaction>>> =
        repository.observeAllTransactions(adminUid).toAdminStateFlow("transactions")

    val allTicketsState: StateFlow<UiState<List<SupportTicket>>> =
        repository.observeAllTickets(adminUid).toAdminStateFlow("tickets")

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> =
        repository.observeAuditLogs(adminUid).toAdminStateFlow("audit logs")

    fun clearBanner() {
        _adminBanner.value = null
    }

    fun toggleUserSuspension(userId: String, suspend: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminToggleUserStatus(userId, suspend)
                .onSuccess {
                    _adminBanner.value = ActionBanner(
                        if (suspend) "Account suspended." else "Account reactivated."
                    )
                }
                .onFailure {
                    _adminBanner.value = ActionBanner(it.localizedMessage ?: "Failed to update user", true)
                }
            _isBusy.value = false
        }
    }

    fun upsertServiceItem(item: ServiceCatalogItem) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminUpsertServiceItem(item)
                .onSuccess { _adminBanner.value = ActionBanner("Catalog item saved.") }
                .onFailure { _adminBanner.value = ActionBanner(it.localizedMessage ?: "Save failed", true) }
            _isBusy.value = false
        }
    }

    fun deleteServiceItem(planId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminDeleteServiceItem(planId)
                .onSuccess { _adminBanner.value = ActionBanner("Plan removed.") }
                .onFailure { _adminBanner.value = ActionBanner(it.localizedMessage ?: "Delete failed", true) }
            _isBusy.value = false
        }
    }

    fun seedNigerianCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminSeedNigerianCatalog()
                .onSuccess { _adminBanner.value = ActionBanner("Nigerian Data & Cable catalog seeded.") }
                .onFailure { _adminBanner.value = ActionBanner(it.localizedMessage ?: "Seed failed", true) }
            _isBusy.value = false
        }
    }

    fun updatePlatformConfig(config: PlatformConfig) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminUpdatePlatformConfig(config)
                .onSuccess { _adminBanner.value = ActionBanner("Platform margins & provider settings saved.") }
                .onFailure { _adminBanner.value = ActionBanner(it.localizedMessage ?: "Update failed", true) }
            _isBusy.value = false
        }
    }

    fun processRefund(tx: VtuTransaction) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminProcessAuthorizedRefund(tx)
                .onSuccess { _adminBanner.value = ActionBanner("Authorized refund credited for ${tx.reference}.") }
                .onFailure { _adminBanner.value = ActionBanner(it.localizedMessage ?: "Refund failed", true) }
            _isBusy.value = false
        }
    }

    fun replyTicket(ticketId: String, status: TicketStatus, reply: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminReplySupportTicket(ticketId, status, reply)
                .onSuccess { _adminBanner.value = ActionBanner("Support ticket updated.") }
                .onFailure { _adminBanner.value = ActionBanner(it.localizedMessage ?: "Reply failed", true) }
            _isBusy.value = false
        }
    }

    fun sendNotification(targetUserId: String, title: String, message: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminSendBroadcastNotification(targetUserId, title, message)
                .onSuccess { _adminBanner.value = ActionBanner("Notification sent to customer.") }
                .onFailure { _adminBanner.value = ActionBanner(it.localizedMessage ?: "Send failed", true) }
            _isBusy.value = false
        }
    }

    private companion object {
        const val TAG = "AdminViewModel"
    }
}
