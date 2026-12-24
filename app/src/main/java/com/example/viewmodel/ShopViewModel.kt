package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Customer
import com.example.data.LedgerEntry
import com.example.data.LedgerEntryType
import com.example.data.Product
import com.example.data.ReminderChannel
import com.example.data.ReminderLanguage
import com.example.data.Shop
import com.example.data.ShopRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WarrantySale
import com.example.data.WarrantyUrgency
import com.example.data.friendlyMessage
import com.example.util.ReminderActions
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShopSummaryStats(
    val totalProducts: Int = 0,
    val lowStockCount: Int = 0,
    val totalStockValue: Double = 0.0,
    val totalCustomers: Int = 0,
    val totalCustomerDue: Double = 0.0,
    val totalSalesRevenue: Double = 0.0,
    val expiringSoonCount: Int = 0,
    val expiredCount: Int = 0,
    val activeWarrantyCount: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ShopViewModel(
    private val repository: ShopRepository,
    val currentUser: FirebaseUser,
) : ViewModel() {

    private val uid: String = currentUser.uid
    private val emailLower: String = currentUser.email.orEmpty().trim().lowercase()

    private val _selectedShopId = MutableStateFlow<String?>(null)
    val selectedShopId: StateFlow<String?> = _selectedShopId.asStateFlow()

    private val _reminderLanguage = MutableStateFlow(ReminderLanguage.BANGLISH)
    val reminderLanguage: StateFlow<ReminderLanguage> = _reminderLanguage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var hasNotifiedSummaryForShop: String? = null

    init {
        viewModelScope.launch {
            repository.upsertUserProfile(currentUser).onFailure { err ->
                Log.w(TAG, "Profile sync warning: ${err.message}")
            }
        }
    }

    private fun <T> unwrapFirestoreError(
        error: Throwable,
        fallback: String,
    ): UiState<T>? {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return null
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return UiState.Error(rootError.friendlyMessage(fallback))
    }

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(uid)
        .catch { error ->
            if (unwrapFirestoreError<UserProfile>(error, "Profile load failed") == null) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val joinedShopsState: StateFlow<UiState<List<Shop>>> = repository.observeJoinedShops(uid)
        .map<List<Shop>, UiState<List<Shop>>> { UiState.Success(it) }
        .catch { error ->
            val errState = unwrapFirestoreError<List<Shop>>(error, "Failed to load your shops")
                ?: throw error
            emit(errState)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val invitedShops: StateFlow<List<Shop>> = repository.observeInvitedShops(uid, emailLower)
        .catch { error ->
            if (unwrapFirestoreError<List<Shop>>(error, "Invite check failed") == null) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val pendingInvites: StateFlow<List<Shop>> = combine(joinedShopsState, invitedShops) { joinedState, invited ->
        val joinedIds = (joinedState as? UiState.Success)?.data?.map { it.id }?.toSet().orEmpty()
        invited.filter { it.id !in joinedIds && uid !in it.memberUids }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activeShop: StateFlow<Shop?> = combine(
        joinedShopsState,
        userProfile,
        _selectedShopId
    ) { joinedState, profile, pickedId ->
        val shops = (joinedState as? UiState.Success)?.data.orEmpty()
        when {
            shops.isEmpty() -> null
            pickedId != null -> shops.firstOrNull { it.id == pickedId } ?: shops.first()
            !profile?.activeShopId.isNullOrBlank() ->
                shops.firstOrNull { it.id == profile?.activeShopId } ?: shops.first()
            else -> shops.first()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val productsState: StateFlow<UiState<List<Product>>> = activeShop
        .flatMapLatest { shop ->
            if (shop == null) flowOf(UiState.Success(emptyList()))
            else repository.observeProducts(shop, uid, emailLower)
                .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
                .catch { error ->
                    val errState = unwrapFirestoreError<List<Product>>(error, "Failed to load products")
                        ?: throw error
                    emit(errState)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val customersState: StateFlow<UiState<List<Customer>>> = activeShop
        .flatMapLatest { shop ->
            if (shop == null) flowOf(UiState.Success(emptyList()))
            else repository.observeCustomers(shop, uid, emailLower)
                .map<List<Customer>, UiState<List<Customer>>> { UiState.Success(it) }
                .catch { error ->
                    val errState = unwrapFirestoreError<List<Customer>>(error, "Failed to load customers")
                        ?: throw error
                    emit(errState)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val salesState: StateFlow<UiState<List<WarrantySale>>> = activeShop
        .flatMapLatest { shop ->
            if (shop == null) flowOf(UiState.Success(emptyList()))
            else repository.observeSales(shop, uid, emailLower)
                .map<List<WarrantySale>, UiState<List<WarrantySale>>> { UiState.Success(it) }
                .catch { error ->
                    val errState = unwrapFirestoreError<List<WarrantySale>>(error, "Failed to load warranties")
                        ?: throw error
                    emit(errState)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val ledgerState: StateFlow<UiState<List<LedgerEntry>>> = activeShop
        .flatMapLatest { shop ->
            if (shop == null) flowOf(UiState.Success(emptyList()))
            else repository.observeLedger(shop, uid, emailLower)
                .map<List<LedgerEntry>, UiState<List<LedgerEntry>>> { UiState.Success(it) }
                .catch { error ->
                    val errState = unwrapFirestoreError<List<LedgerEntry>>(error, "Failed to load ledger")
                        ?: throw error
                    emit(errState)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val summaryStats: StateFlow<ShopSummaryStats> = combine(
        productsState,
        customersState,
        salesState
    ) { prodState, custState, saleState ->
        val products = (prodState as? UiState.Success)?.data.orEmpty()
        val customers = (custState as? UiState.Success)?.data.orEmpty()
        val sales = (saleState as? UiState.Success)?.data.orEmpty()
        val now = System.currentTimeMillis()
        ShopSummaryStats(
            totalProducts = products.size,
            lowStockCount = products.count { it.stockQty <= 3L },
            totalStockValue = products.sumOf { it.sellPrice * it.stockQty },
            totalCustomers = customers.size,
            totalCustomerDue = customers.sumOf { it.dueAmount },
            totalSalesRevenue = sales.sumOf { it.totalAmount },
            expiringSoonCount = sales.count { it.urgency(now) == WarrantyUrgency.EXPIRING_SOON },
            expiredCount = sales.count { it.urgency(now) == WarrantyUrgency.EXPIRED },
            activeWarrantyCount = sales.count {
                val u = it.urgency(now)
                u == WarrantyUrgency.ACTIVE || u == WarrantyUrgency.EXPIRING_SOON
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ShopSummaryStats())

    fun maybePostInitialAlert(context: Context) {
        val shop = activeShop.value ?: return
        val stats = summaryStats.value
        if (hasNotifiedSummaryForShop == shop.id) return
        if (stats.expiringSoonCount > 0) {
            hasNotifiedSummaryForShop = shop.id
            ReminderActions.showWarrantySummaryNotification(
                context = context,
                shopName = shop.name,
                expiringCount = stats.expiringSoonCount,
                expiredCount = stats.expiredCount,
            )
        }
    }

    fun selectShop(shopId: String) {
        _selectedShopId.value = shopId
        viewModelScope.launch { repository.setActiveShopId(shopId) }
    }

    fun setReminderLanguage(lang: ReminderLanguage) {
        _reminderLanguage.value = lang
    }

    fun createShop(name: String, phone: String, address: String, defaultReminderDays: Long) {
        launchAction("Shop created & backed up to cloud!") {
            repository.createShop(name, phone, address, defaultReminderDays).onSuccess { newId ->
                _selectedShopId.value = newId
            }.map { }
        }
    }

    fun updateShop(name: String, phone: String, address: String, defaultReminderDays: Long) {
        val shop = activeShop.value ?: return
        launchAction("Shop settings saved.") {
            repository.updateShopDetails(shop, name, phone, address, defaultReminderDays)
        }
    }

    fun acceptInvite(shop: Shop) {
        launchAction("Joined ${shop.name}!") {
            repository.acceptShopInvite(shop).onSuccess {
                _selectedShopId.value = shop.id
            }
        }
    }

    fun inviteStaff(email: String) {
        val shop = activeShop.value ?: return
        launchAction("Staff invited! They can now sign in with this Gmail.") {
            repository.addStaffEmail(shop, email)
        }
    }

    fun removeStaff(email: String) {
        val shop = activeShop.value ?: return
        launchAction("Removed $email from staff access.") {
            repository.removeStaffEmail(shop, email)
        }
    }

    fun saveProduct(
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
    ) {
        val shop = activeShop.value ?: return
        val msg = if (existingId.isNullOrBlank()) "Product added & backed up!" else "Product updated!"
        launchAction(msg) {
            repository.saveProduct(
                shop, existingId, name, category, sku,
                buyPrice, sellPrice, stockQty, warrantyMonths, guaranteeMonths, unit, notes
            )
        }
    }

    fun deleteProduct(productId: String) {
        val shop = activeShop.value ?: return
        launchAction("Product deleted.") {
            repository.deleteProduct(shop, productId)
        }
    }

    fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String,
        address: String,
        initialDue: Double,
        notes: String,
    ) {
        val shop = activeShop.value ?: return
        val msg = if (existingId.isNullOrBlank()) "Customer added!" else "Customer updated!"
        launchAction(msg) {
            repository.saveCustomer(shop, existingId, name, phone, address, initialDue, notes).map { }
        }
    }

    fun deleteCustomer(customerId: String) {
        val shop = activeShop.value ?: return
        launchAction("Customer removed.") {
            repository.deleteCustomer(shop, customerId)
        }
    }

    fun recordLedgerEntry(customer: Customer, type: LedgerEntryType, amount: Double, note: String) {
        val shop = activeShop.value ?: return
        val msg = if (type == LedgerEntryType.PAYMENT) "Payment recorded!" else "Due added!"
        launchAction(msg) {
            repository.recordCustomerLedgerEntry(shop, customer, type, amount, note)
        }
    }

    fun recordSale(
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
    ) {
        val shop = activeShop.value ?: return
        launchAction("Sale & warranty saved to cloud!") {
            repository.recordWarrantySale(
                shop, customer, product, customProductName, serialOrImei,
                quantity, unitPrice, paidAmount, warrantyMonths, guaranteeMonths,
                purchaseDateMillis, reminderDaysBefore, notes
            )
        }
    }

    fun recordSaleWithNewCustomer(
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
    ) {
        val shop = activeShop.value ?: return
        launchAction("New customer & sale saved to cloud!") {
            val custResult = repository.saveCustomer(
                shop = shop,
                existingId = null,
                name = newCustomerName,
                phone = newCustomerPhone,
                address = newCustomerAddress,
                initialDue = 0.0,
                notes = "",
            )
            val newId = custResult.getOrElse { return@launchAction Result.failure(it) }
            val createdCustomer = Customer(
                id = newId,
                shopId = shop.id,
                ownerId = shop.ownerId,
                memberUids = shop.memberUids,
                staffEmails = shop.staffEmails,
                name = newCustomerName.trim().take(80),
                phone = newCustomerPhone.trim().take(25),
                address = newCustomerAddress.trim().take(160),
                dueAmount = 0.0,
                totalPurchased = 0.0,
            )
            repository.recordWarrantySale(
                shop, createdCustomer, product, customProductName, serialOrImei,
                quantity, unitPrice, paidAmount, warrantyMonths, guaranteeMonths,
                purchaseDateMillis, reminderDaysBefore, notes
            )
        }
    }

    fun markReminderSent(saleId: String, channel: ReminderChannel) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.markReminderSent(shop, saleId, channel)
                .onSuccess { _events.tryEmit("Marked reminded via ${channel.label}.") }
                .onFailure { _events.tryEmit(it.friendlyMessage()) }
        }
    }

    fun deleteSale(saleId: String) {
        val shop = activeShop.value ?: return
        launchAction("Warranty record deleted.") {
            repository.deleteSale(shop, saleId)
        }
    }

    fun buildBackupJsonOrNull(): String? {
        val shop = activeShop.value ?: return null
        val products = (productsState.value as? UiState.Success)?.data.orEmpty()
        val customers = (customersState.value as? UiState.Success)?.data.orEmpty()
        val sales = (salesState.value as? UiState.Success)?.data.orEmpty()
        val ledger = (ledgerState.value as? UiState.Success)?.data.orEmpty()
        return repository.buildBackupJson(shop, products, customers, sales, ledger)
    }

    private fun launchAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block()
                    .onSuccess { _events.tryEmit(successMessage) }
                    .onFailure { _events.tryEmit(it.friendlyMessage()) }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isBusy.value = false
            }
        }
    }

    companion object {
        private const val TAG = "ShopViewModel"
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
