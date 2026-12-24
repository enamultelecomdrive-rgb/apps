package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.LedgerEntry
import com.example.data.LedgerEntryType
import com.example.data.Shop
import com.example.data.WarrantySale
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.components.WarrantyStatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.SmsBlue
import com.example.ui.theme.SmsContainer
import com.example.ui.theme.WhatsAppContainer
import com.example.ui.theme.WhatsAppGreen
import com.example.util.PrintHelper
import com.example.util.ReminderActions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    shop: Shop,
    customers: List<Customer>,
    sales: List<WarrantySale>,
    ledger: List<LedgerEntry>,
    onSaveCustomer: (
        existingId: String?,
        name: String,
        phone: String,
        address: String,
        initialDue: Double,
        notes: String,
    ) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onRecordLedger: (Customer, LedgerEntryType, Double, String) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    var searchQuery by remember { mutableStateOf("") }
    var filterOnlyDue by remember { mutableStateOf(false) }

    var showEditor by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var detailCustomerId by remember { mutableStateOf<String?>(null) }
    var deletingCustomer by remember { mutableStateOf<Customer?>(null) }
    var ledgerAction by remember { mutableStateOf<Pair<Customer, LedgerEntryType>?>(null) }

    val detailCustomer = customers.firstOrNull { it.id == detailCustomerId }

    val filteredCustomers by remember(customers, searchQuery, filterOnlyDue) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            customers.filter { c ->
                val matchesDue = !filterOnlyDue || c.dueAmount > 0.0
                val matchesQ = q.isEmpty() ||
                    c.name.lowercase().contains(q) ||
                    c.phone.lowercase().contains(q) ||
                    c.address.lowercase().contains(q)
                matchesDue && matchesQ
            }
        }
    }

    if (showEditor) {
        CustomerEditorSheet(
            currencySymbol = shop.currencySymbol,
            existing = editingCustomer,
            onDismiss = { showEditor = false; editingCustomer = null },
            onSave = { name, phone, address, due, notes ->
                onSaveCustomer(editingCustomer?.id, name, phone, address, due, notes)
                showEditor = false
                editingCustomer = null
            }
        )
    }

    if (detailCustomer != null) {
        val customerSales = sales.filter { it.customerId == detailCustomer.id }
        val customerLedger = ledger.filter { it.customerId == detailCustomer.id }.take(12)
        CustomerDetailSheet(
            shop = shop,
            customer = detailCustomer,
            sales = customerSales,
            ledgerEntries = customerLedger,
            onDismiss = { detailCustomerId = null },
            onEdit = {
                editingCustomer = detailCustomer
                detailCustomerId = null
                showEditor = true
            },
            onDelete = {
                deletingCustomer = detailCustomer
                detailCustomerId = null
            },
            onPaymentReceived = { ledgerAction = detailCustomer to LedgerEntryType.PAYMENT },
            onAddDue = { ledgerAction = detailCustomer to LedgerEntryType.DUE_ADDED },
        )
    }

    ledgerAction?.let { (customer, entryType) ->
        LedgerAmountDialog(
            currencySymbol = shop.currencySymbol,
            customerName = customer.name,
            entryType = entryType,
            onDismiss = { ledgerAction = null },
            onConfirm = { amount, note ->
                onRecordLedger(customer, entryType, amount, note)
                ledgerAction = null
            }
        )
    }

    deletingCustomer?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCustomer = null },
            title = { Text(if (isBn) "কাস্টমার মুছে ফেলবেন?" else "Remove Customer?") },
            text = {
                Text(
                    if (isBn) "\"${target.name}\"-কে তালিকা থেকে মুছে ফেলবেন? আগের ওয়ারেন্টি রেকর্ড নিরাপদ থাকবে।"
                    else "Delete \"${target.name}\" from your customer list? Their past warranty records will remain."
                )
            },
            confirmButton = {
                Button(onClick = {
                    onDeleteCustomer(target.id)
                    deletingCustomer = null
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { deletingCustomer = null }) { Text(strings.cancel) }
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
                    Text(strings.customersTitle, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${customers.size} ${if (isBn) "জন কাস্টমার" else "customers"} • ${strings.dueLabel} ${formatCurrency(customers.sumOf { it.dueAmount }, shop.currencySymbol)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { editingCustomer = null; showEditor = true },
                    modifier = Modifier.testTag("add_customer_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.add)
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchCustomersHint) },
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
                modifier = Modifier.fillMaxWidth().testTag("customer_search_input"),
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !filterOnlyDue,
                    onClick = { filterOnlyDue = false },
                    label = { Text("${strings.allLabel} (${customers.size})") },
                )
                FilterChip(
                    selected = filterOnlyDue,
                    onClick = { filterOnlyDue = true },
                    label = { Text("${strings.withDueLabel} (${customers.count { it.dueAmount > 0.0 }})") },
                )
            }
        }

        if (filteredCustomers.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.PeopleOutline,
                    title = if (customers.isEmpty()) strings.noCustomersTitle else if (isBn) "কোনো মিল পাওয়া যায়নি" else "No matching customers",
                    subtitle = strings.noCustomersSub,
                    actionLabel = strings.addCustomer,
                    onAction = { editingCustomer = null; showEditor = true },
                )
            }
        } else {
            items(filteredCustomers, key = { it.id }) { customer ->
                val countWarranties = sales.count { it.customerId == customer.id }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { detailCustomerId = customer.id },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = customer.name.take(1).uppercase().ifBlank { "C" },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = customer.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(customer.phone)
                                        if (countWarranties > 0) append(" • $countWarranties item(s)")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                if (customer.dueAmount > 0.0) {
                                    StatusPill(
                                        label = "${strings.dueLabel} ${formatCurrency(customer.dueAmount, shop.currencySymbol)}",
                                        containerColor = CoralContainer,
                                        contentColor = CoralOnContainer,
                                    )
                                } else {
                                    StatusPill(
                                        label = strings.paidLabel,
                                        containerColor = EmeraldLight,
                                        contentColor = EmeraldOnContainer,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${strings.totalBoughtLabel}: ${formatCurrency(customer.totalPurchased, shop.currencySymbol)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row {
                                IconButton(onClick = { ReminderActions.openDialer(context, customer.phone) }) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Call customer", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = {
                                    val msg = if (customer.dueAmount > 0.0) {
                                        "Assalamu Alaikum ${customer.name}, ${shop.name} theke janacchi: apnar baki taka ${formatCurrency(customer.dueAmount, shop.currencySymbol)}. Dhonnobad!"
                                    } else {
                                        "Assalamu Alaikum ${customer.name}, ${shop.name} theke shubheccha!"
                                    }
                                    ReminderActions.openWhatsApp(context, customer.phone, msg)
                                }) {
                                    Icon(Icons.Rounded.Chat, contentDescription = "WhatsApp customer", tint = WhatsAppGreen, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = {
                                    val msg = if (customer.dueAmount > 0.0) {
                                        "Assalamu Alaikum ${customer.name}, ${shop.name}: baki ${formatCurrency(customer.dueAmount, shop.currencySymbol)}."
                                    } else {
                                        "Hello ${customer.name}, greetings from ${shop.name}."
                                    }
                                    ReminderActions.openSms(context, customer.phone, msg)
                                }) {
                                    Icon(Icons.Rounded.Sms, contentDescription = "SMS customer", tint = SmsBlue, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerEditorSheet(
    currencySymbol: String,
    existing: Customer?,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, address: String, initialDue: Double, notes: String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var address by remember { mutableStateOf(existing?.address.orEmpty()) }
    var dueText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                text = if (existing == null) strings.addCustomer else strings.editCustomer,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text(strings.customerNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("customer_name_input"),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it; errorMsg = null },
                label = { Text(strings.customerPhoneLabel) },
                placeholder = { Text("017XXXXXXXX") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("customer_phone_input"),
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(if (isBn) "ঠিকানা (ঐচ্ছিক)" else "Address (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (existing == null) {
                OutlinedTextField(
                    value = dueText,
                    onValueChange = { dueText = it },
                    label = { Text("${strings.openingDueLabel} ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(strings.notesLabel) },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            if (errorMsg != null) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(strings.cancel) }
                Button(
                    onClick = {
                        when {
                            name.trim().isEmpty() -> errorMsg = if (isBn) "কাস্টমারের নাম লিখুন।" else "Enter customer name."
                            phone.trim().length < 5 -> errorMsg = if (isBn) "সঠিক ফোন নম্বর লিখুন।" else "Enter a valid phone number."
                            else -> onSave(name, phone, address, dueText.toDoubleOrNull() ?: 0.0, notes)
                        }
                    },
                    modifier = Modifier.weight(1.4f).testTag("save_customer_button"),
                ) {
                    Text(if (existing == null) strings.saveCustomer else strings.save)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerDetailSheet(
    shop: Shop,
    customer: Customer,
    sales: List<WarrantySale>,
    ledgerEntries: List<LedgerEntry>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPaymentReceived: () -> Unit,
    onAddDue: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(customer.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    Text(customer.phone, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (customer.address.isNotBlank()) {
                        Text(customer.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row {
                    IconButton(
                        onClick = {
                            PrintHelper.printCustomerStatement(context, shop, customer, sales, ledgerEntries, isBn)
                        },
                        modifier = Modifier.testTag("customer_print_statement_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Print,
                            contentDescription = if (isBn) "হিসাব প্রিন্ট করুন" else "Print statement",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Edit customer") }
                    IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Delete customer", tint = MaterialTheme.colorScheme.error) }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = if (customer.dueAmount > 0) CoralContainer else EmeraldLight,
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(strings.currentDueLabel, style = MaterialTheme.typography.labelSmall)
                        MoneyText(
                            amount = customer.dueAmount,
                            symbol = shop.currencySymbol,
                            color = if (customer.dueAmount > 0) CoralOnContainer else EmeraldOnContainer,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(strings.totalBoughtLabel, style = MaterialTheme.typography.labelSmall)
                        MoneyText(amount = customer.totalPurchased, symbol = shop.currencySymbol, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onPaymentReceived,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                ) {
                    Text(strings.tkPelamBtn)
                }
                OutlinedButton(
                    onClick = onAddDue,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(strings.bakiDilamBtn)
                }
            }

            if (sales.isNotEmpty()) {
                HorizontalDivider()
                Text("${strings.warrantyItemsTitle} (${sales.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                sales.forEach { sale ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sale.productName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${strings.soldLabel}: ${ReminderActions.formatShortDate(sale.purchaseDateMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            WarrantyStatusPill(sale = sale)
                        }
                    }
                }
            }

            if (ledgerEntries.isNotEmpty()) {
                HorizontalDivider()
                Text(strings.recentLedgerTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                ledgerEntries.forEach { entry ->
                    val type = LedgerEntryType.fromRaw(entry.entryType)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(type.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                            if (entry.note.isNotBlank()) {
                                Text(entry.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        MoneyText(
                            amount = entry.amount,
                            symbol = shop.currencySymbol,
                            color = when (type) {
                                LedgerEntryType.PAYMENT -> WhatsAppGreen
                                LedgerEntryType.DUE_ADDED -> CoralOnContainer
                                LedgerEntryType.SALE -> MaterialTheme.colorScheme.onSurface
                            },
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerAmountDialog(
    currencySymbol: String,
    customerName: String,
    entryType: LedgerEntryType,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, note: String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (entryType == LedgerEntryType.PAYMENT) {
                    "${strings.tkPelamBtn} ($customerName)"
                } else {
                    "${strings.bakiDilamBtn} ($customerName)"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text(if (isBn) "টাকার পরিমাণ ($currencySymbol) *" else "Amount ($currencySymbol) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(strings.notesLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toDoubleOrNull() ?: 0.0
                if (amt <= 0.0) errorMsg = if (isBn) "সঠিক পরিমাণ লিখুন।" else "Enter a valid amount."
                else onConfirm(amt, note)
            }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
