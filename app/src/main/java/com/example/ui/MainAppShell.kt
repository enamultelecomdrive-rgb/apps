package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutUser
import com.example.data.ReminderChannel
import com.example.data.ServicingRepository
import com.example.data.ShopRepository
import com.example.data.UiState
import com.example.data.WarrantySale
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingCenter
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BrandSplashScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NewSaleDialog
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ServicingHubScreen
import com.example.ui.screens.ShopSetupScreen
import com.example.ui.screens.StaffBackupScreen
import com.example.ui.screens.WarrantyScreen
import com.example.viewmodel.ServicingViewModel
import com.example.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("dashboard", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    PRODUCTS("products", R.string.nav_products, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    CUSTOMERS("customers", R.string.nav_customers, Icons.Rounded.People, Icons.Outlined.PeopleOutline),
    WARRANTY("warranty", R.string.nav_warranty, Icons.Rounded.VerifiedUser, Icons.Outlined.VerifiedUser),
    STAFF("staff_backup", R.string.nav_staff, Icons.Rounded.CloudDone, Icons.Outlined.CloudDone),
}

@Composable
fun AppNavigation() {
    var showSplash by remember { mutableStateOf(true) }
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    if (showSplash) {
        BrandSplashScreen(onFinished = { showSplash = false })
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedAppRoot(user = user)
        }
    }
}

