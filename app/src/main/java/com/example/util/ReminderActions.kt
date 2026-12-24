package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ReminderLanguage
import com.example.data.RepairJob
import com.example.data.RepairJobStatus
import com.example.data.WarrantySale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReminderActions {
    private const val CHANNEL_ID = "dokanhisab_warranty_alerts"
    private const val SUMMARY_NOTIFICATION_ID = 4101

    /**
     * Normalizes local Bangladeshi numbers (e.g. 01712345678 -> 8801712345678) for wa.me links.
     */
    fun normalizePhoneForWhatsApp(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.startsWith("880") && digits.length >= 13 -> digits
            digits.startsWith("01") && digits.length == 11 -> "88$digits"
            digits.startsWith("1") && digits.length == 10 -> "880$digits"
            else -> digits
        }
    }

    fun buildWarrantyMessage(
        shopName: String,
        sale: WarrantySale,
        language: ReminderLanguage,
    ): String {
        val expiryMillis = sale.primaryExpiryMillis()
        val dateText = if (expiryMillis > 0L) formatShortDate(expiryMillis) else "N/A"
        val daysLeft = sale.daysRemaining()
        val coverage = sale.primaryCoverageLabel()
        val serialSuffix = if (sale.serialOrImei.isNotBlank()) " (S/N: ${sale.serialOrImei})" else ""
        val dueSuffixBn = if (sale.dueAmount > 0.0) "\nবাকি টাকা: ৳${formatAmountPlain(sale.dueAmount)}" else ""
        val dueSuffixBanglish = if (sale.dueAmount > 0.0) "\nBaki taka: ৳${formatAmountPlain(sale.dueAmount)}" else ""
        val dueSuffixEn = if (sale.dueAmount > 0.0) "\nRemaining due: ৳${formatAmountPlain(sale.dueAmount)}" else ""

        return when (language) {
            ReminderLanguage.BANGLISH -> {
                val statusText = when {
                    daysLeft == null -> "mayad update korte jogajog korun"
                    daysLeft < 0 -> "${-daysLeft} din age shesh hoyeche ($dateText)"
                    daysLeft == 0L -> "ajkei ($dateText) shesh hocche!"
                    else -> "matro $daysLeft din baki ($dateText)"
                }
                "Assalamu Alaikum ${sale.customerName},\n" +
                    "$shopName theke janacchi: apnar ${sale.productName}$serialSuffix er $coverage mayad $statusText." +
                    "$dueSuffixBanglish\n" +
                    "Kono shomossha ba service lagle mayad shesh howar agei amader shathe jogajog korun. Dhonnobad!"
            }
            ReminderLanguage.BANGLA -> {
                val statusText = when {
                    daysLeft == null -> "মেয়াদ সম্পর্কে জানতে যোগাযোগ করুন"
                    daysLeft < 0 -> "${-daysLeft} দিন আগে শেষ হয়েছে ($dateText)"
                    daysLeft == 0L -> "আজকেই ($dateText) শেষ হচ্ছে!"
                    else -> "মাত্র $daysLeft দিন বাকি ($dateText)"
                }
                "আসসালামু আলাইকুম ${sale.customerName},\n" +
                    "$shopName থেকে জানাচ্ছি: আপনার ${sale.productName}$serialSuffix পণ্যের $coverage মেয়াদ $statusText।" +
                    "$dueSuffixBn\n" +
                    "কোনো সমস্যা বা সার্ভিস লাগলে মেয়াদ শেষ হওয়ার আগেই আমাদের সাথে যোগাযোগ করুন। ধন্যবাদ!"
            }
            ReminderLanguage.ENGLISH -> {
                val statusText = when {
                    daysLeft == null -> "is due for review"
                    daysLeft < 0 -> "expired ${-daysLeft} day(s) ago on $dateText"
                    daysLeft == 0L -> "expires today ($dateText)"
                    else -> "expires in $daysLeft day(s) on $dateText"
                }
                "Hello ${sale.customerName},\n" +
                    "Friendly reminder from $shopName: the $coverage for your ${sale.productName}$serialSuffix $statusText." +
                    "$dueSuffixEn\n" +
                    "Please contact us before expiry if you need any support or service. Thank you!"
            }
        }
    }

    fun buildRepairStatusMessage(
        shopName: String,
        job: RepairJob,
        isBn: Boolean,
    ): String {
        val status = job.jobStatus()
        val dueLineBn = if (job.dueAmount > 0.0) "\nবাকি টাকা: ৳${formatAmountPlain(job.dueAmount)}" else ""
        val dueLineEn = if (job.dueAmount > 0.0) "\nRemaining Due: ৳${formatAmountPlain(job.dueAmount)}" else ""

        return if (isBn) {
            val statusMsg = when (status) {
                RepairJobStatus.RECEIVED -> "আপনার মোবাইলটি সার্ভিসিংয়ের জন্য জমা নেওয়া হয়েছে।"
                RepairJobStatus.IN_PROGRESS -> "আপনার মোবাইলের সার্ভিসিং কাজ চলছে।"
                RepairJobStatus.READY -> "আপনার মোবাইলটি ঠিক হয়ে গেছে এবং ডেলিভারির জন্য রেডি! দয়া করে রিসিভ টোকেনসহ এসে সংগ্রহ করুন।"
                RepairJobStatus.DELIVERED -> "আপনার মোবাইলটি ডেলিভারি সম্পন্ন হয়েছে। আমাদের সাথে থাকার জন্য ধন্যবাদ!"
                RepairJobStatus.RETURNED -> "আপনার মোবাইলটি ফেরত দেওয়ার জন্য প্রস্তুত।"
            }
            "আসসালামু আলাইকুম ${job.customerName},\n" +
                "$shopName থেকে জানাচ্ছি:\n" +
                "জব নম্বর: #${job.jobNumber}\n" +
                "মডেল: ${job.deviceModel} (${job.problemType})\n" +
                "$statusMsg$dueLineBn\n" +
                "ধন্যবাদ!"
        } else {
            val statusMsg = when (status) {
                RepairJobStatus.RECEIVED -> "Your device has been received for servicing."
                RepairJobStatus.IN_PROGRESS -> "Your device repair is currently in progress."
                RepairJobStatus.READY -> "Your device is repaired and READY for pickup! Please bring your job token."
                RepairJobStatus.DELIVERED -> "Your device has been delivered. Thank you for choosing us!"
                RepairJobStatus.RETURNED -> "Your device is ready to be returned."
            }
            "Hello ${job.customerName},\n" +
                "Update from $shopName:\n" +
                "Job No: #${job.jobNumber}\n" +
                "Model: ${job.deviceModel} (${job.problemType})\n" +
                "$statusMsg$dueLineEn\n" +
                "Thank you!"
        }
    }

    fun openWhatsApp(context: Context, rawPhone: String, message: String): Boolean {
        val phone = normalizePhoneForWhatsApp(rawPhone)
        val encodedMsg = Uri.encode(message)
        val uri = Uri.parse("https://wa.me/$phone?text=$encodedMsg")

        // Prefer WhatsApp or WhatsApp Business directly when installed
        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b", null)
        for (pkg in candidates) {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (pkg != null) setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
                if (pkg == null) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.msg_whatsapp_not_installed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        return false
    }

    fun openSms(context: Context, rawPhone: String, message: String): Boolean {
        val phone = rawPhone.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:$phone")
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            Toast.makeText(context, context.getString(R.string.msg_sms_unavailable), Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun openDialer(context: Context, rawPhone: String): Boolean {
        val phone = rawPhone.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            Toast.makeText(context, context.getString(R.string.msg_dialer_unavailable), Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.notification_channel_warranty)
            val descriptionText = context.getString(R.string.notification_channel_warranty_desc)
            val channel = NotificationChannel(
                CHANNEL_ID,
                name,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = descriptionText }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showWarrantySummaryNotification(
        context: Context,
        shopName: String,
        expiringCount: Int,
        expiredCount: Int,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureNotificationChannel(context)

        val title = if (expiringCount > 0) {
            "$expiringCount warranty alert(s) in $shopName"
        } else {
            "$shopName warranty check complete"
        }
        val body = when {
            expiringCount > 0 && expiredCount > 0 ->
                "$expiringCount expiring soon and $expiredCount expired. Tap to send WhatsApp or SMS reminders."
            expiringCount > 0 ->
                "$expiringCount product warranty/guarantee(s) expiring soon. Tap to notify customers."
            expiredCount > 0 ->
                "$expiredCount expired coverage record(s) need review."
            else ->
                "All customer warranties and guarantees are safely tracked and backed up."
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(SUMMARY_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun formatShortDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return "—"
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(epochMillis))
    }

    fun formatAmountPlain(amount: Double): String {
        return if (amount % 1.0 == 0.0) {
            String.format(Locale.US, "%,.0f", amount)
        } else {
            String.format(Locale.US, "%,.2f", amount)
        }
    }
}
