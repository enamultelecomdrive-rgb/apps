package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ReminderChannel
import com.example.data.ReminderLanguage
import com.example.data.Shop
import com.example.data.WarrantySale
import com.example.data.WarrantyUrgency
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.WarrantyStatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberGuarantee
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.SmsBlue
import com.example.ui.theme.SmsContainer
import com.example.ui.theme.WhatsAppContainer
import com.example.ui.theme.WhatsAppGreen
import com.example.util.PrintHelper
import com.example.util.ReminderActions

private enum class WarrantyFilter(val label: String) {
    EXPIRING("Expiring Soon"),
    EXPIRED("Expired"),
    ACTIVE("Active"),
    ALL("All"),
}

@Composable
fun WarrantyScreen(
    shop: Shop,
    sales: List<WarrantySale>,
    selectedLanguage: ReminderLanguage,
    onLanguageChange: (ReminderLanguage) -> Unit,
    onOpenNewSale: () -> Unit,
    onMarkReminded: (String, ReminderChannel) -> Unit,
    onDeleteSale: (String) -> Unit,
    pendingReminderSale: Pair<WarrantySale, ReminderChannel>?,
    onRequestReminder: (WarrantySale, ReminderChannel) -> Unit,
    onClearPendingReminder: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(WarrantyFilter.ALL) }
    var deletingSale by remember { mutableStateOf<WarrantySale?>(null) }

    val now = System.currentTimeMillis()
    val expiringCount = sales.count { it.urgency(now) == WarrantyUrgency.EXPIRING_SOON }
    val expiredCount = sales.count { it.urgency(now) == WarrantyUrgency.EXPIRED }
    val activeCount = sales.count { it.urgency(now) == WarrantyUrgency.ACTIVE }

    val filteredSales by remember(sales, searchQuery, filter) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            sales.filter { s ->
                val matchesFilter = when (filter) {
                    WarrantyFilter.EXPIRING -> s.urgency() == WarrantyUrgency.EXPIRING_SOON
                    WarrantyFilter.EXPIRED -> s.urgency() == WarrantyUrgency.EXPIRED
                    WarrantyFilter.ACTIVE -> s.urgency() == WarrantyUrgency.ACTIVE
                    WarrantyFilter.ALL -> true
                }
                val matchesQ = q.isEmpty() ||
                    s.customerName.lowercase().contains(q) ||
                    s.customerPhone.lowercase().contains(q) ||
                    s.productName.lowercase().contains(q) ||
                    s.serialOrImei.lowercase().contains(q)
                matchesFilter && matchesQ
            }.sortedBy { s ->
                when (s.urgency()) {
                    WarrantyUrgency.EXPIRING_SOON -> 0
                    WarrantyUrgency.EXPIRED -> 1
                    WarrantyUrgency.ACTIVE -> 2
                    WarrantyUrgency.NONE -> 3
                }
            }
        }
    }

    if (pendingReminderSale != null) {
        val (sale, channel) = pendingReminderSale
        ReminderComposeSheet(
            shop = shop,
            sale = sale,
            initialChannel = channel,
            language = selectedLanguage,
            onLanguageChange = onLanguageChange,
            onDismiss = onClearPendingReminder,
            onSend = { finalChannel, message ->
                val launched = when (finalChannel) {
                    ReminderChannel.WHATSAPP -> ReminderActions.openWhatsApp(context, sale.customerPhone, message)
                    ReminderChannel.SMS -> ReminderActions.openSms(context, sale.customerPhone, message)
                    ReminderChannel.CALL -> ReminderActions.openDialer(context, sale.customerPhone)
                }
                if (launched) {
                    onMarkReminded(sale.id, finalChannel)
                }
                onClearPendingReminder()
            }
        )
    }

    deletingSale?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSale = null },
            title = { Text(if (isBn) "ওয়ারেন্টি রেকর্ড মুছবেন?" else "Delete Warranty Record?") },
            text = {
                Text(
                    if (isBn) "${target.productName} (${target.customerName})-এর রেকর্ড মুছে ফেলবেন?"
                    else "Delete the record for ${target.productName} (${target.customerName})?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    onDeleteSale(target.id)
                    deletingSale = null
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { deletingSale = null }) { Text(strings.cancel) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.warrantyTitle, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "$expiringCount ${strings.expiringSoonMsg} • $expiredCount ${strings.expiredMsg}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (expiringCount > 0) AmberGuarantee else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = onOpenNewSale,
                    modifier = Modifier.testTag("warranty_new_sale_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.saleBtn)
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchWarrantyHint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("warranty_search_input"),
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = filter == WarrantyFilter.EXPIRING,
                    onClick = { filter = WarrantyFilter.EXPIRING },
                    label = { Text("${strings.filterExpiring} ($expiringCount)") },
                )
                FilterChip(
                    selected = filter == WarrantyFilter.EXPIRED,
                    onClick = { filter = WarrantyFilter.EXPIRED },
                    label = { Text("${strings.filterExpired} ($expiredCount)") },
                )
                FilterChip(
                    selected = filter == WarrantyFilter.ACTIVE,
                    onClick = { filter = WarrantyFilter.ACTIVE },
                    label = { Text("${strings.filterActive} ($activeCount)") },
                )
                FilterChip(
                    selected = filter == WarrantyFilter.ALL,
                    onClick = { filter = WarrantyFilter.ALL },
                    label = { Text("${strings.allLabel} (${sales.size})") },
                )
            }
        }

        // Message Language Toggle Row
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                Text(
                    strings.messageLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ReminderLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang,
                        onClick = { onLanguageChange(lang) },
                        label = { Text(lang.label) },
                    )
                }
            }
        }

        if (filteredSales.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.VerifiedUser,
                    title = if (sales.isEmpty()) strings.noWarrantyTitle else if (isBn) "এই ফিল্টারে কোনো রেকর্ড নেই" else "No records in this filter",
                    subtitle = strings.noWarrantySub,
                    actionLabel = strings.addSaleWarranty,
                    onAction = onOpenNewSale,
                )
            }
        } else {
            items(filteredSales, key = { it.id }) { sale ->
                WarrantyCard(
                    shop = shop,
                    sale = sale,
                    onWhatsApp = { onRequestReminder(sale, ReminderChannel.WHATSAPP) },
                    onSms = { onRequestReminder(sale, ReminderChannel.SMS) },
                    onCall = {
                        if (ReminderActions.openDialer(context, sale.customerPhone)) {
                            onMarkReminded(sale.id, ReminderChannel.CALL)
                        }
                    },
                    onPrint = {
                        PrintHelper.printWarrantyInvoice(context, shop, sale, isBn)
                    },
                    onDelete = { deletingSale = sale },
                )
            }
        }
    }
}

