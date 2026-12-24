package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Product
import com.example.data.QuickService
import com.example.data.RepairJob
import com.example.data.RepairJobStatus
import com.example.data.ServicingSummary
import com.example.data.Shop
import com.example.data.ShopExpense
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingCenter
import com.example.ui.components.PatternLockUtils
import com.example.ui.components.PatternPreviewDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LanguageTogglePill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGuarantee
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SmsBlue
import com.example.ui.theme.SmsContainer
import com.example.ui.theme.WhatsAppContainer
import com.example.ui.theme.WhatsAppGreen
import com.example.util.PrintHelper
import com.example.util.ReminderActions
import com.example.viewmodel.ServicingViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicingHubScreen(
    shop: Shop,
    products: List<Product>,
    servicingViewModel: ServicingViewModel,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BANGLA

    val jobsState by servicingViewModel.repairJobsState.collectAsStateWithLifecycle()
    val expensesState by servicingViewModel.expensesState.collectAsStateWithLifecycle()
    val quickServicesState by servicingViewModel.quickServicesState.collectAsStateWithLifecycle()
    val summary by servicingViewModel.summary.collectAsStateWithLifecycle()
    val isBusy by servicingViewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<RepairJobStatus?>(null) }

    var editingJob by remember { mutableStateOf<RepairJob?>(null) }
    var showJobDialog by remember { mutableStateOf(false) }
    var statusPickerJob by remember { mutableStateOf<RepairJob?>(null) }
    var patternPreviewJob by remember { mutableStateOf<RepairJob?>(null) }

    var editingQs by remember { mutableStateOf<QuickService?>(null) }
    var showQsDialog by remember { mutableStateOf(false) }

    var editingExpense by remember { mutableStateOf<ShopExpense?>(null) }
    var showExpenseDialog by remember { mutableStateOf(false) }

    val lowStockProducts = remember(products) {
        products.filter { it.stockQty <= 3L }.sortedBy { it.stockQty }
    }
    val allJobs = (jobsState as? UiState.Success)?.data.orEmpty()
    val allExpenses = (expensesState as? UiState.Success)?.data.orEmpty()
    val allQuickServices = (quickServicesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(servicingViewModel) {
        servicingViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (showJobDialog) {
        RepairJobDialog(
            existing = editingJob,
            suggestedJobNumber = servicingViewModel.nextSuggestedJobNumber(allJobs),
            isBn = isBn,
            isBusy = isBusy,
            onDismiss = { showJobDialog = false; editingJob = null },
            onSave = { id, jobNo, cust, phone, model, imei, pType, pDesc, lock, acc, est, parts, adv, st, tech, delMillis, notes ->
                servicingViewModel.saveRepairJob(
                    existingId = id,
                    jobNumber = jobNo,
                    customerName = cust,
                    customerPhone = phone,
                    deviceModel = model,
                    imei = imei,
                    problemType = pType,
                    problemDesc = pDesc,
                    lockInfo = lock,
                    accessoriesReceived = acc,
                    estimatedCost = est,
                    partsCost = parts,
                    advancePaid = adv,
                    status = st,
                    technicianName = tech,
                    deliveryDateMillis = delMillis,
                    notes = notes,
                ) { ok ->
                    if (ok) { showJobDialog = false; editingJob = null }
                }
            },
        )
    }

    if (statusPickerJob != null) {
        val target = statusPickerJob!!
        RepairStatusPickerDialog(
            job = target,
            isBn = isBn,
            onDismiss = { statusPickerJob = null },
            onSelect = { newStatus -> servicingViewModel.setJobStatus(target.id, newStatus) },
        )
    }

    if (patternPreviewJob != null) {
        val target = patternPreviewJob!!
        PatternPreviewDialog(
            jobNumber = target.jobNumber,
            deviceModel = target.deviceModel,
            dots = PatternLockUtils.parsePatternDots(target.lockInfo),
            isBn = isBn,
            onDismiss = { patternPreviewJob = null },
        )
    }

    if (showQsDialog) {
        QuickServiceDialog(
            existing = editingQs,
            isBn = isBn,
            isBusy = isBusy,
            onDismiss = { showQsDialog = false; editingQs = null },
            onSave = { id, type, cust, phone, dev, charge, cost, tech, dt, note ->
                servicingViewModel.saveQuickService(
                    existingId = id,
                    serviceType = type,
                    customerName = cust,
                    customerPhone = phone,
                    deviceOrSim = dev,
                    charge = charge,
                    cost = cost,
                    technicianName = tech,
                    dateMillis = dt,
                    note = note,
                ) { ok ->
                    if (ok) { showQsDialog = false; editingQs = null }
                }
            },
        )
    }

    if (showExpenseDialog) {
        ExpenseDialog(
            existing = editingExpense,
            isBn = isBn,
            isBusy = isBusy,
            onDismiss = { showExpenseDialog = false; editingExpense = null },
            onSave = { id, title, cat, amt, dt, note ->
                servicingViewModel.saveExpense(id, title, cat, amt, dt, note) { ok ->
                    if (ok) { showExpenseDialog = false; editingExpense = null }
                }
            },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isBn) "মোবাইল সার্ভিসিং" else "Mobile Servicing",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = shop.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("servicing_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isBn) "ফিরে যান" else "Back",
                        )
                    }
                },
                actions = {
                    LanguageTogglePill()
                    Spacer(Modifier.width(8.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        floatingActionButton = {
            when (selectedTab) {
                0 -> ExtendedFloatingActionButton(
                    onClick = { editingJob = null; showJobDialog = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(if (isBn) "নতুন জব" else "New Job") },
                    modifier = Modifier.testTag("fab_new_repair_job"),
                )
                1 -> ExtendedFloatingActionButton(
                    onClick = { editingQs = null; showQsDialog = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(if (isBn) "সিম/সফট এন্ট্রি" else "Add Service") },
                    modifier = Modifier.testTag("fab_new_quick_service"),
                )
                2 -> ExtendedFloatingActionButton(
                    onClick = { editingExpense = null; showExpenseDialog = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(if (isBn) "খরচ যুক্ত" else "Add Expense") },
                    modifier = Modifier.testTag("fab_new_expense"),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            val tabTitles = listOf(
                if (isBn) "জব কার্ড" else "Jobs",
                if (isBn) "সিম/সফট" else "SIM/SW",
                if (isBn) "আয়-খরচ" else "Profit",
                if (isBn) "লো-স্টক" else "Parts",
            )
            TabRow(selectedTabIndex = selectedTab) {
                tabTitles.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        modifier = Modifier.testTag("servicing_tab_$idx"),
                        text = {
                            if (idx == 3 && lowStockProducts.isNotEmpty()) {
                                BadgedBox(badge = { Badge { Text(lowStockProducts.size.toString()) } }) {
                                    Text(title, maxLines = 1, modifier = Modifier.padding(end = 6.dp))
                                }
                            } else {
                                Text(title, maxLines = 1)
                            }
                        },
                    )
                }
            }

            when (selectedTab) {
                0 -> JobsTabContent(
                    shop = shop,
                    jobsState = jobsState,
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    statusFilter = statusFilter,
                    onStatusFilterChange = { statusFilter = it },
                    summary = summary,
                    isBn = isBn,
                    onEdit = { editingJob = it; showJobDialog = true },
                    onPickStatus = { statusPickerJob = it },
                    onShowPattern = { patternPreviewJob = it },
                    onAdvance = servicingViewModel::advanceJobStatus,
                    onDelete = { servicingViewModel.deleteRepairJob(it.id) },
                    onPrint = { job ->
                        val ok = PrintHelper.printRepairJobSlip(context, shop, job, isBn)
                        if (!ok) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (isBn) "প্রিন্টার চালু করা যায়নি।" else "Could not open print preview."
                                )
                            }
                        }
                    },
                    onWhatsApp = { job ->
                        val msg = ReminderActions.buildRepairStatusMessage(shop.name, job, isBn)
                        ReminderActions.openWhatsApp(context, job.customerPhone, msg)
                    },
                    onSms = { job ->
                        val msg = ReminderActions.buildRepairStatusMessage(shop.name, job, isBn)
                        ReminderActions.openSms(context, job.customerPhone, msg)
                    },
                    onCall = { job -> ReminderActions.openDialer(context, job.customerPhone) },
                )

                1 -> QuickServicesTabContent(
                    shop = shop,
                    state = quickServicesState,
                    isBn = isBn,
                    onEdit = { editingQs = it; showQsDialog = true },
                    onDelete = { servicingViewModel.deleteQuickService(it.id) },
                )

                2 -> ProfitExpensesTabContent(
                    shop = shop,
                    summary = summary,
                    expensesState = expensesState,
                    isBn = isBn,
                    onEditExpense = { editingExpense = it; showExpenseDialog = true },
                    onDeleteExpense = { servicingViewModel.deleteExpense(it.id) },
                )

                3 -> LowStockPartsTabContent(
                    shop = shop,
                    lowStockProducts = lowStockProducts,
                    isBn = isBn,
                )
            }
        }
    }
}

