package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.concurrent.TimeUnit

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class CoverageType(val label: String) {
    WARRANTY("Warranty"),
    GUARANTEE("Guarantee"),
    BOTH("Warranty + Guarantee"),
    NONE("No Coverage");

    companion object {
        fun fromRaw(raw: String): CoverageType =
            enumValues<CoverageType>().firstOrNull { it.name == raw } ?: NONE
    }
}

enum class LedgerEntryType(val label: String) {
    PAYMENT("Payment Received"),
    DUE_ADDED("Due Added (Baki)"),
    SALE("Product Sale");

    companion object {
        fun fromRaw(raw: String): LedgerEntryType =
            enumValues<LedgerEntryType>().firstOrNull { it.name == raw } ?: SALE
    }
}

enum class ReminderChannel(val label: String) {
    WHATSAPP("WhatsApp"),
    SMS("SMS"),
    CALL("Call");

    companion object {
        fun fromRaw(raw: String): ReminderChannel? =
            enumValues<ReminderChannel>().firstOrNull { it.name == raw }
    }
}

enum class WarrantyUrgency {
    EXPIRED,
    EXPIRING_SOON,
    ACTIVE,
    NONE
}

enum class ReminderLanguage(val label: String) {
    BANGLISH("Banglish"),
    BANGLA("বাংলা"),
    ENGLISH("English")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val activeShopId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Shop(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerEmail: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val currencySymbol: String = "৳",
    val defaultReminderDays: Long = 7L,
    val staffEmails: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun ownedBy(uid: String): Boolean = ownerId == uid
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val staffEmails: List<String> = emptyList(),
    val name: String = "",
    val category: String = "General",
    val sku: String = "",
    val buyPrice: Double = 0.0,
    val sellPrice: Double = 0.0,
    val stockQty: Long = 0L,
    val warrantyMonths: Long = 0L,
    val guaranteeMonths: Long = 0L,
    val unit: String = "pcs",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val staffEmails: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val dueAmount: Double = 0.0,
    val totalPurchased: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WarrantySale(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val staffEmails: List<String> = emptyList(),
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val productId: String = "",
    val productName: String = "",
    val serialOrImei: String = "",
    val quantity: Long = 1L,
    val unitPrice: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAmount: Double = 0.0,
    val coverageType: String = "WARRANTY",
    val warrantyMonths: Long = 0L,
    val guaranteeMonths: Long = 0L,
    val purchaseDateMillis: Long = 0L,
    val warrantyExpiryMillis: Long = 0L,
    val guaranteeExpiryMillis: Long = 0L,
    val reminderDaysBefore: Long = 7L,
    val reminderSent: Boolean = false,
    val lastRemindedAtMillis: Long = 0L,
    val lastReminderChannel: String = "",
    val notes: String = "",
    val recordedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    /**
     * Returns the soonest non-expired coverage timestamp, or the latest expired coverage timestamp.
     */
    fun primaryExpiryMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val active = listOf(warrantyExpiryMillis, guaranteeExpiryMillis).filter { it > 0L }
        if (active.isEmpty()) return 0L
        val upcoming = active.filter { it >= startOfDayMillis(nowMillis) }
        return if (upcoming.isNotEmpty()) upcoming.min() else active.max()
    }

    fun primaryCoverageLabel(nowMillis: Long = System.currentTimeMillis()): String {
        val target = primaryExpiryMillis(nowMillis)
        return when {
            target == 0L -> "No Coverage"
            warrantyExpiryMillis == target && guaranteeExpiryMillis == target -> "Warranty & Guarantee"
            guaranteeExpiryMillis == target -> "Guarantee"
            else -> "Warranty"
        }
    }

    fun daysRemaining(nowMillis: Long = System.currentTimeMillis()): Long? {
        val expiry = primaryExpiryMillis(nowMillis)
        if (expiry <= 0L) return null
        val diff = startOfDayMillis(expiry) - startOfDayMillis(nowMillis)
        return TimeUnit.MILLISECONDS.toDays(diff)
    }

    fun urgency(nowMillis: Long = System.currentTimeMillis()): WarrantyUrgency {
        val days = daysRemaining(nowMillis) ?: return WarrantyUrgency.NONE
        return when {
            days < 0L -> WarrantyUrgency.EXPIRED
            days <= reminderDaysBefore -> WarrantyUrgency.EXPIRING_SOON
            else -> WarrantyUrgency.ACTIVE
        }
    }
}

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val staffEmails: List<String> = emptyList(),
    val customerId: String = "",
    val customerName: String = "",
    val entryType: String = "PAYMENT",
    val amount: Double = 0.0,
    val note: String = "",
    val recordedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

fun addMonthsToMillis(startMillis: Long, months: Int): Long {
    if (months <= 0) return 0L
    val cal = Calendar.getInstance()
    cal.timeInMillis = startMillis
    cal.add(Calendar.MONTH, months)
    return cal.timeInMillis
}

fun startOfDayMillis(epochMillis: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = epochMillis
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

val DefaultProductCategories = listOf(
    "Mobile",
    "Electronics",
    "Accessories",
    "Appliance",
    "Hardware",
    "Battery / IPS",
    "General",
)

val DefaultUnits = listOf("pcs", "box", "set", "pair", "kg", "meter")
