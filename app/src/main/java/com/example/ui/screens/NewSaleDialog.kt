package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Customer
import com.example.data.Product
import com.example.data.Shop
import com.example.data.addMonthsToMillis
import com.example.ui.components.formatCurrency
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.util.ReminderActions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSaleDialog(
    shop: Shop,
    customers: List<Customer>,
    products: List<Product>,
    onDismiss: () -> Unit,
    onQuickAddCustomer: () -> Unit,
    onSaveSale: (
        customer: Customer,
        product: Product?,
        customProductName: String,
        serialOrImei: String,
        quantity: Long,
        unitPrice: Double,
        paidAmount: Double,
        warrantyMonths: Int,
        guaranteeMonths: Int,
        purchaseDateMillis: Long,
        reminderDaysBefore: Long,
        notes: String,
    ) -> Unit,
    onSaveSaleWithNewCustomer: (
        newCustomerName: String,
        newCustomerPhone: String,
        newCustomerAddress: String,
        product: Product?,
        customProductName: String,
        serialOrImei: String,
        quantity: Long,
        unitPrice: Double,
        paidAmount: Double,
        warrantyMonths: Int,
        guaranteeMonths: Int,
        purchaseDateMillis: Long,
        reminderDaysBefore: Long,
        notes: String,
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    var isNewCustomerMode by remember { mutableStateOf(customers.isEmpty()) }
    var selectedCustomer by remember { mutableStateOf(customers.firstOrNull()) }
    var customerExpanded by remember { mutableStateOf(false) }
    var newCustomerName by remember { mutableStateOf("") }
    var newCustomerPhone by remember { mutableStateOf("") }
    var newCustomerAddress by remember { mutableStateOf("") }

    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var showProductPicker by remember { mutableStateOf(false) }
    var productSearchQuery by remember { mutableStateOf("") }
    var customProductName by remember { mutableStateOf("") }

    var serialOrImei by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("1") }
    var unitPriceText by remember { mutableStateOf("") }
    var paidText by remember { mutableStateOf("") }
    var warrantyMonthsText by remember { mutableStateOf("12") }
    var guaranteeMonthsText by remember { mutableStateOf("0") }
    var reminderDays by remember { mutableLongStateOf(shop.defaultReminderDays.coerceIn(1L, 90L)) }
    var purchaseDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val qty = quantityText.toLongOrNull()?.coerceAtLeast(1L) ?: 1L
    val unitPrice = unitPriceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalAmount = qty * unitPrice
    val paidAmount = if (paidText.isBlank()) totalAmount else (paidText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, totalAmount)
    val dueAmount = (totalAmount - paidAmount).coerceAtLeast(0.0)
    val wMonths = warrantyMonthsText.toIntOrNull()?.coerceIn(0, 120) ?: 0
    val gMonths = guaranteeMonthsText.toIntOrNull()?.coerceIn(0, 120) ?: 0

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = purchaseDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { purchaseDateMillis = it }
                        showDatePicker = false
                    }
                ) { Text(if (isBn) "নির্বাচন করুন" else "Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.qaNewSale,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = if (isBn) "স্টক, বাকি ও ওয়ারেন্টি রিমাইন্ডার স্বয়ংক্রিয়ভাবে আপডেট হবে"
                            else "Auto-updates stock, due ledger & expiry reminder",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }

                // Customer selector with inline New Customer entry option
                Text(
                    text = if (isBn) "কাস্টমার তথ্য *" else "Customer *",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (customers.isNotEmpty()) {
                        FilterChip(
                            selected = !isNewCustomerMode,
                            onClick = { isNewCustomerMode = false; errorMsg = null },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (isBn) "আগের কাস্টমার" else "Existing") },
                            modifier = Modifier.testTag("sale_customer_existing_chip"),
                        )
                    }
                    FilterChip(
                        selected = isNewCustomerMode,
                        onClick = { isNewCustomerMode = true; errorMsg = null },
                        leadingIcon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isBn) "+ নতুন কাস্টমার" else "+ New Customer") },
                        modifier = Modifier.testTag("sale_customer_new_chip"),
                    )
                }

                if (isNewCustomerMode || customers.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = newCustomerName,
                                onValueChange = { newCustomerName = it; errorMsg = null },
                                label = { Text(if (isBn) "নতুন কাস্টমারের নাম *" else "New Customer Name *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("sale_new_customer_name_input"),
                            )
                            OutlinedTextField(
                                value = newCustomerPhone,
                                onValueChange = { newCustomerPhone = it; errorMsg = null },
                                label = { Text(if (isBn) "মোবাইল নম্বর *" else "Phone Number *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.fillMaxWidth().testTag("sale_new_customer_phone_input"),
                            )
                            OutlinedTextField(
                                value = newCustomerAddress,
                                onValueChange = { newCustomerAddress = it },
                                label = { Text(if (isBn) "ঠিকানা (ঐচ্ছিক)" else "Address (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = if (isBn) {
                                    "সেভ করলে কাস্টমারটি মূল 'কাস্টমার' তালিকাতেও অটো সেভ হয়ে যাবে।"
                                } else {
                                    "Automatically saved to your Customers list as well."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    ExposedDropdownMenuBox(
                        expanded = customerExpanded,
                        onExpandedChange = { customerExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = selectedCustomer?.let { "${it.name} (${it.phone})" } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(if (isBn) "তালিকা থেকে বেছে নিন" else "Select from saved list") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(
                            expanded = customerExpanded,
                            onDismissRequest = { customerExpanded = false },
                        ) {
                            customers.forEach { customer ->
                                DropdownMenuItem(
                                    text = { Text("${customer.name} • ${customer.phone}") },
                                    onClick = {
                                        selectedCustomer = customer
                                        customerExpanded = false
                                        errorMsg = null
                                    },
                                )
                            }
                        }
                    }
                }

                // Searchable Product picker (browse full list or search by name/category/SKU)
                if (products.isNotEmpty()) {
                    if (showProductPicker) {
                        val filteredProducts = remember(products, productSearchQuery) {
                            val q = productSearchQuery.trim().lowercase()
                            if (q.isEmpty()) products
                            else products.filter { p ->
                                p.name.lowercase().contains(q) ||
                                    p.category.lowercase().contains(q) ||
                                    p.sku.lowercase().contains(q)
                            }
                        }
                        Dialog(
                            onDismissRequest = { showProductPicker = false },
                            properties = DialogProperties(usePlatformDefaultWidth = false),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 28.dp)
                                    .heightIn(max = 560.dp),
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 6.dp,
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = if (isBn) "তালিকা থেকে পণ্য খুঁজুন" else "Select Product",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        )
                                        IconButton(onClick = { showProductPicker = false }) {
                                            Icon(Icons.Rounded.Close, contentDescription = strings.close)
                                        }
                                    }

                                    OutlinedTextField(
                                        value = productSearchQuery,
                                        onValueChange = { productSearchQuery = it },
                                        placeholder = {
                                            Text(
                                                if (isBn) "পণ্যের নাম, ক্যাটাগরি বা SKU লিখুন…"
                                                else "Search by name, category or SKU…"
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                        trailingIcon = {
                                            if (productSearchQuery.isNotEmpty()) {
                                                IconButton(onClick = { productSearchQuery = "" }) {
                                                    Icon(Icons.Rounded.Close, contentDescription = if (isBn) "মুছুন" else "Clear")
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("sale_product_search_input"),
                                    )

                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f, fill = false)
                                            .heightIn(max = 360.dp),
                                    ) {
                                        item {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        selectedProduct = null
                                                        showProductPicker = false
                                                    }
                                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Inventory2,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                Text(
                                                    text = if (isBn) "কাস্টম / নতুন পণ্য (তালিকার বাইরে)" else "Custom / Unlisted Product",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.secondary,
                                                )
                                            }
                                            HorizontalDivider()
                                        }

                                        if (filteredProducts.isEmpty()) {
                                            item {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 24.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = if (isBn) "কোনো পণ্য পাওয়া যায়নি।" else "No matching products found.",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        } else {
                                            items(filteredProducts, key = { it.id }) { prod ->
                                                val stockColor = when {
                                                    prod.stockQty <= 0L -> MaterialTheme.colorScheme.error
                                                    prod.stockQty <= 3L -> MaterialTheme.colorScheme.tertiary
                                                    else -> MaterialTheme.colorScheme.primary
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            selectedProduct = prod
                                                            customProductName = prod.name
                                                            unitPriceText = if (prod.sellPrice % 1.0 == 0.0) {
                                                                prod.sellPrice.toLong().toString()
                                                            } else {
                                                                prod.sellPrice.toString()
                                                            }
                                                            warrantyMonthsText = prod.warrantyMonths.toString()
                                                            guaranteeMonthsText = prod.guaranteeMonths.toString()
                                                            showProductPicker = false
                                                            errorMsg = null
                                                        }
                                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = prod.name,
                                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        )
                                                        Text(
                                                            text = buildString {
                                                                append(prod.category)
                                                                if (prod.sku.isNotBlank()) append(" • ${prod.sku}")
                                                            },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text(
                                                            text = formatCurrency(prod.sellPrice, shop.currencySymbol),
                                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                        )
                                                        Text(
                                                            text = "${if (isBn) "স্টক" else "Stock"}: ${prod.stockQty}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = stockColor,
                                                        )
                                                    }
                                                }
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                productSearchQuery = ""
                                showProductPicker = true
                            }
                            .testTag("sale_product_picker_field"),
                    ) {
                        OutlinedTextField(
                            value = selectedProduct?.let { "${it.name} (${strings.stockQtyLabel}: ${it.stockQty})" }
                                ?: if (isBn) "তালিকা থেকে বেছে নিন বা সার্চ করুন" else "Browse or search inventory",
                            onValueChange = {},
                            readOnly = true,
                            enabled = false,
                            label = { Text(if (isBn) "তালিকা থেকে পণ্য (সার্চসহ)" else "Product from Inventory") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                                disabledBorderColor = MaterialTheme.colorScheme.outline,
                                disabledLeadingIconColor = MaterialTheme.colorScheme.primary,
                                disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (selectedProduct == null) {
                    OutlinedTextField(
                        value = customProductName,
                        onValueChange = {
                            customProductName = it
                            errorMsg = null
                        },
                        label = { Text(strings.productNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sale_product_name_input"),
                    )
                }

                OutlinedTextField(
                    value = serialOrImei,
                    onValueChange = { serialOrImei = it },
                    label = { Text(if (isBn) "সিরিয়াল / IMEI (ঐচ্ছিক)" else "Serial No / IMEI (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "সংখ্যা" else "Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.35f),
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it },
                        label = { Text(if (isBn) "দাম (${shop.currencySymbol})" else "Unit Price (${shop.currencySymbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.65f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { paidText = it },
                        label = { Text(if (isBn) "নগদ জমা" else "Paid Now") },
                        placeholder = { Text("${strings.totalLabel} (${totalAmount.toLong()})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        modifier = Modifier.weight(1f).padding(top = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (dueAmount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = strings.dueLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (dueAmount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = formatCurrency(dueAmount, shop.currencySymbol),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (dueAmount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                // Purchase date button
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${strings.soldLabel}: ${ReminderActions.formatShortDate(purchaseDateMillis)}")
                }

                // Warranty & Guarantee inputs
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = warrantyMonthsText,
                        onValueChange = { warrantyMonthsText = it.filter(Char::isDigit) },
                        label = { Text(strings.warrantyMoLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = guaranteeMonthsText,
                        onValueChange = { guaranteeMonthsText = it.filter(Char::isDigit) },
                        label = { Text(strings.guaranteeMoLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(0, 3, 6, 12, 24, 36).forEach { m ->
                        FilterChip(
                            selected = wMonths == m,
                            onClick = { warrantyMonthsText = m.toString() },
                            label = {
                                Text(
                                    if (m == 0) (if (isBn) "নেই" else "No W")
                                    else (if (isBn) "${m} মাস" else "${m}m W")
                                )
                            },
                        )
                    }
                }

                // Expiry Preview Card
                if (wMonths > 0 || gMonths > 0) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                if (wMonths > 0) {
                                    Text(
                                        text = if (isBn) "ওয়ারেন্টি শেষ: ${ReminderActions.formatShortDate(addMonthsToMillis(purchaseDateMillis, wMonths))}"
                                        else "Warranty ends: ${ReminderActions.formatShortDate(addMonthsToMillis(purchaseDateMillis, wMonths))}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                if (gMonths > 0) {
                                    Text(
                                        text = if (isBn) "গ্যারান্টি শেষ: ${ReminderActions.formatShortDate(addMonthsToMillis(purchaseDateMillis, gMonths))}"
                                        else "Guarantee ends: ${ReminderActions.formatShortDate(addMonthsToMillis(purchaseDateMillis, gMonths))}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                Text(
                                    text = if (isBn) "মেয়াদ শেষের $reminderDays দিন আগে অ্যালার্ট"
                                    else "Alert starts $reminderDays days before expiry",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isBn) "অ্যালার্ট:" else "Alert:",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                    listOf(3L, 7L, 15L, 30L).forEach { d ->
                        FilterChip(
                            selected = reminderDays == d,
                            onClick = { reminderDays = d },
                            label = { Text(if (isBn) "${d}দিন" else "${d}d") },
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notesLabel) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = {
                            val prodName = (selectedProduct?.name ?: customProductName).trim()
                            if (prodName.isEmpty()) {
                                errorMsg = if (isBn) "পণ্যের নাম লিখুন বা নির্বাচন করুন।" else "Please select or enter a product name."
                                return@Button
                            }
                            if (isNewCustomerMode || customers.isEmpty()) {
                                val cleanName = newCustomerName.trim()
                                val cleanPhone = newCustomerPhone.trim()
                                when {
                                    cleanName.isEmpty() -> errorMsg = if (isBn) "নতুন কাস্টমারের নাম লিখুন।" else "Please enter the new customer's name."
                                    cleanPhone.length < 5 -> errorMsg = if (isBn) "সঠিক মোবাইল নম্বর লিখুন (কমপক্ষে ৫ সংখ্যা)।" else "Please enter a valid phone number."
                                    else -> {
                                        onSaveSaleWithNewCustomer(
                                            cleanName,
                                            cleanPhone,
                                            newCustomerAddress.trim(),
                                            selectedProduct,
                                            prodName,
                                            serialOrImei,
                                            qty,
                                            unitPrice,
                                            paidAmount,
                                            wMonths,
                                            gMonths,
                                            purchaseDateMillis,
                                            reminderDays,
                                            notes,
                                        )
                                        onDismiss()
                                    }
                                }
                            } else {
                                val cust = selectedCustomer
                                if (cust == null) {
                                    errorMsg = if (isBn) "একজন কাস্টমার নির্বাচন করুন।" else "Please select or add a customer."
                                } else {
                                    onSaveSale(
                                        cust,
                                        selectedProduct,
                                        prodName,
                                        serialOrImei,
                                        qty,
                                        unitPrice,
                                        paidAmount,
                                        wMonths,
                                        gMonths,
                                        purchaseDateMillis,
                                        reminderDays,
                                        notes,
                                    )
                                    onDismiss()
                                }
                            }
                        },
                        modifier = Modifier.weight(1.4f).testTag("save_sale_button"),
                    ) {
                        Text(strings.save)
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
