package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ServiceType(val label: String) {
    DATA("Mobile Data"),
    AIRTIME("Airtime"),
    RECHARGE_PIN("Recharge PIN"),
    ELECTRICITY("Electricity"),
    CABLE_TV("Cable TV"),
    WALLET_FUND("Wallet Funding"),
    REFERRAL_BONUS("Referral Bonus"),
    REFUND("Refund");

    companion object {
        fun fromRaw(raw: String): ServiceType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DATA
    }
}

enum class TransactionStatus(val label: String) {
    PENDING("Pending"),
    SUCCESSFUL("Successful"),
    FAILED("Failed"),
    REFUNDED("Refunded");

    companion object {
        fun fromRaw(raw: String): TransactionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class PaymentMethod(val label: String) {
    WALLET("IB DATA Wallet"),
    PAYSTACK("Paystack"),
    FLUTTERWAVE("Flutterwave"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WALLET
    }
}

enum class AccountStatus {
    ACTIVE, SUSPENDED;

    companion object {
        fun fromRaw(raw: String): AccountStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class UserRole(val label: String) {
    CUSTOMER("Customer"),
    SUPPORT("Support Staff"),
    ADMIN("Admin"),
    SUPER_ADMIN("Super Admin");

    fun isStaff(): Boolean = this == SUPPORT || this == ADMIN || this == SUPER_ADMIN

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOMER
    }
}

enum class TicketStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String): TicketStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val profileCompleted: Boolean = false,
    val referralCode: String = "",
    val referredByCode: String = "",
    val walletBalanceKobo: Long = 0L,
    val referralEarningsKobo: Long = 0L,
    val totalSpentKobo: Long = 0L,
    val totalTransactionsCount: Long = 0L,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val role: String = UserRole.CUSTOMER.name,
    val notificationsEnabled: Boolean = true,
    val darkModePreferred: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "fullName" to fullName.take(80),
        "email" to email.take(120),
        "phoneNumber" to phoneNumber.take(20),
        "profileCompleted" to profileCompleted,
        "referralCode" to referralCode.take(20),
        "referredByCode" to referredByCode.take(20),
        "walletBalanceKobo" to walletBalanceKobo,
        "referralEarningsKobo" to referralEarningsKobo,
        "totalSpentKobo" to totalSpentKobo,
        "totalTransactionsCount" to totalTransactionsCount,
        "accountStatus" to accountStatus,
        "role" to role,
        "notificationsEnabled" to notificationsEnabled,
        "darkModePreferred" to darkModePreferred,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class VtuTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val reference: String = "",
    val serviceType: String = ServiceType.DATA.name,
    val provider: String = "",
    val planOrPackageName: String = "",
    val recipientTarget: String = "",
    val amountKobo: Long = 0L,
    val paymentMethod: String = PaymentMethod.WALLET.name,
    val status: String = TransactionStatus.PENDING.name,
    val tokenOrPins: String? = null,
    val providerResponseMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "customerName" to customerName.take(80),
        "customerEmail" to customerEmail.take(120),
        "reference" to reference.take(64),
        "serviceType" to serviceType,
        "provider" to provider.take(40),
        "planOrPackageName" to planOrPackageName.take(120),
        "recipientTarget" to recipientTarget.take(64),
        "amountKobo" to amountKobo,
        "paymentMethod" to paymentMethod,
        "status" to status,
        "tokenOrPins" to tokenOrPins?.take(500),
        "providerResponseMessage" to providerResponseMessage?.take(300),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "SYSTEM",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.take(100),
        "message" to message.take(500),
        "category" to category,
        "read" to read,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val referredUid: String = "",
    val referredLabel: String = "",
    val commissionKobo: Long = 0L,
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerEmail: String = "",
    val subject: String = "",
    val transactionRef: String? = null,
    val message: String = "",
    val status: String = TicketStatus.OPEN.name,
    val adminReply: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "customerEmail" to customerEmail.take(120),
        "subject" to subject.take(100),
        "transactionRef" to transactionRef?.takeIf { it.isNotBlank() }?.take(64),
        "message" to message.take(1000),
        "status" to status,
        "adminReply" to adminReply?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class ServiceCatalogItem(
    @DocumentId val id: String = "",
    val serviceType: String = "DATA",
    val provider: String = "MTN",
    val category: String = "SME",
    val name: String = "",
    val allowance: String = "",
    val validity: String = "",
    val baseCostKobo: Long = 0L,
    val sellingPriceKobo: Long = 0L,
    val providerPlanCode: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "serviceType" to serviceType,
        "provider" to provider.take(30),
        "category" to category.take(30),
        "name" to name.take(80),
        "allowance" to allowance.take(40),
        "validity" to validity.take(40),
        "baseCostKobo" to baseCostKobo,
        "sellingPriceKobo" to sellingPriceKobo,
        "providerPlanCode" to providerPlanCode.take(64),
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "",
    val activeVtuProvider: String = "Authorized Nigerian VTU Gateway",
    val apiEnvironment: String = "SANDBOX",
    val profitMarginPercent: Double = 3.5,
    val referralCommissionPercent: Double = 2.0,
    val minFundingKobo: Long = 50000L, // ₦500
    val maxFundingKobo: Long = 50000000L, // ₦500,000
    val announcementTitle: String = "Welcome to IB DATA",
    val announcementBody: String = "Configure VTU & Paystack backend credentials in backend/.env to enable live fulfillment.",
    val promoDiscountLabel: String = "Instant SME & Gifting Rates",
    val maintenanceMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "activeVtuProvider" to activeVtuProvider.take(60),
        "apiEnvironment" to apiEnvironment,
        "profitMarginPercent" to profitMarginPercent,
        "referralCommissionPercent" to referralCommissionPercent,
        "minFundingKobo" to minFundingKobo,
        "maxFundingKobo" to maxFundingKobo,
        "announcementTitle" to announcementTitle.take(100),
        "announcementBody" to announcementBody.take(400),
        "promoDiscountLabel" to promoDiscountLabel.take(80),
        "maintenanceMode" to maintenanceMode,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AdminAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.ADMIN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "email" to email.take(120),
        "displayName" to displayName.take(80),
        "role" to role,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "adminUid" to adminUid,
        "adminEmail" to adminEmail.take(120),
        "action" to action.take(80),
        "targetId" to targetId.take(128),
        "details" to details.take(500),
        "createdAt" to FieldValue.serverTimestamp()
    )
}
