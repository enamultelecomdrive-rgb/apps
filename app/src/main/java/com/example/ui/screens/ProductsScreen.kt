package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DefaultProductCategories
import com.example.data.DefaultUnits
import com.example.data.Product
import com.example.data.Shop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.EmeraldOnContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    shop: Shop,
    products: List<Product>,
    onSaveProduct: (
        existingId: String?,
        name: String,
        category: String,
        sku: String,
        buyPrice: Double,
        sellPrice: Double,
        stockQty: Long,
        warrantyMonths: Long,
        guaranteeMonths: Long,
        unit: String,
        notes: String,
    ) -> Unit,
    onDeleteProduct: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showSheet by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }

    val filteredProducts by remember(products, searchQuery, selectedCategory) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            products.filter { p ->
                val matchesCat = selectedCategory == "All" || p.category.equals(selectedCategory, ignoreCase = true)
                val matchesQuery = q.isEmpty() ||
                    p.name.lowercase().contains(q) ||
                    p.sku.lowercase().contains(q) ||
                    p.category.lowercase().contains(q)
                matchesCat && matchesQuery
            }
        }
    }

    if (showSheet) {
        ProductEditorSheet(
            currencySymbol = shop.currencySymbol,
            existing = editingProduct,
            onDismiss = {
                showSheet = false
                editingProduct = null
            },
            onSave = { name, cat, sku, buy, sell, stock, wMonths, gMonths, unit, notes ->
                onSaveProduct(editingProduct?.id, name, cat, sku, buy, sell, stock, wMonths, gMonths, unit, notes)
                showSheet = false
                editingProduct = null
            },
        )
    }

    deletingProduct?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text(if (isBn) "পণ্য মুছে ফেলবেন?" else "Delete Product?") },
            text = {
                Text(
                    if (isBn) "\"${target.name}\" স্টক থেকে মুছে ফেলবেন? আগের ওয়ারেন্টি রেকর্ড নিরাপদ থাকবে।"
                    else "Remove \"${target.name}\" from inventory? Existing warranty sales will stay safe."
                )
            },
            confirmButton = {
                Button(onClick = {
                    onDeleteProduct(target.id)
                    deletingProduct = null
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) { Text(strings.cancel) }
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
                    Text(strings.productsTitle, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${products.size} ${if (isBn) "টি পণ্য" else "items"} • ${strings.stockValue} ${formatCurrency(products.sumOf { it.sellPrice * it.stockQty }, shop.currencySymbol)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = {
                        editingProduct = null
                        showSheet = true
                    },
                    modifier = Modifier.testTag("add_product_button"),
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
                placeholder = { Text(strings.searchProductsHint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("product_search_input"),
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (listOf("All") + DefaultProductCategories).forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(if (cat == "All") strings.allLabel else cat) },
                    )
                }
            }
        }

        if (filteredProducts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Inventory2,
                    title = if (products.isEmpty()) strings.noProductsTitle else if (isBn) "কোনো মিল পাওয়া যায়নি" else "No matching products",
                    subtitle = if (products.isEmpty()) {
                        strings.noProductsSub
                    } else {
                        if (isBn) "অন্য নাম লিখে খুঁজুন বা ক্যাটাগরি পরিবর্তন করুন।" else "Try clearing the search or choosing another category."
                    },
                    actionLabel = strings.addProduct,
                    onAction = {
                        editingProduct = null
                        showSheet = true
                    },
                )
            }
        } else {
            items(filteredProducts, key = { it.id }) { product ->
                ProductCard(
                    product = product,
                    currencySymbol = shop.currencySymbol,
                    onEdit = {
                        editingProduct = product
                        showSheet = true
                    },
                    onDelete = { deletingProduct = product },
                )
            }
        }
    }
}