@Composable
private fun JobsTabContent(
    shop: Shop,
    jobsState: UiState<List<RepairJob>>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    statusFilter: RepairJobStatus?,
    onStatusFilterChange: (RepairJobStatus?) -> Unit,
    summary: ServicingSummary,
    isBn: Boolean,
    onEdit: (RepairJob) -> Unit,
    onPickStatus: (RepairJob) -> Unit,
    onShowPattern: (RepairJob) -> Unit,
    onAdvance: (RepairJob) -> Unit,
    onDelete: (RepairJob) -> Unit,
    onPrint: (RepairJob) -> Unit,
    onWhatsApp: (RepairJob) -> Unit,
    onSms: (RepairJob) -> Unit,
    onCall: (RepairJob) -> Unit,
) {
    when (jobsState) {
        is UiState.Loading -> LoadingCenter(if (isBn) "জব কার্ড লোড হচ্ছে…" else "Loading repair jobs…")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorBanner(jobsState.message) }
        is UiState.Success -> {
            val filtered = remember(jobsState.data, searchQuery, statusFilter) {
                val q = searchQuery.trim().lowercase()
                jobsState.data.filter { job ->
                    val matchesStatus = statusFilter == null || job.jobStatus() == statusFilter
                    val matchesQuery = q.isEmpty() ||
                        job.jobNumber.lowercase().contains(q) ||
                        job.customerName.lowercase().contains(q) ||
                        job.customerPhone.contains(q) ||
                        job.deviceModel.lowercase().contains(q) ||
                        job.imei.lowercase().contains(q)
                    matchesStatus && matchesQuery
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiniStatCard(
                            label = if (isBn) "কাজ চলছে" else "Active",
                            value = summary.activeJobCount.toString(),
                            color = SmsBlue,
                            bg = SmsContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MiniStatCard(
                            label = if (isBn) "রেডি" else "Ready",
                            value = summary.readyJobCount.toString(),
                            color = EmeraldOnContainer,
                            bg = EmeraldLight,
                            modifier = Modifier.weight(1f),
                        )
                        MiniStatCard(
                            label = if (isBn) "ডেলিভারি" else "Delivered",
                            value = summary.deliveredJobCount.toString(),
                            color = AmberOnContainer,
                            bg = AmberContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("servicing_risk_notice_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = AmberContainer,
                        border = BorderStroke(1.dp, AmberGuarantee.copy(alpha = 0.5f)),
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
                                    contentDescription = if (isBn) "ঝুঁকি সতর্কতা" else "Risk warning",
                                    tint = AmberGuarantee,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (isBn) "সার্ভিসিং ঝুঁকি ও সম্মতিপত্র" else "Servicing Risk Disclaimer",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = AmberOnContainer,
                                )
                            }
                            Text(
                                text = if (isBn) {
                                    "মোবাইল সার্ভিসিংয়ের সময় অভ্যন্তরীণ ত্রুটি বা মাদারবোর্ড/IC সমস্যার কারণে ফোন ডেড হয়ে যেতে পারে অথবা চালু নাও হতে পারে। এই ঝুঁকি মেনে প্রিন্ট টোকেনের নিচে কাস্টমারের স্বাক্ষর নিয়ে নিন।"
                                } else {
                                    "Due to hidden faults or motherboard/IC issues, a device may become dead or fail to power on during servicing. Collect the customer's signature below this notice on the printed token."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberOnContainer,
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(if (isBn) "টোকেন, নাম, ফোন বা মডেল খুঁজুন" else "Search token, name, phone, model")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("job_search_input"),
                    )
                }
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { onStatusFilterChange(null) },
                            label = { Text(if (isBn) "সব" else "All") },
                        )
                        RepairJobStatus.entries.forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { onStatusFilterChange(if (statusFilter == st) null else st) },
                                label = { Text(st.label(isBn)) },
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Build,
                            title = if (isBn) "কোনো সার্ভিসিং জব নেই" else "No repair jobs found",
                            subtitle = if (isBn) "নতুন মোবাইল জমা নিতে নিচের 'নতুন জব' বাটনে ট্যাপ করুন।"
                            else "Tap 'New Job' below to create a repair receive token.",
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { job ->
                        RepairJobCard(
                            shop = shop,
                            job = job,
                            isBn = isBn,
                            onEdit = { onEdit(job) },
                            onPickStatus = { onPickStatus(job) },
                            onShowPattern = { onShowPattern(job) },
                            onAdvance = { onAdvance(job) },
                            onDelete = { onDelete(job) },
                            onPrint = { onPrint(job) },
                            onWhatsApp = { onWhatsApp(job) },
                            onSms = { onSms(job) },
                            onCall = { onCall(job) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepairJobCard(
    shop: Shop,
    job: RepairJob,
    isBn: Boolean,
    onEdit: () -> Unit,
    onPickStatus: () -> Unit,
    onShowPattern: () -> Unit,
    onAdvance: () -> Unit,
    onDelete: () -> Unit,
    onPrint: () -> Unit,
    onWhatsApp: () -> Unit,
    onSms: () -> Unit,
    onCall: () -> Unit,
) {
    val st = job.jobStatus()
    val (pillBg, pillFg) = when (st) {
        RepairJobStatus.RECEIVED -> AmberContainer to AmberOnContainer
        RepairJobStatus.IN_PROGRESS -> SmsContainer to SmsBlue
        RepairJobStatus.READY -> EmeraldLight to EmeraldOnContainer
        RepairJobStatus.DELIVERED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        RepairJobStatus.RETURNED -> CoralContainer to CoralOnContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("repair_job_card_${job.jobNumber}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "#${job.jobNumber}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = job.deviceModel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(modifier = Modifier.clickable { onPickStatus() }) {
                    StatusPill(label = st.label(isBn), containerColor = pillBg, contentColor = pillFg)
                }
            }

            Text(
                text = "${job.customerName} • ${job.customerPhone}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${job.problemType}${if (job.problemDesc.isNotBlank()) " — ${job.problemDesc}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (job.technicianName.isNotBlank() || job.accessoriesReceived.isNotBlank()) {
                Text(
                    text = buildString {
                        if (job.technicianName.isNotBlank()) append("${if (isBn) "টেক" else "Tech"}: ${job.technicianName}")
                        if (job.technicianName.isNotBlank() && job.accessoriesReceived.isNotBlank()) append("  •  ")
                        if (job.accessoriesReceived.isNotBlank()) append("${if (isBn) "জমা" else "Acc"}: ${job.accessoriesReceived}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (job.lockInfo.isNotBlank()) {
                val isPattern = PatternLockUtils.isPatternLock(job.lockInfo)
                val patternDots = remember(job.lockInfo) { PatternLockUtils.parsePatternDots(job.lockInfo) }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SmsContainer.copy(alpha = 0.65f),
                    modifier = if (isPattern && patternDots.isNotEmpty()) {
                        Modifier.clickable { onShowPattern() }.testTag("job_pattern_badge_${job.jobNumber}")
                    } else {
                        Modifier
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = if (isBn) "লক" else "Lock",
                            tint = SmsBlue,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (isPattern && patternDots.isNotEmpty()) {
                                "${if (isBn) "প্যাটার্ন দেখুন" else "Pattern"}: ${PatternLockUtils.formatPatternReadable(patternDots)}"
                            } else {
                                "${if (isBn) "পিন/লক" else "Lock"}: ${job.lockInfo}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = SmsBlue,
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
                    text = "${if (isBn) "চার্জ" else "Charge"}: ${formatCurrency(job.estimatedCost, shop.currencySymbol)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                )
                Text(
                    text = "${if (isBn) "বাকি" else "Due"}: ${formatCurrency(job.dueAmount, shop.currencySymbol)}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (job.dueAmount > 0) CoralOnContainer else EmeraldOnContainer,
                )
            }

            // Action strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onWhatsApp, modifier = Modifier.testTag("job_whatsapp_${job.jobNumber}")) {
                        Icon(Icons.Rounded.Chat, contentDescription = "WhatsApp", tint = WhatsAppGreen, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onSms) {
                        Icon(Icons.Rounded.Sms, contentDescription = "SMS", tint = SmsBlue, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onCall) {
                        Icon(Icons.Rounded.Call, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onPrint, modifier = Modifier.testTag("job_print_${job.jobNumber}")) {
                        Icon(Icons.Outlined.Print, contentDescription = if (isBn) "টোকেন প্রিন্ট" else "Print Token", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = CoralOnContainer, modifier = Modifier.size(19.dp))
                    }
                }
                val next = st.nextStatus()
                if (next != null) {
                    TextButton(onClick = onAdvance) {
                        Text(next.label(isBn), maxLines = 1, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickServicesTabContent(
    shop: Shop,
    state: UiState<List<QuickService>>,
    isBn: Boolean,
    onEdit: (QuickService) -> Unit,
    onDelete: (QuickService) -> Unit,
) {
    when (state) {
        is UiState.Loading -> LoadingCenter(if (isBn) "সার্ভিস তালিকা লোড হচ্ছে…" else "Loading services…")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorBanner(state.message) }
        is UiState.Success -> {
            if (state.data.isEmpty()) {
                Box(Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.SimCard,
                        title = if (isBn) "কোনো সিম বা সফটওয়্যার সার্ভিস নেই" else "No SIM or Software logs yet",
                        subtitle = if (isBn) "ফ্ল্যাশিং, FRP, আনলক বা সিম রিপ্লেস দ্রুত হিসাব রাখতে নিচের বাটনে ট্যাপ করুন।"
                        else "Log flashing, FRP lock, country unlock, SIM replace or registration entries.",
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.data, key = { it.id }) { qs ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    StatusPill(
                                        label = qs.type().label(isBn),
                                        containerColor = SmsContainer,
                                        contentColor = SmsBlue,
                                    )
                                    Text(
                                        text = qs.deviceOrSim,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = buildString {
                                            append(ReminderActions.formatShortDate(qs.dateMillis))
                                            if (qs.technicianName.isNotBlank()) append(" • ${qs.technicianName}")
                                            if (qs.customerName.isNotBlank()) append(" • ${qs.customerName}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatCurrency(qs.charge, shop.currencySymbol),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${if (isBn) "লাভ" else "Profit"}: ${formatCurrency(qs.profit(), shop.currencySymbol)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = EmeraldOnContainer,
                                    )
                                }
                                IconButton(onClick = { onEdit(qs) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit", modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = { onDelete(qs) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = CoralOnContainer, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfitExpensesTabContent(
    shop: Shop,
    summary: ServicingSummary,
    expensesState: UiState<List<ShopExpense>>,
    isBn: Boolean,
    onEditExpense: (ShopExpense) -> Unit,
    onDeleteExpense: (ShopExpense) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStatCard(
                    label = if (isBn) "সার্ভিস আয়" else "Service Income",
                    value = formatCurrency(summary.totalServiceRevenue, shop.currencySymbol),
                    color = SmsBlue,
                    bg = SmsContainer,
                    modifier = Modifier.weight(1f),
                )
                MiniStatCard(
                    label = if (isBn) "নিট লাভ" else "Net Profit",
                    value = formatCurrency(summary.netProfit, shop.currencySymbol),
                    color = if (summary.netProfit >= 0) EmeraldOnContainer else CoralOnContainer,
                    bg = if (summary.netProfit >= 0) EmeraldLight else CoralContainer,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStatCard(
                    label = if (isBn) "পার্টস/সফট খরচ" else "Parts & SW Cost",
                    value = formatCurrency(summary.totalPartsAndSwCost, shop.currencySymbol),
                    color = AmberOnContainer,
                    bg = AmberContainer,
                    modifier = Modifier.weight(1f),
                )
                MiniStatCard(
                    label = if (isBn) "দৈনিক খরচ" else "Shop Expenses",
                    value = formatCurrency(summary.totalExpenses, shop.currencySymbol),
                    color = CoralOnContainer,
                    bg = CoralContainer,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Today banner
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "আজকের সারাংশ" else "Today's Summary",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "${if (isBn) "আয়" else "Income"}: ${formatCurrency(summary.todayServiceRevenue, shop.currencySymbol)}  •  ${if (isBn) "নিট লাভ" else "Net"}: ${formatCurrency(summary.todayNetProfit, shop.currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Technician Report
        if (summary.technicianStats.isNotEmpty()) {
            item {
                Text(
                    text = if (isBn) "টেকনিশিয়ান রিপোর্ট" else "Technician Performance",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            items(summary.technicianStats, key = { it.name }) { tech ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tech.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = "${tech.jobCount} ${if (isBn) "জব" else "jobs"} • ${tech.quickServiceCount} ${if (isBn) "সিম/সফট" else "SIM/SW"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatCurrency(tech.revenue, shop.currencySymbol),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "${if (isBn) "লাভ" else "Profit"}: ${formatCurrency(tech.profit, shop.currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = EmeraldOnContainer,
                            )
                        }
                    }
                }
            }
        }

        // Expenses list
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isBn) "দৈনিক খরচের তালিকা" else "Daily Expense Log",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        }
        when (expensesState) {
            is UiState.Loading -> item { LoadingCenter(if (isBn) "লোড হচ্ছে…" else "Loading…") }
            is UiState.Error -> item { ErrorBanner(expensesState.message) }
            is UiState.Success -> {
                if (expensesState.data.isEmpty()) {
                    item {
                        Text(
                            text = if (isBn) "এখনো কোনো খরচ যুক্ত করা হয়নি।" else "No expenses recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(expensesState.data, key = { it.id }) { exp ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exp.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                    Text(
                                        text = "${exp.category} • ${ReminderActions.formatShortDate(exp.dateMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = formatCurrency(exp.amount, shop.currencySymbol),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = CoralOnContainer,
                                )
                                IconButton(onClick = { onEditExpense(exp) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteExpense(exp) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = CoralOnContainer, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LowStockPartsTabContent(
    shop: Shop,
    lowStockProducts: List<Product>,
    isBn: Boolean,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = AmberContainer,
                border = BorderStroke(1.dp, AmberGuarantee.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberGuarantee)
                    Text(
                        text = if (isBn) {
                            "যেসব পার্টস বা পণ্যের স্টক ৩ বা তার কম আছে সেগুলো এখানে দেখাবে। স্টক আপডেট করতে মূল 'পণ্য' ট্যাবে যান।"
                        } else {
                            "Read-only alert for items with stock ≤ 3. Update quantities in your main Products tab."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberOnContainer,
                    )
                }
            }
        }
        if (lowStockProducts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Inventory2,
                    title = if (isBn) "সব স্টক ঠিক আছে!" else "All stock levels look good!",
                    subtitle = if (isBn) "বর্তমানে কোনো পণ্য লো-স্টকে নেই।" else "No products or parts have stock ≤ 3.",
                )
            }
        } else {
            items(lowStockProducts, key = { it.id }) { p ->
                val isOut = p.stockQty <= 0L
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (isOut) CoralOnContainer.copy(alpha = 0.4f) else AmberGuarantee.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = "${p.category} • ${formatCurrency(p.buyPrice, shop.currencySymbol)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(
                            label = if (isOut) {
                                if (isBn) "স্টক শেষ (0)" else "OUT (0)"
                            } else {
                                if (isBn) "বাকি: ${p.stockQty} ${p.unit}" else "Qty: ${p.stockQty} ${p.unit}"
                            },
                            containerColor = if (isOut) CoralContainer else AmberContainer,
                            contentColor = if (isOut) CoralOnContainer else AmberOnContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatCard(
    label: String,
    value: String,
    color: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.85f), maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = color,
                maxLines = 1,
            )
        }
    }
}