@Composable
private fun AuthenticatedAppRoot(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val shopViewModel: ShopViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ShopViewModel(ShopRepository(db), user)
            }
        }
    )

    val servicingViewModel: ServicingViewModel = viewModel(
        key = "${user.uid}_servicing",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ServicingViewModel(ServicingRepository(db), user)
            }
        }
    )

    val joinedShopsState by shopViewModel.joinedShopsState.collectAsStateWithLifecycle()
    val pendingInvites by shopViewModel.pendingInvites.collectAsStateWithLifecycle()
    val activeShop by shopViewModel.activeShop.collectAsStateWithLifecycle()
    val productsState by shopViewModel.productsState.collectAsStateWithLifecycle()
    val customersState by shopViewModel.customersState.collectAsStateWithLifecycle()
    val salesState by shopViewModel.salesState.collectAsStateWithLifecycle()
    val ledgerState by shopViewModel.ledgerState.collectAsStateWithLifecycle()
    val stats by shopViewModel.summaryStats.collectAsStateWithLifecycle()
    val servicingSummary by servicingViewModel.summary.collectAsStateWithLifecycle()
    val reminderLang by shopViewModel.reminderLanguage.collectAsStateWithLifecycle()
    val isBusy by shopViewModel.isBusy.collectAsStateWithLifecycle()

    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showServicingHub by remember { mutableStateOf(false) }
    var showNewSaleDialog by remember { mutableStateOf(false) }
    var pendingReminder by remember { mutableStateOf<Pair<WarrantySale, ReminderChannel>?>(null) }

    LaunchedEffect(strings.language) {
        shopViewModel.setReminderLanguage(strings.language.defaultReminderLanguage())
    }

    LaunchedEffect(shopViewModel) {
        shopViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(activeShop?.id, stats.expiringSoonCount) {
        if (stats.expiringSoonCount > 0) {
            shopViewModel.maybePostInitialAlert(context)
        }
    }

    val handleSignOut: () -> Unit = {
        signOutUser(credentialManager, scope)
    }

    when (val shopsState = joinedShopsState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center,
            ) {
                LoadingCenter(strings.syncingCloud)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                ErrorBanner(shopsState.message)
            }
        }

        is UiState.Success -> {
            val shop = activeShop
            if (shop == null) {
                ShopSetupScreen(
                    userEmail = user.email.orEmpty(),
                    pendingInvites = pendingInvites,
                    isBusy = isBusy,
                    onCreateShop = shopViewModel::createShop,
                    onAcceptInvite = shopViewModel::acceptInvite,
                    onSignOut = handleSignOut,
                )
            } else {
                val products = (productsState as? UiState.Success)?.data.orEmpty()
                val customers = (customersState as? UiState.Success)?.data.orEmpty()
                val sales = (salesState as? UiState.Success)?.data.orEmpty()
                val ledger = (ledgerState as? UiState.Success)?.data.orEmpty()
                val isOwner = shop.ownedBy(user.uid)

                LaunchedEffect(shop.id, shop.staffEmails) {
                    servicingViewModel.attachShop(shop)
                }

                if (showServicingHub) {
                    ServicingHubScreen(
                        shop = shop,
                        products = products,
                        servicingViewModel = servicingViewModel,
                        onBack = { showServicingHub = false },
                    )
                } else {

                if (currentTab != AppTab.HOME) {
                    BackHandler { currentTab = AppTab.HOME }
                }

                if (showNewSaleDialog) {
                    NewSaleDialog(
                        shop = shop,
                        customers = customers,
                        products = products,
                        onDismiss = { showNewSaleDialog = false },
                        onQuickAddCustomer = { currentTab = AppTab.CUSTOMERS },
                        onSaveSale = shopViewModel::recordSale,
                        onSaveSaleWithNewCustomer = shopViewModel::recordSaleWithNewCustomer,
                    )
                }

                val alertBadgeCount = stats.expiringSoonCount

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        floatingActionButton = {
                            if (currentTab == AppTab.HOME || currentTab == AppTab.WARRANTY) {
                                ExtendedFloatingActionButton(
                                    onClick = { showNewSaleDialog = true },
                                    icon = { Icon(Icons.Rounded.AddShoppingCart, contentDescription = null) },
                                    text = { Text(strings.newSaleFab) },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("fab_new_sale"),
                                )
                            }
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar {
                                    AppTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        val tabLabel = when (tab) {
                                            AppTab.HOME -> strings.navHome
                                            AppTab.PRODUCTS -> strings.navProducts
                                            AppTab.CUSTOMERS -> strings.navCustomers
                                            AppTab.WARRANTY -> strings.navWarranty
                                            AppTab.STAFF -> strings.navBackup
                                        }
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            modifier = Modifier.testTag("nav_${tab.route}"),
                                            icon = {
                                                BadgedBox(
                                                    badge = {
                                                        if (tab == AppTab.WARRANTY && alertBadgeCount > 0) {
                                                            Badge { Text(alertBadgeCount.coerceAtMost(99).toString()) }
                                                        } else if (tab == AppTab.STAFF && pendingInvites.isNotEmpty()) {
                                                            Badge { Text(pendingInvites.size.toString()) }
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tabLabel,
                                                    )
                                                }
                                            },
                                            label = { Text(tabLabel, maxLines = 1) },
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useNavRail) {
                                NavigationRail {
                                    AppTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        val tabLabel = when (tab) {
                                            AppTab.HOME -> strings.navHome
                                            AppTab.PRODUCTS -> strings.navProducts
                                            AppTab.CUSTOMERS -> strings.navCustomers
                                            AppTab.WARRANTY -> strings.navWarranty
                                            AppTab.STAFF -> strings.navBackup
                                        }
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                BadgedBox(
                                                    badge = {
                                                        if (tab == AppTab.WARRANTY && alertBadgeCount > 0) {
                                                            Badge { Text(alertBadgeCount.coerceAtMost(99).toString()) }
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tabLabel,
                                                    )
                                                }
                                            },
                                            label = { Text(tabLabel) },
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier.weight(1f).fillMaxSize(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                                    Crossfade(targetState = currentTab, label = "tab_crossfade") { tab ->
                                        when (tab) {
                                            AppTab.HOME -> DashboardScreen(
                                                shop = shop,
                                                isOwner = isOwner,
                                                stats = stats,
                                                sales = sales,
                                                pendingInvitesCount = pendingInvites.size,
                                                onOpenNewSale = { showNewSaleDialog = true },
                                                onGoToProducts = { currentTab = AppTab.PRODUCTS },
                                                onGoToCustomers = { currentTab = AppTab.CUSTOMERS },
                                                onGoToWarranties = { currentTab = AppTab.WARRANTY },
                                                onGoToStaff = { currentTab = AppTab.STAFF },
                                                onSendReminder = { sale, isWhatsApp ->
                                                    pendingReminder = sale to if (isWhatsApp) ReminderChannel.WHATSAPP else ReminderChannel.SMS
                                                    currentTab = AppTab.WARRANTY
                                                },
                                                activeRepairJobsCount = servicingSummary.activeJobCount,
                                                readyRepairJobsCount = servicingSummary.readyJobCount,
                                                lowStockPartsCount = products.count { it.stockQty <= 3L },
                                                onOpenServicingHub = { showServicingHub = true },
                                            )

                                            AppTab.PRODUCTS -> ProductsScreen(
                                                shop = shop,
                                                products = products,
                                                onSaveProduct = shopViewModel::saveProduct,
                                                onDeleteProduct = shopViewModel::deleteProduct,
                                            )

                                            AppTab.CUSTOMERS -> CustomersScreen(
                                                shop = shop,
                                                customers = customers,
                                                sales = sales,
                                                ledger = ledger,
                                                onSaveCustomer = shopViewModel::saveCustomer,
                                                onDeleteCustomer = shopViewModel::deleteCustomer,
                                                onRecordLedger = shopViewModel::recordLedgerEntry,
                                            )

                                            AppTab.WARRANTY -> WarrantyScreen(
                                                shop = shop,
                                                sales = sales,
                                                selectedLanguage = reminderLang,
                                                onLanguageChange = shopViewModel::setReminderLanguage,
                                                onOpenNewSale = { showNewSaleDialog = true },
                                                onMarkReminded = shopViewModel::markReminderSent,
                                                onDeleteSale = shopViewModel::deleteSale,
                                                pendingReminderSale = pendingReminder,
                                                onRequestReminder = { sale, ch -> pendingReminder = sale to ch },
                                                onClearPendingReminder = { pendingReminder = null },
                                            )

                                            AppTab.STAFF -> StaffBackupScreen(
                                                currentEmail = user.email.orEmpty(),
                                                activeShop = shop,
                                                isOwner = isOwner,
                                                allShops = shopsState.data,
                                                pendingInvites = pendingInvites,
                                                products = products,
                                                customers = customers,
                                                sales = sales,
                                                stats = stats,
                                                onSelectShop = shopViewModel::selectShop,
                                                onCreateNewShop = shopViewModel::createShop,
                                                onUpdateShop = shopViewModel::updateShop,
                                                onAcceptInvite = shopViewModel::acceptInvite,
                                                onInviteStaff = shopViewModel::inviteStaff,
                                                onRemoveStaff = shopViewModel::removeStaff,
                                                onBuildBackupJson = shopViewModel::buildBackupJsonOrNull,
                                                onShowMessage = { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                },
                                                onSignOut = handleSignOut,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