@Composable
private fun ProductCard(
    product: Product,
    currencySymbol: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    val profit = product.sellPrice - product.buyPrice
    val (stockBg, stockFg, stockText) = when {
        product.stockQty == 0L -> Triple(CoralContainer, CoralOnContainer, strings.outOfStock)
        product.stockQty <= 3L -> Triple(AmberContainer, AmberOnContainer, "${strings.lowStockPrefix}: ${product.stockQty} ${product.unit}")
        else -> Triple(EmeraldLight, EmeraldOnContainer, "${product.stockQty} ${product.unit}")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                append(product.category)
                                if (product.sku.isNotBlank()) append(" • ${product.sku}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit product", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete product",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(label = stockText, containerColor = stockBg, contentColor = stockFg)
                if (product.warrantyMonths > 0L) {
                    StatusPill(
                        label = if (isBn) "${product.warrantyMonths} মাস ওয়ারেন্টি" else "${product.warrantyMonths}m Warranty",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        icon = Icons.Rounded.VerifiedUser,
                    )
                }
                if (product.guaranteeMonths > 0L) {
                    StatusPill(
                        label = if (isBn) "${product.guaranteeMonths} মাস গ্যারান্টি" else "${product.guaranteeMonths}m Guarantee",
                        containerColor = AmberContainer,
                        contentColor = AmberOnContainer,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(strings.buyPriceLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MoneyText(amount = product.buyPrice, symbol = currencySymbol, style = MaterialTheme.typography.bodyMedium)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(strings.sellPriceLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MoneyText(
                        amount = product.sellPrice,
                        symbol = currencySymbol,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(strings.estProfitLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MoneyText(
                        amount = profit.coerceAtLeast(0.0),
                        symbol = currencySymbol,
                        color = if (profit >= 0) EmeraldOnContainer else CoralOnContainer,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorSheet(
    currencySymbol: String,
    existing: Product?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: String,
        sku: String,
        buyPrice: Double,
        sellPrice: Double,
        stockQty: Long,
        warrantyMonths: Long,
        guaranteeMonths: Long,
        unit: String,
        notes: String,
    ) -> Unit,
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: "Mobile") }
    var catExpanded by remember { mutableStateOf(false) }
    var sku by remember { mutableStateOf(existing?.sku.orEmpty()) }
    var buyText by remember { mutableStateOf(existing?.buyPrice?.let { if (it == 0.0) "" else it.toLong().toString() }.orEmpty()) }
    var sellText by remember { mutableStateOf(existing?.sellPrice?.let { if (it == 0.0) "" else it.toLong().toString() }.orEmpty()) }
    var stockText by remember { mutableStateOf(existing?.stockQty?.toString() ?: "1") }
    var unit by remember { mutableStateOf(existing?.unit ?: "pcs") }
    var warrantyText by remember { mutableStateOf(existing?.warrantyMonths?.toString() ?: "12") }
    var guaranteeText by remember { mutableStateOf(existing?.guaranteeMonths?.toString() ?: "0") }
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
                text = if (existing == null) strings.addProduct else strings.editProduct,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text(strings.productNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("product_name_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(
                    expanded = catExpanded,
                    onExpandedChange = { catExpanded = it },
                    modifier = Modifier.weight(1f),
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.categoryLabel) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        DefaultProductCategories.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c) },
                                onClick = { category = c; catExpanded = false },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it },
                    label = { Text(strings.skuLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = buyText,
                    onValueChange = { buyText = it },
                    label = { Text("${strings.buyPriceLabel} ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = sellText,
                    onValueChange = { sellText = it },
                    label = { Text("${strings.sellPriceLabel} ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("product_sell_price_input"),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it.filter(Char::isDigit) },
                    label = { Text(strings.stockQtyLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()).align(Alignment.CenterVertically),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DefaultUnits.forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = warrantyText,
                    onValueChange = { warrantyText = it.filter(Char::isDigit) },
                    label = { Text(strings.warrantyMoLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = guaranteeText,
                    onValueChange = { guaranteeText = it.filter(Char::isDigit) },
                    label = { Text(strings.guaranteeMoLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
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
                        if (name.trim().isEmpty()) {
                            errorMsg = if (isBn) "পণ্যের নাম লিখুন।" else "Please enter a product name."
                        } else {
                            onSave(
                                name,
                                category,
                                sku,
                                buyText.toDoubleOrNull() ?: 0.0,
                                sellText.toDoubleOrNull() ?: 0.0,
                                stockText.toLongOrNull() ?: 0L,
                                warrantyText.toLongOrNull() ?: 0L,
                                guaranteeText.toLongOrNull() ?: 0L,
                                unit,
                                notes,
                            )
                        }
                    },
                    modifier = Modifier.weight(1.4f).testTag("save_product_button"),
                ) {
                    Text(if (existing == null) strings.saveProduct else strings.updateProduct)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
