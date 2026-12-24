package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.Settings
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.Customer
import com.example.data.LedgerEntry
import com.example.data.LedgerEntryType
import com.example.data.Product
import com.example.data.RepairJob
import com.example.data.Shop
import com.example.data.WarrantySale
import com.example.data.WarrantyUrgency
import com.example.ui.components.PatternLockUtils
import com.example.ui.components.formatCurrency
import com.example.viewmodel.ShopSummaryStats
import java.io.FileOutputStream
import java.io.IOException

object PrintHelper {

    private const val PAGE_WIDTH = 595   // A4 width in PostScript points (72 dpi)
    private const val PAGE_HEIGHT = 842  // A4 height in PostScript points
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2
    private const val DEFAULT_SHOP_PHONES = "01758232475, 01316045167"

    private const val COLOR_NAVY = 0xFF0B2540.toInt()
    private const val COLOR_EMERALD = 0xFF0B6B52.toInt()
    private const val COLOR_RED = 0xFFB81D24.toInt()
    private const val COLOR_TEXT = 0xFF1A1D21.toInt()
    private const val COLOR_MUTED = 0xFF5D6670.toInt()
    private const val COLOR_BORDER = 0xFFD5DCE2.toInt()
    private const val COLOR_SURFACE = 0xFFF4F7F6.toInt()

    fun openPrintSettings(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_PRINT_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun printWarrantyInvoice(
        context: Context,
        shop: Shop,
        sale: WarrantySale,
        isBn: Boolean,
    ): Boolean {
        val docName = "EnamulTelecom_Memo_${sale.customerName.safeFilePart()}"
        return startPdfPrint(context, docName) { canvas, logo, bnFont ->
            drawHeader(
                canvas = canvas,
                logo = logo,
                bnFont = bnFont,
                shop = shop,
                title = if (isBn) "বিক্রয় মেমো ও ওয়ারেন্টি কার্ড" else "SALES MEMO & WARRANTY CARD",
                subtitle = if (isBn) "তারিখ: ${ReminderActions.formatShortDate(sale.purchaseDateMillis)}"
                else "Date: ${ReminderActions.formatShortDate(sale.purchaseDateMillis)}",
            )

            var y = 148f

            // Customer & Invoice Box
            val infoRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f)
            drawCardBox(canvas, infoRect, COLOR_SURFACE, COLOR_BORDER)

            val labelPaint = textPaint(9f, COLOR_MUTED, bnFont)
            val valPaint = textPaint(11f, COLOR_TEXT, bnFont, bold = true)

            canvas.drawText(if (isBn) "কাস্টমারের নাম" else "Customer Name", MARGIN + 12f, y + 20f, labelPaint)
            drawEllipsized(canvas, sale.customerName, MARGIN + 12f, y + 38f, 240f, valPaint)
            canvas.drawText("${if (isBn) "ফোন" else "Phone"}: ${sale.customerPhone}", MARGIN + 12f, y + 54f, labelPaint)

            val rightX = PAGE_WIDTH / 2f + 16f
            val memoRef = sale.id.takeLast(6).uppercase().ifBlank { "ET-${(sale.purchaseDateMillis % 10000)}" }
            canvas.drawText(if (isBn) "মেমো নম্বর" else "Memo No", rightX, y + 20f, labelPaint)
            canvas.drawText("#$memoRef", rightX, y + 38f, valPaint)
            if (sale.serialOrImei.isNotBlank()) {
                canvas.drawText("IMEI / S/N: ${sale.serialOrImei}", rightX, y + 54f, labelPaint)
            } else {
                canvas.drawText(
                    "${if (isBn) "প্রস্তুতকারী" else "By"}: ${sale.recordedByEmail.substringBefore("@").ifBlank { shop.ownerEmail.substringBefore("@") }}",
                    rightX, y + 54f, labelPaint
                )
            }

            y += 84f

            // Item Table Header
            val tableHeaderRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f)
            val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_EMERALD }
            canvas.drawRoundRect(tableHeaderRect, 5f, 5f, headerFill)
            val thPaint = textPaint(9.5f, Color.WHITE, bnFont, bold = true)
            canvas.drawText(if (isBn) "পণ্যের বিবরণ" else "Product Description", MARGIN + 10f, y + 17f, thPaint)
            canvas.drawText(if (isBn) "সংখ্যা" else "Qty", MARGIN + 295f, y + 17f, thPaint)
            canvas.drawText(if (isBn) "একক দর" else "Unit Price", MARGIN + 350f, y + 17f, thPaint)
            canvas.drawText(if (isBn) "মোট" else "Total", MARGIN + 445f, y + 17f, thPaint)
            y += 26f

