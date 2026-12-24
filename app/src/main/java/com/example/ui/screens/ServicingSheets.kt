package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.DefaultAccessoriesOptions
import com.example.data.DefaultExpenseCategories
import com.example.data.DefaultProblemTypes
import com.example.data.QuickService
import com.example.data.QuickServiceType
import com.example.data.RepairJob
import com.example.data.RepairJobStatus
import com.example.data.ShopExpense
import com.example.ui.components.PatternLockPad
import com.example.ui.components.PatternLockUtils
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGuarantee
import com.example.ui.theme.AmberOnContainer
import com.example.util.ReminderActions

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RepairJobDialog(
    existing: RepairJob?,
    suggestedJobNumber: String,
    isBn: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        jobNumber: String,
        customerName: String,
        customerPhone: String,
        deviceModel: String,
        imei: String,
        problemType: String,
        problemDesc: String,
        lockInfo: String,
        accessoriesReceived: String,
        estimatedCost: Double,
        partsCost: Double,
        advancePaid: Double,
        status: RepairJobStatus,
        technicianName: String,
        deliveryDateMillis: Long,
        notes: String,
    ) -> Unit,
) {
    var jobNumber by remember { mutableStateOf(existing?.jobNumber ?: suggestedJobNumber) }
    var customerName by remember { mutableStateOf(existing?.customerName.orEmpty()) }
    var customerPhone by remember { mutableStateOf(existing?.customerPhone.orEmpty()) }
    var deviceModel by remember { mutableStateOf(existing?.deviceModel.orEmpty()) }
    var imei by remember { mutableStateOf(existing?.imei.orEmpty()) }
    var problemType by remember { mutableStateOf(existing?.problemType ?: DefaultProblemTypes.first()) }
    var problemDesc by remember { mutableStateOf(existing?.problemDesc.orEmpty()) }
    val initialRawLock = existing?.lockInfo.orEmpty()
    var usePatternLock by remember { mutableStateOf(PatternLockUtils.isPatternLock(initialRawLock)) }
    var lockPinText by remember {
        mutableStateOf(if (PatternLockUtils.isPatternLock(initialRawLock)) "" else initialRawLock)
    }
    var patternDots by remember {
        mutableStateOf(PatternLockUtils.parsePatternDots(initialRawLock))
    }
    var selectedAccessories by remember {
        mutableStateOf(
            existing?.accessoriesReceived
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.toSet()
                .orEmpty()
        )
    }
    var estimatedCost by remember { mutableStateOf(existing?.estimatedCost?.takeIf { it > 0 }?.toLong()?.toString().orEmpty()) }
    var partsCost by remember { mutableStateOf(existing?.partsCost?.takeIf { it > 0 }?.toLong()?.toString().orEmpty()) }
    var advancePaid by remember { mutableStateOf(existing?.advancePaid?.takeIf { it > 0 }?.toLong()?.toString().orEmpty()) }
    var status by remember { mutableStateOf(existing?.jobStatus() ?: RepairJobStatus.RECEIVED) }
    var technicianName by remember { mutableStateOf(existing?.technicianName.orEmpty()) }
    var deliveryDaysOffset by remember {
        mutableStateOf(
            if (existing != null && existing.deliveryDateMillis > 0L) {
                (((existing.deliveryDateMillis - System.currentTimeMillis()) / 86_400_000L).coerceIn(0, 30)).toInt()
            } else 1
        )
    }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (existing == null) {
                        if (isBn) "নতুন সার্ভিসিং জব কার্ড" else "New Repair Job Card"
                    } else {
                        if (isBn) "জব কার্ড আপডেট (#${existing.jobNumber})" else "Edit Job (#${existing.jobNumber})"
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = jobNumber,
                        onValueChange = { if (existing == null) jobNumber = it },
                        readOnly = existing != null,
                        label = { Text(if (isBn) "টোকেন #" else "Job #") },
                        singleLine = true,
                        modifier = Modifier.weight(0.42f),
                    )
                    OutlinedTextField(
                        value = technicianName,
                        onValueChange = { technicianName = it },
                        label = { Text(if (isBn) "টেকনিশিয়ান" else "Technician") },
                        singleLine = true,
                        modifier = Modifier.weight(0.58f),
                    )
                }

                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text(if (isBn) "কাস্টমারের নাম *" else "Customer Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("job_customer_name_input"),
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text(if (isBn) "ফোন নম্বর *" else "Phone Number *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("job_customer_phone_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = deviceModel,
                        onValueChange = { deviceModel = it },
                        label = { Text(if (isBn) "মোবাইল মডেল *" else "Device Model *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("job_device_model_input"),
                    )
                    OutlinedTextField(
                        value = imei,
                        onValueChange = { imei = it },
                        label = { Text("IMEI") },
                        singleLine = true,
                        modifier = Modifier.weight(0.85f),
                    )
                }

                Text(
                    text = if (isBn) "সমস্যার ধরন" else "Problem Type",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    DefaultProblemTypes.forEach { p ->
                        FilterChip(
                            selected = problemType == p,
                            onClick = { problemType = p },
                            label = { Text(p) },
                        )
                    }
                }

                OutlinedTextField(
                    value = problemDesc,
                    onValueChange = { problemDesc = it },
                    label = { Text(if (isBn) "সমস্যার বিবরণ" else "Problem Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = if (isBn) "ডিভাইস লক (ঐচ্ছিক)" else "Device Lock (optional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !usePatternLock,
                        onClick = { usePatternLock = false },
                        label = { Text(if (isBn) "পিন / পাসওয়ার্ড" else "PIN / Password") },
                        modifier = Modifier.testTag("lock_mode_pin_chip"),
                    )
                    FilterChip(
                        selected = usePatternLock,
                        onClick = { usePatternLock = true },
                        label = { Text(if (isBn) "প্যাটার্ন লক" else "Pattern Lock") },
                        modifier = Modifier.testTag("lock_mode_pattern_chip"),
                    )
                }
                if (!usePatternLock) {
                    OutlinedTextField(
                        value = lockPinText,
                        onValueChange = { lockPinText = it },
                        label = { Text(if (isBn) "পিন / পাসওয়ার্ড লিখুন" else "Enter PIN / Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("job_lock_pin_input"),
                    )
                } else {
                    PatternLockPad(
                        selectedDots = patternDots,
                        onDotsChanged = { patternDots = it },
                        isBn = isBn,
                    )
                }

                Text(
                    text = if (isBn) "সাথে জমা নেওয়া জিনিস" else "Accessories Received",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    DefaultAccessoriesOptions.forEach { acc ->
                        val checked = acc in selectedAccessories
                        FilterChip(
                            selected = checked,
                            onClick = {
                                selectedAccessories = if (checked) selectedAccessories - acc else selectedAccessories + acc
                            },
                            label = { Text(acc) },
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = estimatedCost,
                        onValueChange = { estimatedCost = it },
                        label = { Text(if (isBn) "চার্জ (৳)" else "Charge (৳)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = partsCost,
                        onValueChange = { partsCost = it },
                        label = { Text(if (isBn) "পার্টস খরচ" else "Parts Cost") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = advancePaid,
                        onValueChange = { advancePaid = it },
                        label = { Text(if (isBn) "অগ্রিম" else "Advance") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }

                val estVal = estimatedCost.toDoubleOrNull() ?: 0.0
                val advVal = advancePaid.toDoubleOrNull() ?: 0.0
                val dueVal = (estVal - advVal).coerceAtLeast(0.0)
                Text(
                    text = "${if (isBn) "বাকি (Due)" else "Balance Due"}: ৳${ReminderActions.formatAmountPlain(dueVal)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (dueVal > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )

                Text(
                    text = if (isBn) "আনুমানিক ডেলিভারি" else "Estimated Delivery",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        0 to if (isBn) "আজ" else "Today",
                        1 to if (isBn) "আগামীকাল" else "Tomorrow",
                        2 to if (isBn) "২ দিন" else "2 Days",
                        3 to if (isBn) "৩ দিন" else "3 Days",
                        7 to if (isBn) "৭ দিন" else "7 Days",
                    ).forEach { (days, lbl) ->
                        FilterChip(
                            selected = deliveryDaysOffset == days,
                            onClick = { deliveryDaysOffset = days },
                            label = { Text(lbl) },
                        )
                    }
                }

                if (existing != null) {
                    Text(
                        text = if (isBn) "স্ট্যাটাস" else "Status",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RepairJobStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label(isBn)) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isBn) "অতিরিক্ত নোট" else "Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Risk disclaimer notice (printed with customer consent signature line underneath)
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("job_risk_disclaimer_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = AmberContainer,
                    border = BorderStroke(1.dp, AmberGuarantee.copy(alpha = 0.55f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = AmberOnContainer,
                            )
                            Text(
                                text = if (isBn) "গুরুত্বপূর্ণ ঝুঁকি সতর্কবার্তা" else "Important Risk Disclaimer",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = AmberOnContainer,
                            )
                        }
                        Text(
                            text = if (isBn) {
                                "মোবাইল সার্ভিসিংয়ের কাজের সময় অভ্যন্তরীণ ত্রুটি, পূর্ববর্তী ড্যামেজ বা মাদারবোর্ড/IC সমস্যার কারণে ফোনটি ডেড হয়ে যেতে পারে অথবা পুনরায় চালু নাও হতে পারে। এই ঝুঁকি জেনে কাস্টমার নিজ দায়িত্বে ফোন জমা দিচ্ছেন। (প্রিন্ট কপিতে এই লেখার নিচেই কাস্টমারের স্বাক্ষরের জায়গা থাকবে।)"
                            } else {
                                "Due to hidden hardware faults, prior damage, or motherboard/IC issues, the device may become dead or fail to power on during servicing. The printed slip includes a dedicated customer consent signature line directly underneath this notice."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberOnContainer,
                        )
                    }
                }

                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isBn) "বাতিল" else "Cancel")
                    }
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            if (customerName.isBlank() || customerPhone.trim().length < 5 || deviceModel.isBlank()) {
                                errorText = if (isBn) "নাম, সঠিক ফোন নম্বর এবং মোবাইল মডেল দিন।" else "Enter customer name, valid phone, and device model."
                                return@Button
                            }
                            val deliveryMillis = System.currentTimeMillis() + deliveryDaysOffset * 86_400_000L
                            val finalLockInfo = if (usePatternLock) {
                                PatternLockUtils.encodePatternDots(patternDots)
                            } else {
                                lockPinText.trim()
                            }
                            onSave(
                                existing?.id,
                                jobNumber,
                                customerName,
                                customerPhone,
                                deviceModel,
                                imei,
                                problemType,
                                problemDesc,
                                finalLockInfo,
                                selectedAccessories.joinToString(", "),
                                estimatedCost.toDoubleOrNull() ?: 0.0,
                                partsCost.toDoubleOrNull() ?: 0.0,
                                advancePaid.toDoubleOrNull() ?: 0.0,
                                status,
                                technicianName,
                                deliveryMillis,
                                notes,
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("save_job_button"),
                    ) {
                        Text(if (isBn) "সেভ করুন" else "Save Job")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickServiceDialog(
    existing: QuickService?,
    isBn: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        serviceType: QuickServiceType,
        customerName: String,
        customerPhone: String,
        deviceOrSim: String,
        charge: Double,
        cost: Double,
        technicianName: String,
        dateMillis: Long,
        note: String,
    ) -> Unit,
) {
    var serviceType by remember { mutableStateOf(existing?.type() ?: QuickServiceType.FLASHING) }
    var deviceOrSim by remember { mutableStateOf(existing?.deviceOrSim.orEmpty()) }
    var customerName by remember { mutableStateOf(existing?.customerName.orEmpty()) }
    var customerPhone by remember { mutableStateOf(existing?.customerPhone.orEmpty()) }
    var charge by remember { mutableStateOf(existing?.charge?.takeIf { it > 0 }?.toLong()?.toString().orEmpty()) }
    var cost by remember { mutableStateOf(existing?.cost?.takeIf { it > 0 }?.toLong()?.toString().orEmpty()) }
    var technicianName by remember { mutableStateOf(existing?.technicianName.orEmpty()) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) {
                    if (isBn) "সিম ও সফটওয়্যার সার্ভিস এন্ট্রি" else "Add SIM / Software Service"
                } else {
                    if (isBn) "সার্ভিস এডিট করুন" else "Edit Service Entry"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    QuickServiceType.entries.forEach { t ->
                        FilterChip(
                            selected = serviceType == t,
                            onClick = { serviceType = t },
                            label = { Text(t.label(isBn)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = deviceOrSim,
                    onValueChange = { deviceOrSim = it },
                    label = { Text(if (isBn) "মডেল / সিম নম্বর *" else "Device / SIM Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("qs_device_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = charge,
                        onValueChange = { charge = it },
                        label = { Text(if (isBn) "চার্জ (৳)" else "Charge (৳)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("qs_charge_input"),
                    )
                    OutlinedTextField(
                        value = cost,
                        onValueChange = { cost = it },
                        label = { Text(if (isBn) "খরচ (৳)" else "Cost (৳)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = technicianName,
                    onValueChange = { technicianName = it },
                    label = { Text(if (isBn) "টেকনিশিয়ান (ঐচ্ছিক)" else "Technician (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text(if (isBn) "কাস্টমারের নাম (ঐচ্ছিক)" else "Customer Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text(if (isBn) "ফোন নম্বর (ঐচ্ছিক)" else "Phone (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (isBn) "নোট" else "Note") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    if (deviceOrSim.isBlank()) {
                        errorText = if (isBn) "মডেল বা সিম নম্বর দিন।" else "Device or SIM number is required."
                        return@Button
                    }
                    onSave(
                        existing?.id,
                        serviceType,
                        customerName,
                        customerPhone,
                        deviceOrSim,
                        charge.toDoubleOrNull() ?: 0.0,
                        cost.toDoubleOrNull() ?: 0.0,
                        technicianName,
                        existing?.dateMillis ?: System.currentTimeMillis(),
                        note,
                    )
                },
                modifier = Modifier.testTag("save_qs_button"),
            ) {
                Text(if (isBn) "সেভ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseDialog(
    existing: ShopExpense?,
    isBn: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        category: String,
        amount: Double,
        dateMillis: Long,
        note: String,
    ) -> Unit,
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: DefaultExpenseCategories.first()) }
    var amount by remember { mutableStateOf(existing?.amount?.takeIf { it > 0 }?.toLong()?.toString().orEmpty()) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) {
                    if (isBn) "দৈনিক খরচ যুক্ত করুন" else "Add Daily Expense"
                } else {
                    if (isBn) "খরচ এডিট করুন" else "Edit Expense"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isBn) "খরচের বিবরণ *" else "Expense Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input"),
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(if (isBn) "টাকার পরিমাণ (৳) *" else "Amount (৳) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    DefaultExpenseCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (isBn) "নোট" else "Note") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (title.isBlank() || amt <= 0.0) {
                        errorText = if (isBn) "বিবরণ ও সঠিক টাকার পরিমাণ দিন।" else "Enter a title and valid positive amount."
                        return@Button
                    }
                    onSave(
                        existing?.id,
                        title,
                        category,
                        amt,
                        existing?.dateMillis ?: System.currentTimeMillis(),
                        note,
                    )
                },
                modifier = Modifier.testTag("save_expense_button"),
            ) {
                Text(if (isBn) "সেভ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RepairStatusPickerDialog(
    job: RepairJob,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSelect: (RepairJobStatus) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isBn) "স্ট্যাটাস পরিবর্তন (#${job.jobNumber})"
                else "Update Status (#${job.jobNumber})"
            )
        },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RepairJobStatus.entries.forEach { st ->
                    FilterChip(
                        selected = job.jobStatus() == st,
                        onClick = {
                            onSelect(st)
                            onDismiss()
                        },
                        label = { Text(st.label(isBn)) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বন্ধ করুন" else "Close")
            }
        },
    )
}
