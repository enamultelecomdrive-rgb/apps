package com.example.ui.screens

import com.example.BuildConfig

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.Product
import com.example.data.Shop
import com.example.data.WarrantySale
import com.example.ui.components.StatusPill
import com.example.ui.components.ThemeSettingsCard
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LanguageTogglePill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.SmsBlue
import com.example.ui.theme.SmsContainer
import com.example.util.PrintHelper
import com.example.util.ReminderActions
import com.example.viewmodel.ShopSummaryStats

@Composable
fun StaffBackupScreen(
    currentEmail: String,
    activeShop: Shop,
    isOwner: Boolean,
    allShops: List<Shop>,
    pendingInvites: List<Shop>,
    products: List<Product>,
    customers: List<Customer>,
    sales: List<WarrantySale>,
    stats: ShopSummaryStats,
    onSelectShop: (String) -> Unit,
    onCreateNewShop: (String, String, String, Long) -> Unit,
    onUpdateShop: (String, String, String, Long) -> Unit,
    onAcceptInvite: (Shop) -> Unit,
    onInviteStaff: (String) -> Unit,
    onRemoveStaff: (String) -> Unit,
    onBuildBackupJson: () -> String?,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    var staffEmailInput by remember { mutableStateOf("") }
    var staffError by remember { mutableStateOf<String?>(null) }

    var showEditShop by remember { mutableStateOf(false) }
    var showCreateShop by remember { mutableStateOf(false) }
    var hasNotifPerm by remember { mutableStateOf(ReminderActions.hasNotificationPermission(context)) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        if (granted) {
            ReminderActions.showWarrantySummaryNotification(
                context, activeShop.name, stats.expiringSoonCount, stats.expiredCount
            )
            onShowMessage("Warranty alerts enabled!")
        } else {
            onShowMessage("Notification permission denied. You can enable it in Settings.")
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = onBuildBackupJson()
            if (json != null) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    }
                    onShowMessage("Backup file exported successfully!")
                } catch (_: Exception) {
                    onShowMessage("Failed to save backup file.")
                }
            }
        }
    }

    if (showEditShop) {
        ShopInfoDialog(
            title = if (isBn) "দোকানের তথ্য পরিবর্তন করুন" else "Edit Shop Settings",
            initialName = activeShop.name,
            initialPhone = activeShop.phone,
            initialAddress = activeShop.address,
            initialReminderDays = activeShop.defaultReminderDays,
            onDismiss = { showEditShop = false },
            onSave = { name, phone, addr, days ->
                onUpdateShop(name, phone, addr, days)
                showEditShop = false
            }
        )
    }

    if (showCreateShop) {
        ShopInfoDialog(
            title = strings.createAnotherShop,
            initialName = "",
            initialPhone = "",
            initialAddress = "",
            initialReminderDays = 7L,
            onDismiss = { showCreateShop = false },
            onSave = { name, phone, addr, days ->
                onCreateNewShop(name, phone, addr, days)
                showCreateShop = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(strings.backupStaffTitle, style = MaterialTheme.typography.headlineMedium)
            Text(
                strings.backupStaffSub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // One-Click Language Switcher Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.languageSwitchTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = strings.languageSwitchSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LanguageTogglePill()
                }
            }
        }

        // Color & Theme Mode Card (Light/Dark + Color Palettes)
        item {
            ThemeSettingsCard()
        }

        // Epson EcoTank L3250 Printer Setup & Test Print Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(SmsContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = null,
                                tint = SmsBlue,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "Epson L3250 প্রিন্টার" else "Epson L3250 Printer",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = if (isBn) "Wi-Fi বা Wi-Fi Direct দিয়ে মেমো ও রিপোর্ট প্রিন্ট করুন"
                                else "Print memos, warranty cards & reports via Wi-Fi / Wi-Fi Direct",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = if (isBn) {
                            "১) আপনার ফোন ও Epson L3250 একই Wi-Fi (অথবা Wi-Fi Direct)-এ যুক্ত করুন।\n২) নিচের প্রিন্টার সেটিংস থেকে Default Print Service বা Epson Print Enabler চালু করুন।\n৩) যেকোনো ওয়ারেন্টি কার্ড বা কাস্টমারের প্রিন্ট বাটনে চাপ দিয়ে L3250 সিলেক্ট করুন।"
                        } else {
                            "1) Connect your phone and Epson L3250 to the same Wi-Fi (or Wi-Fi Direct).\n2) Open Printer Settings below and enable Default Print Service or Epson Print Enabler.\n3) Tap Print on any warranty card or customer ledger and choose Epson L3250."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val ok = PrintHelper.openPrintSettings(context)
                                if (!ok) {
                                    onShowMessage(
                                        if (isBn) "ফোনের Settings > Printing থেকে প্রিন্টার চালু করুন।"
                                        else "Open device Settings > Printing to configure your printer."
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("printer_settings_button"),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "সেটিংস" else "Settings", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val ok = PrintHelper.printShopReport(
                                    context = context,
                                    shop = activeShop,
                                    products = products,
                                    customers = customers,
                                    sales = sales,
                                    stats = stats,
                                    isBn = isBn,
                                )
                                if (!ok) {
                                    onShowMessage(
                                        if (isBn) "প্রিন্ট সার্ভিস চালু করা যায়নি।"
                                        else "Could not start print service."
                                    )
                                }
                            },
                            modifier = Modifier.weight(1.25f).testTag("test_print_button"),
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "টেস্ট প্রিন্ট" else "Test Print", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Cloud Backup Status Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(EmeraldLight),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = EmeraldOnContainer)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.autoBackupTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                "${strings.linkedToGmail} $currentEmail",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        BackupCountChip(strings.statProducts, stats.totalProducts, Modifier.weight(1f))
                        BackupCountChip(strings.statCustomers, stats.totalCustomers, Modifier.weight(1f))
                        BackupCountChip(strings.statWarranties, stats.activeWarrantyCount + stats.expiredCount, Modifier.weight(1f))
                    }

                    Text(
                        strings.backupDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedButton(
                        onClick = {
                            val fileName = "EnamulTelecom_${activeShop.name.replace(Regex("[^a-zA-Z0-9]+"), "_")}_backup.json"
                            exportBackupLauncher.launch(fileName)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("export_backup_button"),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.exportBackupBtn)
                    }
                }
            }
        }

        // Pending Staff Invites for this Gmail
        if (pendingInvites.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = AmberContainer,
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.pendingInvitesTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = AmberOnContainer)
                        pendingInvites.forEach { invite ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(invite.name, style = MaterialTheme.typography.titleSmall)
                                    Text(if (isBn) "মালিক: ${invite.ownerEmail}" else "Owner: ${invite.ownerEmail}", style = MaterialTheme.typography.bodySmall)
                                }
                                Button(onClick = { onAcceptInvite(invite) }) { Text(strings.joinButton) }
                            }
                        }
                    }
                }
            }
        }

        // Multi-Staff Management Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(strings.staffAccessTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                strings.staffAccessSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Owner row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(activeShop.ownerEmail, style = MaterialTheme.typography.bodyMedium)
                        }
                        StatusPill(strings.ownerBadge, EmeraldLight, EmeraldOnContainer)
                    }

                    activeShop.staffEmails.forEach { email ->
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(email, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    strings.staffPermNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isOwner) {
                                IconButton(onClick = { onRemoveStaff(email) }) {
                                    Icon(
                                        Icons.Outlined.PersonRemove,
                                        contentDescription = "Remove staff access",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            } else {
                                StatusPill(strings.staffBadge, SmsContainer, SmsBlue)
                            }
                        }
                    }

                    if (isOwner) {
                        HorizontalDivider()
                        OutlinedTextField(
                            value = staffEmailInput,
                            onValueChange = { staffEmailInput = it; staffError = null },
                            label = { Text(strings.addStaffGmailLabel) },
                            placeholder = { Text("staffname@gmail.com") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("staff_email_input"),
                        )
                        if (staffError != null) {
                            Text(staffError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = {
                                val clean = staffEmailInput.trim().lowercase()
                                if (!clean.contains("@") || !clean.contains(".")) {
                                    staffError = if (isBn) "সঠিক জিমেইল ঠিকানা লিখুন।" else "Enter a valid Gmail address."
                                } else {
                                    onInviteStaff(clean)
                                    staffEmailInput = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("invite_staff_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.grantStaffBtn)
                        }
                    }
                }
            }
        }

        // Notification Alert Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.notifTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                if (hasNotifPerm) strings.notifEnabledSub else strings.notifDisabledSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                ReminderActions.showWarrantySummaryNotification(
                                    context, activeShop.name, stats.expiringSoonCount, stats.expiredCount
                                )
                                onShowMessage(if (isBn) "ওয়ারেন্টি অ্যালার্ট পাঠানো হয়েছে!" else "Warranty summary alert sent!")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("test_notification_button"),
                    ) {
                        Text(if (hasNotifPerm) strings.notifTestBtn else strings.notifEnableBtn)
                    }
                }
            }
        }

        // Shop Info & Switcher
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(activeShop.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    "${strings.alertBeforeDaysPrefix} ${activeShop.defaultReminderDays} ${if (isBn) "দিন" else "days"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (isOwner) {
                            TextButton(onClick = { showEditShop = true }) { Text(strings.edit) }
                        }
                    }

                    if (allShops.size > 1) {
                        HorizontalDivider()
                        Text(strings.switchShopLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        allShops.forEach { s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectShop(s.id) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(s.name, style = MaterialTheme.typography.bodyMedium)
                                if (s.id == activeShop.id) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Active shop", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showCreateShop = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.createAnotherShop)
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(8.dp))
                Text(strings.signOutBtn, color = MaterialTheme.colorScheme.error)
            }
        }

        // App Version Footer
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp)
                    .testTag("app_version_footer"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (isBn) {
                        "এনামুল টেলিকম • ভার্সন ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                    } else {
                        "Enamul Telecom • Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (isBn) "ডেভেলপার বাই: মোঃ এনামুল লস্কর" else "Developed by: Md. Enamul Laskar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
private fun BackupCountChip(label: String, count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(count.toString(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ShopInfoDialog(
    title: String,
    initialName: String,
    initialPhone: String,
    initialAddress: String,
    initialReminderDays: Long,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var address by remember { mutableStateOf(initialAddress) }
    var days by remember { mutableLongStateOf(initialReminderDays) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; err = null },
                    label = { Text(strings.shopNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.shopPhoneLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.shopAddressLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3L, 7L, 15L, 30L).forEach { d ->
                        FilterChip(
                            selected = days == d,
                            onClick = { days = d },
                            label = { Text(if (isBn) "${d}দিন" else "${d}d") },
                        )
                    }
                }
                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.trim().isEmpty()) err = if (isBn) "দোকানের নাম প্রয়োজন।" else "Shop name required."
                else onSave(name, phone, address, days)
            }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