            // Item Row
            val rowRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 48f)
            drawCardBox(canvas, rowRect, Color.WHITE, COLOR_BORDER)
            drawEllipsized(canvas, sale.productName, MARGIN + 10f, y + 22f, 270f, valPaint)
            val detailLine = buildString {
                if (sale.warrantyMonths > 0) append("${sale.warrantyMonths} ${if (isBn) "মাস ওয়ারেন্টি" else "mo Warranty"}")
                if (sale.warrantyMonths > 0 && sale.guaranteeMonths > 0) append("  •  ")
                if (sale.guaranteeMonths > 0) append("${sale.guaranteeMonths} ${if (isBn) "মাস গ্যারান্টি" else "mo Guarantee"}")
            }
            if (detailLine.isNotBlank()) {
                canvas.drawText(detailLine, MARGIN + 10f, y + 38f, labelPaint)
            }
            val numPaint = textPaint(10.5f, COLOR_TEXT, bnFont)
            canvas.drawText(sale.quantity.toString(), MARGIN + 298f, y + 26f, numPaint)
            canvas.drawText(formatCurrency(sale.unitPrice, shop.currencySymbol), MARGIN + 350f, y + 26f, numPaint)
            canvas.drawText(formatCurrency(sale.totalAmount, shop.currencySymbol), MARGIN + 445f, y + 26f, valPaint)
            y += 66f

            // Totals Box (right-aligned)
            val totalsRect = RectF(PAGE_WIDTH - MARGIN - 220f, y, PAGE_WIDTH - MARGIN, y + 84f)
            drawCardBox(canvas, totalsRect, COLOR_SURFACE, COLOR_BORDER)
            val txLabel = totalsRect.left + 12f
            val txVal = totalsRect.right - 12f
            val rLabelPaint = textPaint(10f, COLOR_MUTED, bnFont)
            val rValPaint = textPaint(11f, COLOR_TEXT, bnFont, bold = true).apply { textAlign = Paint.Align.RIGHT }

            canvas.drawText(if (isBn) "মোট বিল:" else "Total Amount:", txLabel, y + 24f, rLabelPaint)
            canvas.drawText(formatCurrency(sale.totalAmount, shop.currencySymbol), txVal, y + 24f, rValPaint)

            canvas.drawText(if (isBn) "নগদ জমা:" else "Paid Amount:", txLabel, y + 46f, rLabelPaint)
            rValPaint.color = COLOR_EMERALD
            canvas.drawText(formatCurrency(sale.paidAmount, shop.currencySymbol), txVal, y + 46f, rValPaint)

            val duePaint = textPaint(11.5f, if (sale.dueAmount > 0) COLOR_RED else COLOR_EMERALD, bnFont, bold = true)
                .apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(if (isBn) "বাকি (Due):" else "Balance Due:", txLabel, y + 70f, rLabelPaint)
            canvas.drawText(formatCurrency(sale.dueAmount, shop.currencySymbol), txVal, y + 70f, duePaint)

            // Warranty Certificate Box (left side)
            if (sale.warrantyExpiryMillis > 0L || sale.guaranteeExpiryMillis > 0L) {
                val wBox = RectF(MARGIN, y, PAGE_WIDTH - MARGIN - 236f, y + 84f)
                drawCardBox(canvas, wBox, 0xFFFFF8EC.toInt(), 0xFFE5B869.toInt())
                val wTitle = textPaint(10f, 0xFF8A4B00.toInt(), bnFont, bold = true)
                val wBody = textPaint(9.5f, COLOR_TEXT, bnFont)
                canvas.drawText(
                    if (isBn) "ওয়ারেন্টি ও গ্যারান্টি মেয়াদ" else "WARRANTY & GUARANTEE COVERAGE",
                    wBox.left + 12f, wBox.top + 22f, wTitle
                )
                var wy = wBox.top + 42f
                if (sale.warrantyExpiryMillis > 0L) {
                    val wEnd = ReminderActions.formatShortDate(sale.warrantyExpiryMillis)
                    canvas.drawText(
                        if (isBn) "ওয়ারেন্টি (${sale.warrantyMonths} মাস): $wEnd পর্যন্ত"
                        else "Warranty (${sale.warrantyMonths}m): valid until $wEnd",
                        wBox.left + 12f, wy, wBody
                    )
                    wy += 18f
                }
                if (sale.guaranteeExpiryMillis > 0L) {
                    val gEnd = ReminderActions.formatShortDate(sale.guaranteeExpiryMillis)
                    canvas.drawText(
                        if (isBn) "গ্যারান্টি (${sale.guaranteeMonths} মাস): $gEnd পর্যন্ত"
                        else "Guarantee (${sale.guaranteeMonths}m): valid until $gEnd",
                        wBox.left + 12f, wy, wBody
                    )
                }
            }

            y += 108f

            // Notes
            if (sale.notes.isNotBlank()) {
                drawWrappedText(
                    canvas,
                    "${if (isBn) "নোট" else "Notes"}: ${sale.notes}",
                    MARGIN,
                    y,
                    CONTENT_WIDTH,
                    textPaint(9.5f, COLOR_MUTED, bnFont)
                )
                y += 40f
            }

            // Terms box
            val terms = if (isBn) {
                "শর্তাবলী: ওয়ারেন্টি বা গ্যারান্টি দাবি করার সময় এই মেমো/রসিদটি সাথে আনবেন। ফিজিক্যাল ড্যামেজ, পানি বা বৈদ্যুতিক শর্ট-সার্কিটের কারণে ক্ষতিগ্রস্ত পণ্য ওয়ারেন্টির আওতাভুক্ত নয়।"
            } else {
                "Terms: Please bring this memo when claiming warranty or guarantee service. Physical damage, liquid damage, or burn/short-circuit issues are not covered."
            }
            val termRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 54f)
            drawCardBox(canvas, termRect, COLOR_SURFACE, COLOR_BORDER)
            drawWrappedText(
                canvas,
                terms,
                MARGIN + 10f,
                y + 10f,
                CONTENT_WIDTH - 20f,
                textPaint(8.5f, COLOR_MUTED, bnFont)
            )

            // Signature Section near bottom
            drawSignaturesAndFooter(canvas, shop, bnFont, isBn)
        }
    }

    fun printCustomerStatement(
        context: Context,
        shop: Shop,
        customer: Customer,
        sales: List<WarrantySale>,
        ledgerEntries: List<LedgerEntry>,
        isBn: Boolean,
    ): Boolean {
        val docName = "EnamulTelecom_Statement_${customer.name.safeFilePart()}"
        return startPdfPrint(context, docName) { canvas, logo, bnFont ->
            drawHeader(
                canvas = canvas,
                logo = logo,
                bnFont = bnFont,
                shop = shop,
                title = if (isBn) "কাস্টমার হিসাব বিবরণী" else "CUSTOMER LEDGER STATEMENT",
                subtitle = if (isBn) "প্রিন্ট তারিখ: ${ReminderActions.formatShortDate(System.currentTimeMillis())}"
                else "Printed: ${ReminderActions.formatShortDate(System.currentTimeMillis())}",
            )

            var y = 148f
            val infoRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 72f)
            drawCardBox(canvas, infoRect, COLOR_SURFACE, COLOR_BORDER)

            val labelPaint = textPaint(9f, COLOR_MUTED, bnFont)
            val valPaint = textPaint(11.5f, COLOR_TEXT, bnFont, bold = true)
            canvas.drawText(if (isBn) "কাস্টমার" else "Customer", MARGIN + 12f, y + 20f, labelPaint)
            drawEllipsized(canvas, customer.name, MARGIN + 12f, y + 38f, 250f, valPaint)
            canvas.drawText(
                "${customer.phone}${if (customer.address.isNotBlank()) " • ${customer.address}" else ""}",
                MARGIN + 12f, y + 56f, labelPaint
            )

            val rightX = PAGE_WIDTH - MARGIN - 12f
            val duePaint = textPaint(13f, if (customer.dueAmount > 0) COLOR_RED else COLOR_EMERALD, bnFont, bold = true)
                .apply { textAlign = Paint.Align.RIGHT }
            val rLabel = textPaint(9f, COLOR_MUTED, bnFont).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(if (isBn) "বর্তমান বাকি (Due)" else "Current Due (Baki)", rightX, y + 20f, rLabel)
            canvas.drawText(formatCurrency(customer.dueAmount, shop.currencySymbol), rightX, y + 40f, duePaint)
            canvas.drawText(
                "${if (isBn) "মোট ক্রয়" else "Total Bought"}: ${formatCurrency(customer.totalPurchased, shop.currencySymbol)}",
                rightX, y + 58f, rLabel
            )

            y += 90f

            // Warranty Purchases section
            val secPaint = textPaint(10.5f, COLOR_NAVY, bnFont, bold = true)
            canvas.drawText(
                if (isBn) "ওয়ারেন্টি ও ক্রয় তালিকা (${sales.size})" else "Warranty & Purchase Items (${sales.size})",
                MARGIN, y, secPaint
            )
            y += 10f

            val rowText = textPaint(9f, COLOR_TEXT, bnFont)
            val rowMuted = textPaint(8.5f, COLOR_MUTED, bnFont)
            if (sales.isEmpty()) {
                canvas.drawText(if (isBn) "কোনো ওয়ারেন্টি রেকর্ড নেই।" else "No warranty sales recorded.", MARGIN, y + 16f, rowMuted)
                y += 30f
            } else {
                sales.take(10).forEach { s ->
                    val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 28f)
                    drawCardBox(canvas, rect, Color.WHITE, COLOR_BORDER)
                    drawEllipsized(canvas, s.productName, MARGIN + 8f, y + 18f, 220f, rowText)
                    val endMillis = s.primaryExpiryMillis()
                    val expiryTxt = if (endMillis > 0) ReminderActions.formatShortDate(endMillis) else "-"
                    canvas.drawText("${if (isBn) "শেষ" else "Ends"}: $expiryTxt", MARGIN + 240f, y + 18f, rowMuted)
                    val amtPaint = textPaint(9f, COLOR_TEXT, bnFont, bold = true).apply { textAlign = Paint.Align.RIGHT }
                    canvas.drawText(formatCurrency(s.totalAmount, shop.currencySymbol), PAGE_WIDTH - MARGIN - 8f, y + 18f, amtPaint)
                    y += 31f
                }
            }

            y += 16f
            canvas.drawText(
                if (isBn) "সাম্প্রতিক লেনদেন (${ledgerEntries.size})" else "Recent Ledger Entries (${ledgerEntries.size})",
                MARGIN, y, secPaint
            )
            y += 10f

            if (ledgerEntries.isEmpty()) {
                canvas.drawText(if (isBn) "কোনো লেনদেন নেই।" else "No ledger transactions yet.", MARGIN, y + 16f, rowMuted)
            } else {
                ledgerEntries.take(10).forEach { entry ->
                    if (y > PAGE_HEIGHT - 140f) return@forEach
                    val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f)
                    drawCardBox(canvas, rect, Color.WHITE, COLOR_BORDER)
                    val type = LedgerEntryType.fromRaw(entry.entryType)
                    val label = when (type) {
                        LedgerEntryType.PAYMENT -> if (isBn) "টাকা জমা" else "Payment Received"
                        LedgerEntryType.DUE_ADDED -> if (isBn) "বাকি যুক্ত" else "Due Added"
                        LedgerEntryType.SALE -> if (isBn) "পণ্য বিক্রয়" else "Product Sale"
                    }
                    canvas.drawText("$label${if (entry.note.isNotBlank()) " — ${entry.note}" else ""}", MARGIN + 8f, y + 16f, rowText)
                    val amtColor = when (type) {
                        LedgerEntryType.PAYMENT -> COLOR_EMERALD
                        LedgerEntryType.DUE_ADDED -> COLOR_RED
                        LedgerEntryType.SALE -> COLOR_TEXT
                    }
                    val amtPaint = textPaint(9f, amtColor, bnFont, bold = true).apply { textAlign = Paint.Align.RIGHT }
                    canvas.drawText(formatCurrency(entry.amount, shop.currencySymbol), PAGE_WIDTH - MARGIN - 8f, y + 16f, amtPaint)
                    y += 27f
                }
            }

            drawSignaturesAndFooter(canvas, shop, bnFont, isBn)
        }
    }

    fun printShopReport(
        context: Context,
        shop: Shop,
        products: List<Product>,
        customers: List<Customer>,
        sales: List<WarrantySale>,
        stats: ShopSummaryStats,
        isBn: Boolean,
    ): Boolean {
        val docName = "EnamulTelecom_Report_${ReminderActions.formatShortDate(System.currentTimeMillis()).safeFilePart()}"
        return startPdfPrint(context, docName) { canvas, logo, bnFont ->
            drawHeader(
                canvas = canvas,
                logo = logo,
                bnFont = bnFont,
                shop = shop,
                title = if (isBn) "দোকানের সারসংক্ষেপ ও প্রিন্টার টেস্ট" else "SHOP SUMMARY & TEST PRINT",
                subtitle = if (isBn) "তারিখ: ${ReminderActions.formatShortDate(System.currentTimeMillis())}"
                else "Date: ${ReminderActions.formatShortDate(System.currentTimeMillis())}",
            )

            var y = 148f
            val cardW = (CONTENT_WIDTH - 16f) / 3f
            val metrics = listOf(
                Triple(
                    if (isBn) "মোট বাকি (পাওনা)" else "Total Due (Baki)",
                    formatCurrency(stats.totalCustomerDue, shop.currencySymbol),
                    COLOR_RED
                ),
                Triple(
                    if (isBn) "মোট স্টক মূল্য" else "Total Stock Value",
                    formatCurrency(stats.totalStockValue, shop.currencySymbol),
                    COLOR_EMERALD
                ),
                Triple(
                    if (isBn) "সক্রিয় ওয়ারেন্টি" else "Active Warranties",
                    "${stats.activeWarrantyCount} (${stats.expiringSoonCount} ${if (isBn) "শেষ হচ্ছে" else "soon"})",
                    COLOR_NAVY
                ),
            )
            metrics.forEachIndexed { idx, (label, value, color) ->
                val left = MARGIN + idx * (cardW + 8f)
                val rect = RectF(left, y, left + cardW, y + 60f)
                drawCardBox(canvas, rect, COLOR_SURFACE, COLOR_BORDER)
                canvas.drawText(label, left + 10f, y + 22f, textPaint(8.5f, COLOR_MUTED, bnFont))
                canvas.drawText(value, left + 10f, y + 44f, textPaint(12f, color, bnFont, bold = true))
            }

            y += 80f
            val secPaint = textPaint(10.5f, COLOR_NAVY, bnFont, bold = true)
            val rowText = textPaint(9f, COLOR_TEXT, bnFont)
            val rowMuted = textPaint(8.5f, COLOR_MUTED, bnFont)

            // Expiring / Expired Warranties
            val alerts = sales.filter {
                val u = it.urgency()
                u == WarrantyUrgency.EXPIRING_SOON || u == WarrantyUrgency.EXPIRED
            }.take(8)

            canvas.drawText(
                if (isBn) "জরুরি ওয়ারেন্টি অ্যালার্ট (${alerts.size})" else "Urgent Warranty Alerts (${alerts.size})",
                MARGIN, y, secPaint
            )
            y += 10f
            if (alerts.isEmpty()) {
                canvas.drawText(
                    if (isBn) "বর্তমানে কোনো জরুরি ওয়ারেন্টি অ্যালার্ট নেই।" else "No expiring or expired warranties right now.",
                    MARGIN, y + 16f, rowMuted
                )
                y += 30f
            } else {
                alerts.forEach { s ->
                    val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f)
                    drawCardBox(canvas, rect, Color.WHITE, COLOR_BORDER)
                    drawEllipsized(canvas, "${s.customerName} (${s.customerPhone}) — ${s.productName}", MARGIN + 8f, y + 16f, 390f, rowText)
                    val endTxt = s.primaryExpiryMillis().let { if (it > 0) ReminderActions.formatShortDate(it) else "-" }
                    val rPaint = textPaint(8.5f, COLOR_RED, bnFont, bold = true).apply { textAlign = Paint.Align.RIGHT }
                    canvas.drawText(endTxt, PAGE_WIDTH - MARGIN - 8f, y + 16f, rPaint)
                    y += 27f
                }
            }

            y += 16f
            // Due Customers
            val dueCustomers = customers.filter { it.dueAmount > 0.0 }.sortedByDescending { it.dueAmount }.take(8)
            canvas.drawText(
                if (isBn) "বাকি কাস্টমার তালিকা (${dueCustomers.size})" else "Customers With Due (${dueCustomers.size})",
                MARGIN, y, secPaint
            )
            y += 10f
            if (dueCustomers.isEmpty()) {
                canvas.drawText(if (isBn) "কোনো বাকি কাস্টমার নেই।" else "No customers have pending due.", MARGIN, y + 16f, rowMuted)
                y += 30f
            } else {
                dueCustomers.forEach { c ->
                    if (y > PAGE_HEIGHT - 140f) return@forEach
                    val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f)
                    drawCardBox(canvas, rect, Color.WHITE, COLOR_BORDER)
                    drawEllipsized(canvas, "${c.name} • ${c.phone}", MARGIN + 8f, y + 16f, 360f, rowText)
                    val rPaint = textPaint(9f, COLOR_RED, bnFont, bold = true).apply { textAlign = Paint.Align.RIGHT }
                    canvas.drawText(formatCurrency(c.dueAmount, shop.currencySymbol), PAGE_WIDTH - MARGIN - 8f, y + 16f, rPaint)
                    y += 27f
                }
            }

            y += 16f
            // Top Products
            canvas.drawText(
                if (isBn) "মোট পণ্য: ${products.size} টি" else "Total Inventory Products: ${products.size}",
                MARGIN, y, secPaint
            )

            drawSignaturesAndFooter(canvas, shop, bnFont, isBn)
        }
    }

    fun printRepairJobSlip(
        context: Context,
        shop: Shop,
        job: RepairJob,
        isBn: Boolean,
    ): Boolean {
        val docName = "EnamulTelecom_Job_${job.jobNumber.safeFilePart()}"
        return startPdfPrint(context, docName) { canvas, logo, bnFont ->
            drawHeader(
                canvas = canvas,
                logo = logo,
                bnFont = bnFont,
                shop = shop,
                title = if (isBn) "মোবাইল সার্ভিসিং রিসিভ টোকেন" else "REPAIR JOB RECEIVE TOKEN",
                subtitle = "${if (isBn) "টোকেন" else "Token"}: #${job.jobNumber}  •  ${ReminderActions.formatShortDate(job.receivedAtMillis)}",
            )

            var y = 148f
            val infoRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 72f)
            drawCardBox(canvas, infoRect, COLOR_SURFACE, COLOR_BORDER)

            val labelPaint = textPaint(9f, COLOR_MUTED, bnFont)
            val valPaint = textPaint(11.5f, COLOR_TEXT, bnFont, bold = true)

            canvas.drawText(if (isBn) "কাস্টমারের নাম" else "Customer Name", MARGIN + 12f, y + 20f, labelPaint)
            drawEllipsized(canvas, job.customerName, MARGIN + 12f, y + 38f, 240f, valPaint)
            canvas.drawText("${if (isBn) "ফোন" else "Phone"}: ${job.customerPhone}", MARGIN + 12f, y + 56f, labelPaint)

            val rightX = PAGE_WIDTH / 2f + 16f
            canvas.drawText(if (isBn) "জব নম্বর / স্ট্যাটাস" else "Job No / Status", rightX, y + 20f, labelPaint)
            canvas.drawText("#${job.jobNumber}  •  ${job.jobStatus().label(isBn)}", rightX, y + 38f, valPaint)
            val deliveryStr = if (job.deliveryDateMillis > 0L) ReminderActions.formatShortDate(job.deliveryDateMillis) else "-"
            canvas.drawText(
                "${if (isBn) "ডেলিভারি তারিখ" else "Est. Delivery"}: $deliveryStr",
                rightX, y + 56f, labelPaint
            )

            y += 90f

            // Device Details Card
            val headerRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f)
            val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY }
            canvas.drawRoundRect(headerRect, 5f, 5f, headerFill)
            val thPaint = textPaint(9.5f, Color.WHITE, bnFont, bold = true)
            canvas.drawText(if (isBn) "ডিভাইস ও সমস্যার বিবরণ" else "Device & Problem Details", MARGIN + 12f, y + 17f, thPaint)
            y += 26f

            val devRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 122f)
            drawCardBox(canvas, devRect, Color.WHITE, COLOR_BORDER)

            val fieldX = MARGIN + 12f
            val fieldValX = MARGIN + 150f
            val fieldPaint = textPaint(9.5f, COLOR_MUTED, bnFont, bold = true)
            val fvPaint = textPaint(10f, COLOR_TEXT, bnFont)
            var fy = y + 22f

            fun drawDetailRow(label: String, value: String) {
                canvas.drawText(label, fieldX, fy, fieldPaint)
                drawEllipsized(canvas, value.ifBlank { "—" }, fieldValX, fy, CONTENT_WIDTH - 165f, fvPaint)
                fy += 20f
            }

            drawDetailRow(if (isBn) "মোবাইল মডেল:" else "Device Model:", job.deviceModel)
            drawDetailRow(if (isBn) "IMEI / সিরিয়াল:" else "IMEI / Serial:", job.imei)
            drawDetailRow(if (isBn) "সমস্যার ধরন:" else "Problem Type:", job.problemType)
            drawDetailRow(
                if (isBn) "সাথে নেওয়া জিনিস:" else "Accessories:",
                job.accessoriesReceived.ifBlank { if (isBn) "শুধু ফোন" else "Phone only" }
            )
            drawDetailRow(
                if (isBn) "টেকনিশিয়ান:" else "Technician:",
                job.technicianName
            )
            y += 132f

            // Problem Description
            if (job.problemDesc.isNotBlank() || job.notes.isNotBlank()) {
                val noteText = buildString {
                    if (job.problemDesc.isNotBlank()) append("${if (isBn) "সমস্যার বিবরণ" else "Issue"}: ${job.problemDesc}")
                    if (job.problemDesc.isNotBlank() && job.notes.isNotBlank()) append("\n")
                    if (job.notes.isNotBlank()) append("${if (isBn) "নোট" else "Note"}: ${job.notes}")
                }
                val noteRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 60f)
                drawCardBox(canvas, noteRect, COLOR_SURFACE, COLOR_BORDER)
                drawWrappedText(canvas, noteText, MARGIN + 12f, y + 10f, CONTENT_WIDTH - 24f, textPaint(9.5f, COLOR_TEXT, bnFont))
                y += 74f
            }

            // Lock note (left) & Cost Summary (right)
            if (job.lockInfo.isNotBlank()) {
                val lockRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN - 236f, y + 84f)
                drawCardBox(canvas, lockRect, 0xFFF2F6FA.toInt(), COLOR_BORDER)
                if (PatternLockUtils.isPatternLock(job.lockInfo)) {
                    val dots = PatternLockUtils.parsePatternDots(job.lockInfo)
                    canvas.drawText(
                        if (isBn) "প্যাটার্ন লক" else "PATTERN LOCK",
                        lockRect.left + 12f,
                        lockRect.top + 20f,
                        textPaint(8.8f, COLOR_NAVY, bnFont, bold = true)
                    )
                    if (dots.isNotEmpty()) {
                        drawEllipsized(
                            canvas,
                            PatternLockUtils.formatPatternReadable(dots),
                            lockRect.left + 12f,
                            lockRect.top + 38f,
                            lockRect.width() - 92f,
                            textPaint(9f, COLOR_TEXT, bnFont, bold = true)
                        )
                        // Visual 3x3 mini pattern grid on right side of lock box
                        val gridSize = 54f
                        val gridLeft = lockRect.right - gridSize - 16f
                        val gridTop = lockRect.top + 16f
                        fun dotPt(idx1: Int): Pair<Float, Float> {
                            val z = idx1 - 1
                            val cx = gridLeft + (z % 3) * (gridSize / 2f)
                            val cy = gridTop + (z / 3) * (gridSize / 2f)
                            return cx to cy
                        }
                        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = COLOR_EMERALD
                            strokeWidth = 2.6f
                            strokeCap = Paint.Cap.ROUND
                        }
                        for (i in 0 until dots.size - 1) {
                            val (x1, y1) = dotPt(dots[i])
                            val (x2, y2) = dotPt(dots[i + 1])
                            canvas.drawLine(x1, y1, x2, y2, lineP)
                        }
                        val dotActive = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_EMERALD }
                        val dotStart = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_RED }
                        val dotIdle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB0BEC5.toInt() }
                        for (i in 1..9) {
                            val (cx, cy) = dotPt(i)
                            val order = dots.indexOf(i)
                            when {
                                order == 0 -> canvas.drawCircle(cx, cy, 4.8f, dotStart)
                                order > 0 -> canvas.drawCircle(cx, cy, 3.8f, dotActive)
                                else -> canvas.drawCircle(cx, cy, 2.4f, dotIdle)
                            }
                        }
                    }
                    canvas.drawText(
                        if (isBn) "(লাল = শুরু)" else "(Red = Start)",
                        lockRect.left + 12f,
                        lockRect.top + 56f,
                        textPaint(7.5f, COLOR_RED, bnFont)
                    )
                } else {
                    canvas.drawText(if (isBn) "লক / পাসওয়ার্ড নোট" else "LOCK / PASSCODE NOTE", lockRect.left + 12f, lockRect.top + 22f, textPaint(9f, COLOR_NAVY, bnFont, bold = true))
                    canvas.drawText(job.lockInfo, lockRect.left + 12f, lockRect.top + 48f, textPaint(11f, COLOR_TEXT, bnFont, bold = true))
                }
            }

            val totalsRect = RectF(PAGE_WIDTH - MARGIN - 220f, y, PAGE_WIDTH - MARGIN, y + 84f)
            drawCardBox(canvas, totalsRect, COLOR_SURFACE, COLOR_BORDER)
            val txLabel = totalsRect.left + 12f
            val txVal = totalsRect.right - 12f
            val rLabelPaint = textPaint(10f, COLOR_MUTED, bnFont)
            val rValPaint = textPaint(11f, COLOR_TEXT, bnFont, bold = true).apply { textAlign = Paint.Align.RIGHT }

            canvas.drawText(if (isBn) "আনুমানিক চার্জ:" else "Estimated Charge:", txLabel, y + 24f, rLabelPaint)
            canvas.drawText(formatCurrency(job.estimatedCost, shop.currencySymbol), txVal, y + 24f, rValPaint)

            canvas.drawText(if (isBn) "অগ্রিম জমা:" else "Advance Paid:", txLabel, y + 46f, rLabelPaint)
            rValPaint.color = COLOR_EMERALD
            canvas.drawText(formatCurrency(job.advancePaid, shop.currencySymbol), txVal, y + 46f, rValPaint)

            val duePaint = textPaint(11.5f, if (job.dueAmount > 0) COLOR_RED else COLOR_EMERALD, bnFont, bold = true)
                .apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(if (isBn) "বাকি (Due):" else "Balance Due:", txLabel, y + 70f, rLabelPaint)
            canvas.drawText(formatCurrency(job.dueAmount, shop.currencySymbol), txVal, y + 70f, duePaint)

            y += 104f

            // Risk Disclaimer & Customer Consent box with dedicated signature line directly below text
            val riskTitle = if (isBn) {
                "⚠ গুরুত্বপূর্ণ সতর্কবার্তা ও ঝুঁকি সম্মতিপত্র"
            } else {
                "⚠ IMPORTANT RISK DISCLAIMER & CONSENT"
            }
            val riskBody = if (isBn) {
                "মোবাইল সার্ভিসিং বা মেরামতের কাজের সময় ডিভাইসের অভ্যন্তরীণ ত্রুটি, পূর্ববর্তী ড্যামেজ, পানি লাগা বা মাদারবোর্ড/IC সমস্যার কারণে ফোনটি সম্পূর্ণ ডেড (Dead) হয়ে যেতে পারে অথবা পুনরায় চালু নাও হতে পারে। এই ঝুঁকি সম্পর্কে জেনে ও বুঝে আমি নিজ দায়িত্বে সার্ভিসিংয়ের জন্য আমার মোবাইলটি জমা দিলাম। (ফোনের ভেতরের ডেটার ব্যাকআপ নেওয়ার দায়িত্ব কাস্টমারের। ৩০ দিনের মধ্যে ফোন গ্রহণ না করলে দোকান কর্তৃপক্ষ দায়ী থাকবে না।)"
            } else {
                "Due to hidden hardware faults, prior damage, liquid exposure, or motherboard/IC issues, the device may become completely dead or fail to power on during servicing. I understand and accept this risk before submitting my device for repair. (Customers are responsible for data backup. Unclaimed devices after 30 days are not the shop's responsibility.)"
            }
            val riskBoxH = 132f
            val termRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + riskBoxH)
            drawCardBox(canvas, termRect, 0xFFFFF8EC.toInt(), 0xFFD9822B.toInt())

            val riskTitlePaint = textPaint(10f, COLOR_RED, bnFont, bold = true)
            canvas.drawText(riskTitle, MARGIN + 12f, y + 20f, riskTitlePaint)

            drawWrappedText(
                canvas = canvas,
                text = riskBody,
                x = MARGIN + 12f,
                y = y + 27f,
                width = CONTENT_WIDTH - 24f,
                paint = textPaint(8.8f, COLOR_TEXT, bnFont),
            )

            // Customer consent signature line directly underneath the risk disclaimer text
            val consentLineY = y + riskBoxH - 22f
            val consentSigLinePaint = Paint().apply {
                color = COLOR_NAVY
                strokeWidth = 0.9f
            }
            val consentLabel = if (isBn) {
                "উপরোক্ত ঝুঁকি মেনে সম্মতি স্বাক্ষর (কাস্টমার):"
            } else {
                "I accept the above risk — Customer Signature:"
            }
            val consentLabelPaint = textPaint(9f, COLOR_NAVY, bnFont, bold = true)
            val labelWidth = consentLabelPaint.measureText(consentLabel)
            canvas.drawText(consentLabel, MARGIN + 12f, consentLineY, consentLabelPaint)
            val lineStart = MARGIN + 18f + labelWidth
            val lineEnd = PAGE_WIDTH - MARGIN - 14f
            if (lineEnd > lineStart + 40f) {
                canvas.drawLine(lineStart, consentLineY + 2f, lineEnd, consentLineY + 2f, consentSigLinePaint)
            }

            drawSignaturesAndFooter(canvas, shop, bnFont, isBn)
        }
    }

    private fun startPdfPrint(
        context: Context,
        jobName: String,
        drawPage: (Canvas, Bitmap?, Typeface?) -> Unit,
    ): Boolean {
        val activity = context.findActivity() ?: return false
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val logo = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_enamul_telecom_logo)
        }.getOrNull()
        val bnFont = runCatching {
            ResourcesCompat.getFont(context, R.font.hind_siliguri)
        }.getOrNull()

        val adapter = object : PrintDocumentAdapter() {
            private var useA5: Boolean = true

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val mediaId = newAttributes?.mediaSize?.id
                useA5 = mediaId == null || mediaId == PrintAttributes.MediaSize.ISO_A5.id
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?,
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Output file unavailable")
                    return
                }
                val targetW = if (useA5) 420 else PAGE_WIDTH   // A5 = 148x210 mm (half of A4)
                val targetH = if (useA5) 595 else PAGE_HEIGHT
                val pdf = PdfDocument()
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(targetW, targetH, 1).create()
                    val page = pdf.startPage(pageInfo)
                    if (useA5) {
                        val scale = minOf(targetW.toFloat() / PAGE_WIDTH, targetH.toFloat() / PAGE_HEIGHT)
                        val offsetX = (targetW - PAGE_WIDTH * scale) / 2f
                        page.canvas.save()
                        page.canvas.translate(offsetX, 0f)
                        page.canvas.scale(scale, scale)
                        drawPage(page.canvas, logo, bnFont)
                        page.canvas.restore()
                    } else {
                        drawPage(page.canvas, logo, bnFont)
                    }
                    pdf.finishPage(page)

                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onWriteCancelled()
                        return
                    }

                    FileOutputStream(destination.fileDescriptor).use { out ->
                        pdf.writeTo(out)
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: IOException) {
                    callback?.onWriteFailed(e.message ?: "Print write error")
                } finally {
                    pdf.close()
                }
            }
        }

        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A5)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()

        return try {
            printManager.print(jobName, adapter, attrs)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun drawHeader(
        canvas: Canvas,
        logo: Bitmap?,
        bnFont: Typeface?,
        shop: Shop,
        title: String,
        subtitle: String,
    ) {
        // Top accent bar
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_EMERALD }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 10f, accentPaint)

        var textLeft = MARGIN
        if (logo != null) {
            val dest = RectF(MARGIN, 28f, MARGIN + 68f, 96f)
            canvas.drawBitmap(logo, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            textLeft = MARGIN + 80f
        }

        canvas.drawText(
            shop.name.ifBlank { "Enamul Telecom" },
            textLeft,
            52f,
            textPaint(20f, COLOR_NAVY, bnFont, bold = true)
        )
        val rawPhone = shop.phone.trim()
        val phoneText = when {
            rawPhone.isBlank() -> DEFAULT_SHOP_PHONES
            rawPhone.contains("01758232475") && !rawPhone.contains("01316045167") -> "$rawPhone, 01316045167"
            rawPhone.contains("01316045167") && !rawPhone.contains("01758232475") -> "01758232475, $rawPhone"
            else -> rawPhone
        }
        canvas.drawText(
            "Phone: $phoneText",
            textLeft,
            68f,
            textPaint(9.5f, COLOR_TEXT, bnFont, bold = true)
        )
        if (shop.address.isNotBlank()) {
            canvas.drawText(shop.address, textLeft, 82f, textPaint(9f, COLOR_MUTED, bnFont))
        } else if (shop.ownerEmail.isNotBlank()) {
            canvas.drawText(shop.ownerEmail, textLeft, 82f, textPaint(8.5f, COLOR_MUTED, bnFont))
        }

        // Right-aligned title badge
        val rTitle = textPaint(11.5f, COLOR_EMERALD, bnFont, bold = true).apply { textAlign = Paint.Align.RIGHT }
        val rSub = textPaint(9f, COLOR_MUTED, bnFont).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(title, PAGE_WIDTH - MARGIN, 120f, rTitle)
        canvas.drawText(subtitle, PAGE_WIDTH - MARGIN, 134f, rSub)

        // Divider line
        val divPaint = Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 1.2f
        }
        canvas.drawLine(MARGIN, 102f, PAGE_WIDTH - MARGIN, 102f, divPaint)
    }

    private fun drawSignaturesAndFooter(canvas: Canvas, shop: Shop, bnFont: Typeface?, isBn: Boolean) {
        val sigY = PAGE_HEIGHT - 86f
        val linePaint = Paint().apply {
            color = COLOR_MUTED
            strokeWidth = 0.8f
        }
        val sigPaint = textPaint(9f, COLOR_MUTED, bnFont).apply { textAlign = Paint.Align.CENTER }

        canvas.drawLine(MARGIN + 10f, sigY, MARGIN + 150f, sigY, linePaint)
        canvas.drawText(if (isBn) "কাস্টমারের স্বাক্ষর" else "Customer Signature", MARGIN + 80f, sigY + 14f, sigPaint)

        canvas.drawLine(PAGE_WIDTH - MARGIN - 150f, sigY, PAGE_WIDTH - MARGIN - 10f, sigY, linePaint)
        canvas.drawText(if (isBn) "অনুমোদিত স্বাক্ষর" else "Authorized Signature", PAGE_WIDTH - MARGIN - 80f, sigY + 14f, sigPaint)

        val footerPaint = textPaint(8.5f, COLOR_MUTED, bnFont).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(
            if (isBn) "${shop.name} — আমাদের সাথে থাকার জন্য ধন্যবাদ!" else "${shop.name} — Thank you for your business!",
            PAGE_WIDTH / 2f,
            PAGE_HEIGHT - 38f,
            footerPaint
        )
    }

    private fun drawCardBox(canvas: Canvas, rect: RectF, fillColor: Int, strokeColor: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        canvas.drawRoundRect(rect, 6f, 6f, fill)
        canvas.drawRoundRect(rect, 6f, 6f, stroke)
    }

    private fun drawEllipsized(canvas: Canvas, text: String, x: Float, y: Float, maxWidth: Float, paint: TextPaint) {
        val clipped = if (paint.measureText(text) <= maxWidth) {
            text
        } else {
            var end = text.length
            while (end > 3 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
                end--
            }
            text.substring(0, end) + "…"
        }
        canvas.drawText(clipped, x, y, paint)
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint,
    ) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.1f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun textPaint(size: Float, color: Int, font: Typeface?, bold: Boolean = false): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = size
            this.typeface = when {
                font != null && bold -> Typeface.create(font, Typeface.BOLD)
                font != null -> font
                bold -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                else -> Typeface.DEFAULT
            }
        }
    }

    private fun String.safeFilePart(): String =
        replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "Document" }.take(24)

    private fun Context.findActivity(): Activity? {
        var ctx: Context? = this
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }
}