@Composable
private fun WarrantyCard(
    shop: Shop,
    sale: WarrantySale,
    onWhatsApp: () -> Unit,
    onSms: () -> Unit,
    onCall: () -> Unit,
    onPrint: () -> Unit,
    onDelete: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    val urgency = sale.urgency()
    val borderColor = when (urgency) {
        WarrantyUrgency.EXPIRING_SOON -> AmberGuarantee.copy(alpha = 0.45f)
        WarrantyUrgency.EXPIRED -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = sale.productName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${sale.customerName} • ${sale.customerPhone}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (sale.serialOrImei.isNotBlank()) {
                        Text(
                            text = "S/N / IMEI: ${sale.serialOrImei}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = onPrint,
                        modifier = Modifier.testTag("warranty_print_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Print,
                            contentDescription = if (isBn) "মেমো প্রিন্ট করুন" else "Print memo & warranty",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete warranty record",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                WarrantyStatusPill(sale = sale)
                if (sale.reminderSent) {
                    val ch = ReminderChannel.fromRaw(sale.lastReminderChannel)?.label ?: "Sent"
                    StatusPill(
                        label = "${strings.remindedLabel} ($ch)",
                        containerColor = EmeraldLight,
                        contentColor = EmeraldOnContainer,
                        icon = Icons.Rounded.CheckCircle,
                    )
                }
                if (sale.dueAmount > 0.0) {
                    StatusPill(
                        label = "${strings.dueLabel} ${formatCurrency(sale.dueAmount, shop.currencySymbol)}",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${strings.soldLabel}: ${ReminderActions.formatShortDate(sale.purchaseDateMillis)}  •  ${strings.totalLabel}: ${formatCurrency(sale.totalAmount, shop.currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (sale.warrantyExpiryMillis > 0L) {
                    Text(
                        text = if (isBn) "ওয়ারেন্টি (${sale.warrantyMonths} মাস): শেষ ${ReminderActions.formatShortDate(sale.warrantyExpiryMillis)}"
                        else "Warranty (${sale.warrantyMonths}m): ends ${ReminderActions.formatShortDate(sale.warrantyExpiryMillis)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (sale.guaranteeExpiryMillis > 0L) {
                    Text(
                        text = if (isBn) "গ্যারান্টি (${sale.guaranteeMonths} মাস): শেষ ${ReminderActions.formatShortDate(sale.guaranteeExpiryMillis)}"
                        else "Guarantee (${sale.guaranteeMonths}m): ends ${ReminderActions.formatShortDate(sale.guaranteeExpiryMillis)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = AmberGuarantee,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onWhatsApp,
                    modifier = Modifier.weight(1.2f).height(48.dp).testTag("warranty_whatsapp_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppContainer,
                        contentColor = WhatsAppGreen,
                    ),
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.whatsappLabel, maxLines = 1, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
                Button(
                    onClick = onSms,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("warranty_sms_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SmsContainer,
                        contentColor = SmsBlue,
                    ),
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.smsLabel, maxLines = 1, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
                OutlinedButton(
                    onClick = onCall,
                    modifier = Modifier.weight(0.85f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = strings.callLabel, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.callLabel, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderComposeSheet(
    shop: Shop,
    sale: WarrantySale,
    initialChannel: ReminderChannel,
    language: ReminderLanguage,
    onLanguageChange: (ReminderLanguage) -> Unit,
    onDismiss: () -> Unit,
    onSend: (ReminderChannel, String) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var message by remember(sale.id, language) {
        mutableStateOf(ReminderActions.buildWarrantyMessage(shop.name, sale, language))
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "${strings.sendReminderTitle} (${initialChannel.label})",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "${sale.customerName} (${sale.customerPhone})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                ReminderLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = { onLanguageChange(lang) },
                        label = { Text(lang.label) },
                    )
                }
            }

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text(strings.messagePreviewLabel) },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth().testTag("reminder_message_input"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onSend(ReminderChannel.WHATSAPP, message) },
                    modifier = Modifier.weight(1f).height(50.dp).testTag("send_whatsapp_confirm_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp")
                }
                Button(
                    onClick = { onSend(ReminderChannel.SMS, message) },
                    modifier = Modifier.weight(1f).height(50.dp).testTag("send_sms_confirm_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SmsBlue,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SMS")
                }
            }

            OutlinedButton(
                onClick = { PrintHelper.printWarrantyInvoice(context, shop, sale, isBn) },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("compose_print_memo_button"),
            ) {
                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "মেমো / ওয়ারেন্টি প্রিন্ট (Epson L3250)" else "Print Memo / Warranty (Epson L3250)")
            }
        }
    }
}
