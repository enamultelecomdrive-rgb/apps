package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RepairJobStatus(val labelEn: String, val labelBn: String) {
    RECEIVED("Received", "রিসিভ হয়েছে"),
    IN_PROGRESS("In Progress", "কাজ চলছে"),
    READY("Ready", "রেডি"),
    DELIVERED("Delivered", "ডেলিভারি হয়েছে"),
    RETURNED("Returned", "ফেরত");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    fun nextStatus(): RepairJobStatus? = when (this) {
        RECEIVED -> IN_PROGRESS
        IN_PROGRESS -> READY
        READY -> DELIVERED
        DELIVERED, RETURNED -> null
    }

    companion object {
        fun fromRaw(raw: String): RepairJobStatus =
            enumValues<RepairJobStatus>().firstOrNull { it.name == raw } ?: RECEIVED
    }
}

enum class QuickServiceType(val labelEn: String, val labelBn: String) {
    FLASHING("Flashing", "ফ্ল্যাশিং"),
    FRP_LOCK("FRP Lock", "FRP লক"),
    COUNTRY_UNLOCK("Country Unlock", "কান্ট্রি আনলক"),
    SIM_REPLACE("SIM Replace", "সিম রিপ্লেস"),
    SIM_REG("SIM Reg", "সিম রেজিস্ট্রেশন"),
    SOFTWARE_OTHER("Software / Other", "সফটওয়্যার / অন্যান্য");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String): QuickServiceType =
            enumValues<QuickServiceType>().firstOrNull { it.name == raw } ?: SOFTWARE_OTHER
    }
}

val DefaultProblemTypes = listOf(
    "Display",
    "Battery",
    "Charging Port",
    "Speaker / Mic",
    "Motherboard / IC",
    "Water Damage",
    "Network / SIM",
    "Software",
    "Camera",
    "Other",
)

val DefaultExpenseCategories = listOf(
    "Parts Purchase",
    "Tools & Supplies",
    "Shop Rent",
    "Electricity / Net",
    "Staff Allowance",
    "Conveyance",
    "Other",
)

val DefaultAccessoriesOptions = listOf(
    "SIM",
    "Memory Card",
    "Back Cover",
    "Charger",
    "Battery",
    "Box",
)

@Keep
@IgnoreExtraProperties
data class RepairJob(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val staffEmails: List<String> = emptyList(),
    val jobNumber: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val deviceModel: String = "",
    val imei: String = "",
    val problemType: String = "Display",
    val problemDesc: String = "",
    val lockInfo: String = "",
    val accessoriesReceived: String = "",
    val estimatedCost: Double = 0.0,
    val partsCost: Double = 0.0,
    val advancePaid: Double = 0.0,
    val dueAmount: Double = 0.0,
    val status: String = RepairJobStatus.RECEIVED.name,
    val technicianName: String = "",
    val receivedAtMillis: Long = 0L,
    val deliveryDateMillis: Long = 0L,
    val notes: String = "",
    val recordedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun jobStatus(): RepairJobStatus = RepairJobStatus.fromRaw(status)
    fun estimatedProfit(): Double = (estimatedCost - partsCost).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class ShopExpense(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val staffEmails: List<String> = emptyList(),
    val title: String = "",
    val category: String = "Other",
    val amount: Double = 0.0,
    val dateMillis: Long = 0L,
    val note: String = "",
    val recordedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class QuickService(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val staffEmails: List<String> = emptyList(),
    val serviceType: String = QuickServiceType.SOFTWARE_OTHER.name,
    val customerName: String = "",
    val customerPhone: String = "",
    val deviceOrSim: String = "",
    val charge: Double = 0.0,
    val cost: Double = 0.0,
    val technicianName: String = "",
    val dateMillis: Long = 0L,
    val note: String = "",
    val recordedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun type(): QuickServiceType = QuickServiceType.fromRaw(serviceType)
    fun profit(): Double = (charge - cost).coerceAtLeast(0.0)
}

data class TechnicianStat(
    val name: String,
    val jobCount: Int,
    val quickServiceCount: Int,
    val revenue: Double,
    val profit: Double,
)

data class ServicingSummary(
    val activeJobCount: Int = 0,
    val readyJobCount: Int = 0,
    val deliveredJobCount: Int = 0,
    val todayServiceRevenue: Double = 0.0,
    val totalServiceRevenue: Double = 0.0,
    val totalPartsAndSwCost: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val netProfit: Double = 0.0,
    val todayNetProfit: Double = 0.0,
    val technicianStats: List<TechnicianStat> = emptyList(),
)
