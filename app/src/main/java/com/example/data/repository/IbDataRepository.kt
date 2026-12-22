package com.example.data.repository

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.AdminAccount
import com.example.data.model.AuditLog
import com.example.data.model.NigerianValidators
import com.example.data.model.PlatformConfig
import com.example.data.model.ReferralRecord
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.SupportTicket
import com.example.data.model.TicketStatus
import com.example.data.model.TransactionStatus
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VtuTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class IbDataRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentEmail(): String = auth.currentUser?.email.orEmpty()

    private fun isBootstrappedAdminUser(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified &&
            user.email.equals(BuildConfig.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun <T> Flow<T>.logAndRethrow(uid: String, operation: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, operation, path)
            }
            throw error
        }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    fun observeTransactions(userId: String): Flow<List<VtuTransaction>> = flow {
        val path = "transactions"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { qs ->
                    qs.toObjects(VtuTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeNotifications(userId: String): Flow<List<UserNotification>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { qs ->
                    qs.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeReferrals(userId: String): Flow<List<ReferralRecord>> = flow {
        val path = "users/$userId/referrals"
        emitAll(
            db.collection("users").document(userId).collection("referrals")
                .snapshots()
                .map { qs ->
                    qs.toObjects(ReferralRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeUserSupportTickets(userId: String): Flow<List<SupportTicket>> = flow {
        val path = "support_tickets"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { qs ->
                    qs.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeServiceCatalog(userId: String): Flow<List<ServiceCatalogItem>> = flow {
        val path = "service_catalog"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { qs ->
                    qs.toObjects(ServiceCatalogItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sellingPriceKobo }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observePlatformConfig(userId: String): Flow<PlatformConfig> = flow {
        val path = "platform_config/default"
        emitAll(
            db.collection("platform_config").document("default")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PlatformConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: PlatformConfig()
                    } else PlatformConfig()
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    fun observeAdminAccount(userId: String): Flow<AdminAccount?> = flow {
        val path = "admins/$userId"
        emitAll(
            db.collection("admins").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AdminAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else if (isBootstrappedAdminUser()) {
                        AdminAccount(
                            id = userId,
                            uid = userId,
                            email = currentEmail(),
                            displayName = auth.currentUser?.displayName ?: "IB DATA Super Admin",
                            role = UserRole.SUPER_ADMIN.name
                        )
                    } else null
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    // Admin streams (collected only when Admin panel is open and user is verified staff)
    fun observeAllUsers(adminUid: String): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection(path).snapshots()
                .map { qs -> qs.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(adminUid, OperationType.LIST, path)
        )
    }

    fun observeAllTransactions(adminUid: String): Flow<List<VtuTransaction>> = flow {
        val path = "transactions"
        emitAll(
            db.collection(path).snapshots()
                .map { qs ->
                    qs.toObjects(VtuTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logAndRethrow(adminUid, OperationType.LIST, path)
        )
    }

    fun observeAllTickets(adminUid: String): Flow<List<SupportTicket>> = flow {
        val path = "support_tickets"
        emitAll(
            db.collection(path).snapshots()
                .map { qs ->
                    qs.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logAndRethrow(adminUid, OperationType.LIST, path)
        )
    }

    fun observeAuditLogs(adminUid: String): Flow<List<AuditLog>> = flow {
        val path = "audit_logs"
        emitAll(
            db.collection(path).snapshots()
                .map { qs ->
                    qs.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logAndRethrow(adminUid, OperationType.LIST, path)
        )
    }

    suspend fun ensureUserProfileInitialized(darkModePreferred: Boolean): Result<UserProfile> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val user = auth.currentUser!!
            val docRef = db.collection("users").document(activeUid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val profile = existing.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Unable to read user profile")
                return Result.success(profile)
            }

            val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "IB DATA Customer").take(80)
            val email = (user.email?.takeIf { it.isNotBlank() } ?: "$activeUid@ibdata.ng").take(120)
            val referralCode = NigerianValidators.generateReferralCode(displayName, activeUid)

            val newProfile = UserProfile(
                userId = activeUid,
                fullName = displayName,
                email = email,
                phoneNumber = "",
                profileCompleted = false,
                referralCode = referralCode,
                referredByCode = "",
                walletBalanceKobo = 0L,
                referralEarningsKobo = 0L,
                totalSpentKobo = 0L,
                totalTransactionsCount = 0L,
                accountStatus = AccountStatus.ACTIVE.name,
                role = UserRole.CUSTOMER.name,
                notificationsEnabled = true,
                darkModePreferred = darkModePreferred
            )
            docRef.set(newProfile.toCreateMap()).await()

            // Register non-PII referral code mapping
            db.collection("referral_codes").document(referralCode).set(
                mapOf(
                    "ownerUid" to activeUid,
                    "code" to referralCode,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Welcome notification
            val notifRef = docRef.collection("notifications").document()
            notifRef.set(
                UserNotification(
                    userId = activeUid,
                    title = "Welcome to IB DATA",
                    message = "Smart Data. Easy Payments. Complete your phone number setup to start purchasing data, airtime, and bills.",
                    category = "SYSTEM",
                    read = false
                ).toCreateMap()
            ).await()

            val created = docRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: newProfile
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeCustomerOnboarding(
        fullName: String,
        phoneNumber: String,
        referredByCode: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val cleanName = fullName.trim().take(80)
            val normalizedPhone = NigerianValidators.normalizePhone(phoneNumber)
            require(cleanName.length >= 2) { "Full name must be at least 2 characters." }
            require(NigerianValidators.isValidNigerianPhone(normalizedPhone)) {
                "Enter a valid 11-digit Nigerian phone number (e.g. 08031234567)."
            }
            val cleanReferral = referredByCode.trim().uppercase().take(20)
            if (cleanReferral.isNotEmpty()) {
                val refSnap = db.collection("referral_codes").document(cleanReferral).get().await()
                require(refSnap.exists()) { "Referral code '$cleanReferral' was not found." }
                require(refSnap.getString("ownerUid") != activeUid) {
                    "You cannot use your own referral code."
                }
            }

            db.collection("users").document(activeUid).update(
                mapOf(
                    "fullName" to cleanName,
                    "phoneNumber" to normalizedPhone,
                    "profileCompleted" to true,
                    "referredByCode" to cleanReferral,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        notificationsEnabled: Boolean,
        darkModePreferred: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid).update(
                mapOf(
                    "notificationsEnabled" to notificationsEnabled,
                    "darkModePreferred" to darkModePreferred,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createIdempotentTransaction(
        tx: VtuTransaction
    ): Result<Unit> {
        val path = "transactions/${tx.reference}"
        return try {
            val activeUid = requireUserId()
            require(tx.reference.length in 6..64) { "Invalid transaction reference" }
            require(tx.amountKobo > 0L) { "Amount must be positive" }

            val docRef = db.collection("transactions").document(tx.reference)
            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("Duplicate transaction reference blocked (${tx.reference})."))
            }

            val payload = tx.copy(
                userId = activeUid,
                status = if (tx.status == TransactionStatus.FAILED.name) TransactionStatus.FAILED.name else TransactionStatus.PENDING.name
            ).toCreateMap()
            docRef.set(payload).await()

            // Create a user notification for traceability
            val notifRef = db.collection("users").document(activeUid).collection("notifications").document()
            notifRef.set(
                UserNotification(
                    userId = activeUid,
                    title = "${tx.provider} ${tx.planOrPackageName}",
                    message = "Order ${tx.reference} recorded (${tx.status}).",
                    category = if (tx.serviceType == "WALLET_FUND") "WALLET" else "TRANSACTION",
                    read = false
                ).toCreateMap()
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTransactionFromProvider(
        reference: String,
        newStatus: TransactionStatus,
        tokenOrPins: String?,
        providerMessage: String?
    ): Result<Unit> {
        val path = "transactions/$reference"
        return try {
            requireUserId()
            val updateMap = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!tokenOrPins.isNullOrBlank()) {
                updateMap["tokenOrPins"] = tokenOrPins.take(500)
            }
            if (!providerMessage.isNullOrBlank()) {
                updateMap["providerResponseMessage"] = providerMessage.take(300)
            }
            db.collection("transactions").document(reference).update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/notifications/$notificationId"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid)
                .collection("notifications").document(notificationId)
                .update(mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitSupportTicket(
        subject: String,
        transactionRef: String?,
        message: String
    ): Result<Unit> {
        val path = "support_tickets"
        return try {
            val activeUid = requireUserId()
            val email = currentEmail().ifBlank { "$activeUid@ibdata.ng" }
            val cleanSubject = subject.trim().take(100)
            val cleanMessage = message.trim().take(1000)
            require(cleanSubject.length >= 3) { "Subject must be at least 3 characters." }
            require(cleanMessage.length >= 5) { "Message must be at least 5 characters." }

            val docRef = db.collection("support_tickets").document()
            docRef.set(
                SupportTicket(
                    userId = activeUid,
                    customerEmail = email,
                    subject = cleanSubject,
                    transactionRef = transactionRef?.trim()?.takeIf { it.isNotBlank() },
                    message = cleanMessage,
                    status = TicketStatus.OPEN.name
                ).toCreateMap()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ---------------- ADMIN OPERATIONS ----------------

    private suspend fun recordAuditLog(action: String, targetId: String, details: String) {
        val uid = requireUserId()
        val email = currentEmail().ifBlank { "admin@ibdata.ng" }
        db.collection("audit_logs").document().set(
            AuditLog(
                adminUid = uid,
                adminEmail = email,
                action = action.take(80),
                targetId = targetId.take(128),
                details = details.take(500)
            ).toCreateMap()
        ).await()
    }

    suspend fun adminToggleUserStatus(targetUid: String, suspend: Boolean): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            val status = if (suspend) AccountStatus.SUSPENDED.name else AccountStatus.ACTIVE.name
            db.collection("users").document(targetUid).update(
                mapOf("accountStatus" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            recordAuditLog(
                action = if (suspend) "SUSPEND_USER" else "ACTIVATE_USER",
                targetId = targetUid,
                details = "Changed accountStatus to $status"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpsertServiceItem(item: ServiceCatalogItem): Result<Unit> {
        val docId = item.id.ifBlank {
            "${item.serviceType}_${item.provider}_${item.providerPlanCode}"
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .take(80)
        }
        val path = "service_catalog/$docId"
        return try {
            requireUserId()
            val ref = db.collection("service_catalog").document(docId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "serviceType" to item.serviceType,
                        "provider" to item.provider,
                        "category" to item.category,
                        "name" to item.name,
                        "allowance" to item.allowance,
                        "validity" to item.validity,
                        "baseCostKobo" to item.baseCostKobo,
                        "sellingPriceKobo" to item.sellingPriceKobo,
                        "providerPlanCode" to item.providerPlanCode,
                        "active" to item.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(item.toCreateMap()).await()
            }
            recordAuditLog("UPSERT_CATALOG_ITEM", docId, "Saved ${item.provider} ${item.name} at ${item.sellingPriceKobo} kobo")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteServiceItem(planId: String): Result<Unit> {
        val path = "service_catalog/$planId"
        return try {
            requireUserId()
            db.collection("service_catalog").document(planId).delete().await()
            recordAuditLog("DELETE_CATALOG_ITEM", planId, "Deleted plan $planId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdatePlatformConfig(config: PlatformConfig): Result<Unit> {
        val path = "platform_config/default"
        return try {
            requireUserId()
            val ref = db.collection("platform_config").document("default")
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "activeVtuProvider" to config.activeVtuProvider.take(60),
                        "apiEnvironment" to config.apiEnvironment,
                        "profitMarginPercent" to config.profitMarginPercent,
                        "referralCommissionPercent" to config.referralCommissionPercent,
                        "minFundingKobo" to config.minFundingKobo,
                        "maxFundingKobo" to config.maxFundingKobo,
                        "announcementTitle" to config.announcementTitle.take(100),
                        "announcementBody" to config.announcementBody.take(400),
                        "promoDiscountLabel" to config.promoDiscountLabel.take(80),
                        "maintenanceMode" to config.maintenanceMode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(config.toCreateMap()).await()
            }
            recordAuditLog("UPDATE_PLATFORM_CONFIG", "default", "Updated margins (${config.profitMarginPercent}%) and provider (${config.activeVtuProvider})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminProcessAuthorizedRefund(tx: VtuTransaction): Result<Unit> {
        val path = "transactions/${tx.reference}"
        return try {
            requireUserId()
            require(tx.status != TransactionStatus.REFUNDED.name) { "Transaction already refunded." }
            val txRef = db.collection("transactions").document(tx.reference)
            val userRef = db.collection("users").document(tx.userId)
            val refundRefId = NigerianValidators.generateIdempotencyReference("REF")
            val refundDocRef = db.collection("transactions").document(refundRefId)

            db.runBatch { batch ->
                batch.update(
                    txRef,
                    mapOf(
                        "status" to TransactionStatus.REFUNDED.name,
                        "providerResponseMessage" to "Authorized refund processed by Admin",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    userRef,
                    mapOf(
                        "walletBalanceKobo" to FieldValue.increment(tx.amountKobo),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    refundDocRef,
                    VtuTransaction(
                        userId = tx.userId,
                        customerName = tx.customerName,
                        customerEmail = tx.customerEmail,
                        reference = refundRefId,
                        serviceType = "REFUND",
                        provider = tx.provider,
                        planOrPackageName = "Refund for ${tx.reference}",
                        recipientTarget = tx.recipientTarget,
                        amountKobo = tx.amountKobo,
                        paymentMethod = "SYSTEM",
                        status = TransactionStatus.SUCCESSFUL.name,
                        providerResponseMessage = "Admin authorized wallet credit"
                    ).toCreateMap()
                )
            }.await()

            recordAuditLog("AUTHORIZE_REFUND", tx.reference, "Refunded ${tx.amountKobo} kobo to ${tx.customerEmail}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminReplySupportTicket(
        ticketId: String,
        newStatus: TicketStatus,
        reply: String
    ): Result<Unit> {
        val path = "support_tickets/$ticketId"
        return try {
            requireUserId()
            db.collection("support_tickets").document(ticketId).update(
                mapOf(
                    "status" to newStatus.name,
                    "adminReply" to reply.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog("REPLY_SUPPORT_TICKET", ticketId, "Set status=${newStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSendBroadcastNotification(
        targetUserId: String,
        title: String,
        message: String
    ): Result<Unit> {
        val path = "users/$targetUserId/notifications"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).collection("notifications").document().set(
                UserNotification(
                    userId = targetUserId,
                    title = title.trim().take(100),
                    message = message.trim().take(500),
                    category = "SYSTEM",
                    read = false
                ).toCreateMap()
            ).await()
            recordAuditLog("SEND_NOTIFICATION", targetUserId, "Sent notification: $title")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSeedNigerianCatalog(): Result<Unit> {
        val path = "service_catalog"
        return try {
            requireUserId()
            val defaults = listOf(
                ServiceCatalogItem("DATA_MTN_SME_1GB", "DATA", "MTN", "SME", "MTN 1GB SME", "1GB", "30 Days", 26000L, 28500L, "MTN_SME_1GB", true),
                ServiceCatalogItem("DATA_MTN_SME_2GB", "DATA", "MTN", "SME", "MTN 2GB SME", "2GB", "30 Days", 52000L, 56000L, "MTN_SME_2GB", true),
                ServiceCatalogItem("DATA_MTN_SME_5GB", "DATA", "MTN", "SME", "MTN 5GB SME", "5GB", "30 Days", 130000L, 140000L, "MTN_SME_5GB", true),
                ServiceCatalogItem("DATA_MTN_DAILY_1GB", "DATA", "MTN", "DAILY", "MTN 1GB Daily", "1GB", "1 Day", 32000L, 35000L, "MTN_D_1GB", true),
                ServiceCatalogItem("DATA_MTN_WEEKLY_6GB", "DATA", "MTN", "WEEKLY", "MTN 6GB Weekly", "6GB", "7 Days", 145000L, 155000L, "MTN_W_6GB", true),
                ServiceCatalogItem("DATA_AIRTEL_CG_1GB", "DATA", "AIRTEL", "MONTHLY", "Airtel 1GB Corporate", "1GB", "30 Days", 27500L, 30000L, "AIR_CG_1GB", true),
                ServiceCatalogItem("DATA_AIRTEL_CG_2GB", "DATA", "AIRTEL", "MONTHLY", "Airtel 2GB Corporate", "2GB", "30 Days", 55000L, 60000L, "AIR_CG_2GB", true),
                ServiceCatalogItem("DATA_AIRTEL_WEEKLY_2GB", "DATA", "AIRTEL", "WEEKLY", "Airtel 2GB Weekly", "2GB", "7 Days", 68000L, 75000L, "AIR_W_2GB", true),
                ServiceCatalogItem("DATA_GLO_CG_1GB", "DATA", "GLO", "MONTHLY", "Glo 1GB Corporate", "1GB", "30 Days", 25000L, 28000L, "GLO_CG_1GB", true),
                ServiceCatalogItem("DATA_GLO_CG_3GB", "DATA", "GLO", "MONTHLY", "Glo 3GB Corporate", "3GB", "30 Days", 75000L, 82000L, "GLO_CG_3GB", true),
                ServiceCatalogItem("DATA_9MOBILE_1GB", "DATA", "9MOBILE", "MONTHLY", "9mobile 1GB Corporate", "1GB", "30 Days", 24000L, 27000L, "9MOB_CG_1GB", true),
                ServiceCatalogItem("DATA_9MOBILE_2GB", "DATA", "9MOBILE", "MONTHLY", "9mobile 2GB Corporate", "2GB", "30 Days", 48000L, 53000L, "9MOB_CG_2GB", true),
                ServiceCatalogItem("CABLE_DSTV_PADI", "CABLE", "DSTV", "BOUQUET", "DStv Padi", "40+ Channels", "1 Month", 340000L, 360000L, "DSTV_PADI", true),
                ServiceCatalogItem("CABLE_DSTV_YANGA", "CABLE", "DSTV", "BOUQUET", "DStv Yanga", "85+ Channels", "1 Month", 490000L, 510000L, "DSTV_YANGA", true),
                ServiceCatalogItem("CABLE_DSTV_CONFAM", "CABLE", "DSTV", "BOUQUET", "DStv Confam", "105+ Channels", "1 Month", 890000L, 930000L, "DSTV_CONFAM", true),
                ServiceCatalogItem("CABLE_GOTV_JOLLI", "CABLE", "GOTV", "BOUQUET", "GOtv Jolli", "65+ Channels", "1 Month", 470000L, 485000L, "GOTV_JOLLI", true),
                ServiceCatalogItem("CABLE_GOTV_MAX", "CABLE", "GOTV", "BOUQUET", "GOtv Max", "75+ Channels", "1 Month", 695000L, 720000L, "GOTV_MAX", true),
                ServiceCatalogItem("CABLE_STARTIMES_BASIC", "CABLE", "STARTIMES", "BOUQUET", "StarTimes Basic", "55+ Channels", "1 Month", 285000L, 300000L, "ST_BASIC", true)
            )
            val batch = db.batch()
            defaults.forEach { item ->
                batch.set(db.collection("service_catalog").document(item.id), item.toCreateMap())
            }
            batch.set(db.collection("platform_config").document("default"), PlatformConfig().toCreateMap())
            batch.commit().await()
            recordAuditLog("SEED_CATALOG", "service_catalog", "Seeded ${defaults.size} Nigerian VTU & Cable catalog items")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
