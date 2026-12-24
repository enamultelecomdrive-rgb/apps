package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.Shop
import com.example.data.WarrantySale
import com.example.data.WarrantyUrgency
import com.example.ui.components.CloudSyncBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.components.ThemePickerSheet
import com.example.ui.components.WarrantyStatusPill
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LanguageTogglePill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalAppThemeController
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGuarantee
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SmsBlue
import com.example.ui.theme.SmsContainer
import com.example.ui.theme.WhatsAppContainer
import com.example.ui.theme.WhatsAppGreen
import com.example.util.ReminderActions
import com.example.viewmodel.ShopSummaryStats

@Composable
fun DashboardScreen(
    shop: Shop,
    isOwner: Boolean,
    stats: ShopSummaryStats,
    sales: List<WarrantySale>,
    pendingInvitesCount: Int,
    onOpenNewSale: () -> Unit,
    onGoToProducts: () -> Unit,
    onGoToCustomers: () -> Unit,
    onGoToWarranties: () -> Unit,
    onGoToStaff: () -> Unit,
    onSendReminder: (WarrantySale, Boolean) -> Unit, // true = WhatsApp, false = SMS
    activeRepairJobsCount: Int = 0,
    readyRepairJobsCount: Int = 0,
    lowStockPartsCount: Int = 0,
    onOpenServicingHub: () -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    val palette = LocalAppThemeController.current.palette
    var showThemePicker by remember { mutableStateOf(false) }
    var showSonPhotoDialog by remember { mutableStateOf(false) }

    if (showThemePicker) {
        ThemePickerSheet(onDismiss = { showThemePicker = false })
    }

    if (showSonPhotoDialog) {
        Dialog(onDismissRequest = { showSonPhotoDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_owner_son),
                        contentDescription = if (isBn) "আমার ছেলের ছবি" else "My son's photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp)),
                    )
                    Text(
                        text = if (isBn) "আমার ভালোবাসা ও অনুপ্রেরণা" else "My Pride & Inspiration",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(onClick = { showSonPhotoDialog = false }) {
                        Text(if (isBn) "বন্ধ করুন" else "Close")
                    }
                }
            }
        }
    }

    val urgentSales = sales
        .filter {
            val u = it.urgency()
            u == WarrantyUrgency.EXPIRING_SOON || u == WarrantyUrgency.EXPIRED
        }
        .sortedBy { it.daysRemaining() ?: Long.MAX_VALUE }
        .take(5)

    val recentSales = sales.take(5)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shop.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            label = if (isOwner) strings.ownerBadge else strings.staffBadge,
                            containerColor = if (isOwner) EmeraldLight else SmsContainer,
                            contentColor = if (isOwner) EmeraldOnContainer else SmsBlue,
                        )
                        if (shop.staffEmails.isNotEmpty()) {
                            Text(
                                text = "${shop.staffEmails.size} ${strings.staffLinkedSuffix}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = { showThemePicker = true },
                        modifier = Modifier.testTag("dashboard_theme_picker_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = if (isBn) "কালার পরিবর্তন করুন" else "Change app color & theme",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    LanguageTogglePill()
                }
            }
        }

        // Pending invite banner if user also invited to another shop
        if (pendingInvitesCount > 0) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onGoToStaff() },
                    shape = RoundedCornerShape(16.dp),
                    color = SmsContainer,
                    border = BorderStroke(1.dp, SmsBlue.copy(alpha = 0.25f)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = SmsBlue)
                        Text(
                            text = if (isBn) {
                                "আপনার $pendingInvitesCount টি স্টাফ ইনভাইটেশন আছে। জয়েন করতে ট্যাপ করুন।"
                            } else {
                                "You have $pendingInvitesCount shop staff invite(s). Tap to join."
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = SmsBlue,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = SmsBlue, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Deep Emerald Hero Ledger Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = palette.heroStart,
                shadowElevation = 4.dp,
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = listOf(palette.heroStart, palette.heroMid, palette.heroEnd)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.customerDueBaki,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.8f),
                                )
                                Spacer(Modifier.height(4.dp))
                                MoneyText(
                                    amount = stats.totalCustomerDue,
                                    symbol = shop.currencySymbol,
                                    color = Color.White,
                                    style = MaterialTheme.typography.displaySmall,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.16f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.End,
                                ) {
                                    Text(
                                        text = strings.stockValue,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f),
                                    )
                                    Text(
                                        text = "${shop.currencySymbol}${ReminderActions.formatAmountPlain(stats.totalStockValue)}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = Color.White,
                                    )
                                }
                            }
                        }

                        // Compact stats strip inside hero card
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HeroMiniStat(
                                label = strings.statProducts,
                                value = stats.totalProducts.toString(),
                                modifier = Modifier.weight(1f),
                                onClick = onGoToProducts,
                            )
                            HeroMiniStat(
                                label = strings.statCustomers,
                                value = stats.totalCustomers.toString(),
                                modifier = Modifier.weight(1f),
                                onClick = onGoToCustomers,
                            )
                            HeroMiniStat(
                                label = strings.statWarranties,
                                value = stats.activeWarrantyCount.toString(),
                                modifier = Modifier.weight(1f),
                                onClick = onGoToWarranties,
                            )
                        }
                    }
                }
            }
        }

        // Warranty Expiring Alert Strip
        if (stats.expiringSoonCount > 0 || stats.expiredCount > 0) {
            item {
                val hasExpiring = stats.expiringSoonCount > 0
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onGoToWarranties() }
                        .testTag("dashboard_warranty_alert_banner"),
                    shape = RoundedCornerShape(18.dp),
                    color = if (hasExpiring) AmberContainer else CoralContainer,
                    border = BorderStroke(
                        1.dp,
                        (if (hasExpiring) AmberOnContainer else CoralOnContainer).copy(alpha = 0.25f)
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Warranty alert",
                                tint = if (hasExpiring) AmberGuarantee else CoralOnContainer,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    hasExpiring && stats.expiredCount > 0 ->
                                        "${stats.expiringSoonCount} ${strings.expiringSoonMsg} • ${stats.expiredCount} ${strings.expiredMsg}"
                                    hasExpiring ->
                                        "${stats.expiringSoonCount} ${strings.expiringSoonMsg}"
                                    else ->
                                        "${stats.expiredCount} ${strings.expiredMsg}"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (hasExpiring) AmberOnContainer else CoralOnContainer,
                            )
                            Text(
                                text = strings.tapToNotify,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasExpiring) AmberOnContainer else CoralOnContainer,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowForward,
                            contentDescription = "Open alerts",
                            tint = if (hasExpiring) AmberOnContainer else CoralOnContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Quick Actions 2x2 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.quickActions,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(
                        title = strings.qaNewSale,
                        icon = Icons.Rounded.AddShoppingCart,
                        tint = EmeraldPrimary,
                        bg = EmeraldLight,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_new_sale"),
                        onClick = onOpenNewSale,
                    )
                    QuickActionTile(
                        title = strings.qaProducts,
                        icon = Icons.Outlined.Inventory2,
                        tint = SmsBlue,
                        bg = SmsContainer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_products"),
                        onClick = onGoToProducts,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(
                        title = strings.qaCustomers,
                        icon = Icons.Outlined.PersonAdd,
                        tint = AmberGuarantee,
                        bg = AmberContainer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_customers"),
                        onClick = onGoToCustomers,
                    )
                    QuickActionTile(
                        title = strings.qaAlerts,
                        icon = Icons.Outlined.NotificationsActive,
                        tint = CoralOnContainer,
                        bg = CoralContainer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_alerts"),
                        onClick = onGoToWarranties,
                    )
                }
            }
        }

        // Dedicated separate Mobile Servicing Hub entry card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenServicingHub() }
                    .testTag("dashboard_servicing_hub_card"),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = if (isBn) "মোবাইল সার্ভিসিং" else "Mobile Servicing",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isBn) "মোবাইল সার্ভিসিং হাব" else "Mobile Servicing Hub",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = if (isBn) {
                                "জব কার্ড • সিম/সফট • আয়-খরচ • লো-স্টক"
                            } else {
                                "Job Cards • SIM/SW • Profit • Low-Stock"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                        if (activeRepairJobsCount > 0 || readyRepairJobsCount > 0 || lowStockPartsCount > 0) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                if (activeRepairJobsCount > 0) {
                                    StatusPill(
                                        label = if (isBn) "কাজ চলছে: $activeRepairJobsCount" else "Active: $activeRepairJobsCount",
                                        containerColor = SmsContainer,
                                        contentColor = SmsBlue,
                                    )
                                }
                                if (readyRepairJobsCount > 0) {
                                    StatusPill(
                                        label = if (isBn) "রেডি: $readyRepairJobsCount" else "Ready: $readyRepairJobsCount",
                                        containerColor = EmeraldLight,
                                        contentColor = EmeraldOnContainer,
                                    )
                                }
                                if (lowStockPartsCount > 0) {
                                    StatusPill(
                                        label = if (isBn) "লো-স্টক: $lowStockPartsCount" else "Low: $lowStockPartsCount",
                                        containerColor = AmberContainer,
                                        contentColor = AmberOnContainer,
                                    )
                                }
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ArrowForward,
                        contentDescription = if (isBn) "খুলুন" else "Open",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Urgent Reminders needing action
        if (urgentSales.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.remindersNeeded,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = strings.seeAll,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { onGoToWarranties() }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }

            items(urgentSales, key = { "urgent_${it.id}" }) { sale ->
                DashboardReminderCard(
                    sale = sale,
                    onWhatsApp = { onSendReminder(sale, true) },
                    onSms = { onSendReminder(sale, false) },
                )
            }
        }

        // Recent Sales / Empty State
        item {
            Text(
                text = strings.recentWarrantySales,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        }

        if (recentSales.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.ReceiptLong,
                    title = strings.noSalesTitle,
                    subtitle = strings.noSalesSub,
                    actionLabel = strings.recordFirstSale,
                    onAction = onOpenNewSale,
                )
            }
        } else {
            items(recentSales, key = { "recent_${it.id}" }) { sale ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onGoToWarranties() },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sale.productName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${sale.customerName} • ${ReminderActions.formatShortDate(sale.purchaseDateMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MoneyText(
                                amount = sale.totalAmount,
                                symbol = shop.currencySymbol,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            WarrantyStatusPill(sale = sale)
                        }
                    }
                }
            }
        }

        // Special framed photo card featuring the shop owner's son
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showSonPhotoDialog = true }
                    .testTag("dashboard_son_photo_card"),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.surface,
                                )
                            )
                        )
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(palette.heroStart, palette.heroEnd)
                                )
                            )
                            .padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_owner_son),
                            contentDescription = if (isBn) "আমার ছেলের ছবি" else "My son's photo",
                            contentScale = ContentScale.Crop,
                            alignment = BiasAlignment(0f, -0.25f),
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = CoralOnContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (isBn) "আমার ভালোবাসা ও অনুপ্রেরণা" else "My Pride & Inspiration",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = if (isBn) {
                                "${shop.name} • পরিবারের দোয়া ও ভালোবাসা"
                            } else {
                                "${shop.name} • Family Love & Blessing"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (isBn) "পুরো ছবি দেখতে ট্যাপ করুন" else "Tap to view full photo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DashboardReminderCard(
    sale: WarrantySale,
    onWhatsApp: () -> Unit,
    onSms: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, AmberGuarantee.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${sale.customerName} — ${sale.productName}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WarrantyStatusPill(sale = sale)
                    Text(
                        text = sale.customerPhone,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(
                onClick = onWhatsApp,
                modifier = Modifier.testTag("dashboard_whatsapp_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(WhatsAppContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Chat,
                        contentDescription = "Send WhatsApp reminder",
                        tint = WhatsAppGreen,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            IconButton(
                onClick = onSms,
                modifier = Modifier.testTag("dashboard_sms_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(SmsContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = "Send SMS reminder",
                        tint = SmsBlue,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
