package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class ShopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUser(): FirebaseUser =
        auth.currentUser
            ?: throw IllegalStateException("Please sign in with Google before accessing cloud data.")

    private fun requireUserId(): String = requireUser().uid

    private fun currentEmailLower(): String = requireUser().email.orEmpty().trim().lowercase()

    private fun <T> Flow<T>.logFirestoreErrors(path: String, op: OperationType, uid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- USER PROFILE ---

    suspend fun upsertUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            val email = user.email.orEmpty().trim().lowercase().ifBlank { "user@gmail.com" }
            val displayName = user.displayName?.trim()?.take(80).takeIf { !it.isNullOrBlank() }
                ?: email.substringBefore("@").take(80).ifBlank { "Shop User" }
            val photoUrl = user.photoUrl?.toString()?.take(500)

            if (!snapshot.exists()) {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "email" to email.take(120),
                    "displayName" to displayName,
                    "photoUrl" to photoUrl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "email" to email.take(120),
                    "displayName" to displayName,
                    "photoUrl" to photoUrl,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setActiveShopId(shopId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "activeShopId" to shopId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(path, OperationType.GET, userId)
        )
    }

    // --- SHOPS & MULTI-STAFF ---

    fun observeJoinedShops(userId: String): Flow<List<Shop>> = flow {
        val path = "shops"
        emitAll(
            db.collection("shops")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Shop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(path, OperationType.LIST, userId)
        )
    }

    fun observeInvitedShops(userId: String, emailLower: String): Flow<List<Shop>> = flow {
        if (emailLower.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "shops"
        emitAll(
            db.collection("shops")
                .whereArrayContains("staffEmails", emailLower)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Shop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(path, OperationType.LIST, userId)
        )
    }

    suspend fun createShop(
        name: String,
        phone: String,
        address: String,
        defaultReminderDays: Long,
    ): Result<String> {
        var path = "shops"
        return try {
            val user = requireUser()
            val uid = user.uid
            val email = currentEmailLower().ifBlank { "owner@gmail.com" }
            val cleanName = name.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 80) { "Shop name must be 1 to 80 characters." }

            val docRef = db.collection("shops").document()
            path = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "ownerEmail" to email.take(120),
                "name" to cleanName,
                "phone" to phone.trim().take(30),
                "address" to address.trim().take(160),
                "currencySymbol" to "৳",
                "defaultReminderDays" to defaultReminderDays.coerceIn(1L, 90L),
                "staffEmails" to emptyList<String>(),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            setActiveShopId(docRef.id)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateShopDetails(
        shop: Shop,
        name: String,
        phone: String,
        address: String,
        defaultReminderDays: Long,
    ): Result<Unit> {
        val path = "shops/${shop.id}"
        return try {
            val uid = requireUserId()
            check(shop.ownerId == uid) { "Only the shop owner can edit shop settings." }
            val cleanName = name.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 80) { "Shop name must be 1 to 80 characters." }

            db.collection("shops").document(shop.id).update(
                mapOf(
                    "name" to cleanName,
                    "phone" to phone.trim().take(30),
                    "address" to address.trim().take(160),
                    "defaultReminderDays" to defaultReminderDays.coerceIn(1L, 90L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptShopInvite(shop: Shop): Result<Unit> {
        val path = "shops/${shop.id}"
        return try {
            val uid = requireUserId()
            if (uid !in shop.memberUids) {
                val updatedMembers = (shop.memberUids + uid).distinct().take(25)
                db.collection("shops").document(shop.id).update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            setActiveShopId(shop.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addStaffEmail(shop: Shop, rawEmail: String): Result<Unit> {
        val path = "shops/${shop.id}"
        return try {
            val uid = requireUserId()
            check(shop.ownerId == uid) { "Only the shop owner can invite staff." }
            val email = rawEmail.trim().lowercase()
            require(email.contains("@") && email.contains(".") && email.length in 5..120) {
                "Please enter a valid Gmail address."
            }
            require(email != shop.ownerEmail.lowercase()) { "You are already the owner of this shop." }
            require(email !in shop.staffEmails) { "This Gmail is already added to your staff list." }
            require(shop.staffEmails.size < 25) { "Maximum 25 staff accounts allowed per shop." }

            val updatedEmails = (shop.staffEmails + email).distinct()
            db.collection("shops").document(shop.id).update(
                mapOf(
                    "staffEmails" to updatedEmails,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            syncAccessMetadataAcrossShop(shop.id, shop.ownerId, shop.memberUids, updatedEmails)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeStaffEmail(shop: Shop, emailToRemove: String): Result<Unit> {
        val path = "shops/${shop.id}"
        return try {
            val uid = requireUserId()
            check(shop.ownerId == uid) { "Only the shop owner can remove staff." }
            val clean = emailToRemove.trim().lowercase()
            val updatedEmails = shop.staffEmails.filter { it.lowercase() != clean }
            db.collection("shops").document(shop.id).update(
                mapOf(
                    "staffEmails" to updatedEmails,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            syncAccessMetadataAcrossShop(shop.id, shop.ownerId, shop.memberUids, updatedEmails)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncAccessMetadataAcrossShop(
        shopId: String,
        ownerId: String,
        memberUids: List<String>,
        staffEmails: List<String>,
    ) {
        val shopRef = db.collection("shops").document(shopId)
        val collections = listOf("products", "customers", "sales", "ledger", "repair_jobs", "expenses", "quick_services")
        val safeMembers = if (ownerId in memberUids) memberUids else listOf(ownerId) + memberUids
        for (col in collections) {
            val docs = shopRef.collection(col)
                .whereEqualTo("ownerId", ownerId)
                .get()
                .await()
                .documents
            docs.chunked(350).forEach { chunk ->
                val batch = db.batch()
                for (doc in chunk) {
                    val payload = if (col == "ledger") {
                        mapOf("memberUids" to safeMembers, "staffEmails" to staffEmails)
                    } else {
                        mapOf(
                            "memberUids" to safeMembers,
                            "staffEmails" to staffEmails,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    }
                    batch.update(doc.reference, payload)
                }
                batch.commit().await()
            }
        }
    }

    // --- HELPER: SUBCOLLECTION ACCESS QUERY ---

    private fun scopedQuery(shop: Shop, userId: String, emailLower: String, subcollection: String) =
        if (shop.ownerId == userId) {
            db.collection("shops").document(shop.id).collection(subcollection)
                .whereEqualTo("ownerId", userId)
        } else {
            db.collection("shops").document(shop.id).collection(subcollection)
                .whereArrayContains("staffEmails", emailLower)
        }

    // --- PRODUCTS ---

    fun observeProducts(shop: Shop, userId: String, emailLower: String): Flow<List<Product>> = flow {
        val path = "shops/${shop.id}/products"
        emitAll(
            scopedQuery(shop, userId, emailLower, "products")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(path, OperationType.LIST, userId)
        )
    }

    suspend fun saveProduct(
        shop: Shop,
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
    ): Result<Unit> {
        var path = "shops/${shop.id}/products"
        return try {
            requireUserId()
            val cleanName = name.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 100) { "Product name must be 1 to 100 characters." }
            val cleanCategory = category.trim().ifBlank { "General" }.take(50)
            val cleanUnit = unit.trim().ifBlank { "pcs" }.take(20)
            val cleanBuy = buyPrice.coerceAtLeast(0.0)
            val cleanSell = sellPrice.coerceAtLeast(0.0)
            val cleanStock = stockQty.coerceIn(0L, 1_000_000L)
            val cleanWarranty = warrantyMonths.coerceIn(0L, 120L)
            val cleanGuarantee = guaranteeMonths.coerceIn(0L, 120L)

            val colRef = db.collection("shops").document(shop.id).collection("products")
            if (existingId.isNullOrBlank()) {
                val docRef = colRef.document()
                path = docRef.path
                val payload = mapOf(
                    "shopId" to shop.id,
                    "ownerId" to shop.ownerId,
                    "memberUids" to shop.memberUids,
                    "staffEmails" to shop.staffEmails,
                    "name" to cleanName,
                    "category" to cleanCategory,
                    "sku" to sku.trim().take(60),
                    "buyPrice" to cleanBuy,
                    "sellPrice" to cleanSell,
                    "stockQty" to cleanStock,
                    "warrantyMonths" to cleanWarranty,
                    "guaranteeMonths" to cleanGuarantee,
                    "unit" to cleanUnit,
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(existingId)
                path = docRef.path
                val payload = mapOf(
                    "name" to cleanName,
                    "category" to cleanCategory,
                    "sku" to sku.trim().take(60),
                    "buyPrice" to cleanBuy,
                    "sellPrice" to cleanSell,
                    "stockQty" to cleanStock,
                    "warrantyMonths" to cleanWarranty,
                    "guaranteeMonths" to cleanGuarantee,
                    "unit" to cleanUnit,
                    "notes" to notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(shop: Shop, productId: String): Result<Unit> {
        val path = "shops/${shop.id}/products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank())
            db.collection("shops").document(shop.id).collection("products").document(productId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOMERS ---

    fun observeCustomers(shop: Shop, userId: String, emailLower: String): Flow<List<Customer>> = flow {
        val path = "shops/${shop.id}/customers"
        emitAll(
            scopedQuery(shop, userId, emailLower, "customers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(path, OperationType.LIST, userId)
        )
    }

    suspend fun saveCustomer(
        shop: Shop,
        existingId: String?,
        name: String,
        phone: String,
        address: String,
        initialDue: Double,
        notes: String,
    ): Result<String> {
        var path = "shops/${shop.id}/customers"
        return try {
            requireUserId()
            val cleanName = name.trim()
            val cleanPhone = phone.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 80) { "Customer name must be 1 to 80 characters." }
            require(cleanPhone.length in 5..25) { "Enter a valid phone number (5–25 characters)." }

            val colRef = db.collection("shops").document(shop.id).collection("customers")
            val docId = if (existingId.isNullOrBlank()) {
                val docRef = colRef.document()
                path = docRef.path
                val payload = mapOf(
                    "shopId" to shop.id,
                    "ownerId" to shop.ownerId,
                    "memberUids" to shop.memberUids,
                    "staffEmails" to shop.staffEmails,
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "address" to address.trim().take(160),
                    "dueAmount" to initialDue.coerceAtLeast(0.0),
                    "totalPurchased" to 0.0,
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                docRef.id
            } else {
                val docRef = colRef.document(existingId)
                path = docRef.path
                val payload = mapOf(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "address" to address.trim().take(160),
                    "notes" to notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(payload).await()
                existingId
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(shop: Shop, customerId: String): Result<Unit> {
        val path = "shops/${shop.id}/customers/$customerId"
        return try {
            requireUserId()
            require(customerId.isNotBlank())
            db.collection("shops").document(shop.id).collection("customers").document(customerId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCustomerLedgerEntry(
        shop: Shop,
        customer: Customer,
        entryType: LedgerEntryType,
        amount: Double,
        note: String,
    ): Result<Unit> {
        val path = "shops/${shop.id}/ledger"
        return try {
            requireUserId()
            require(amount > 0.0) { "Amount must be greater than zero." }
            val newDue = when (entryType) {
                LedgerEntryType.PAYMENT -> (customer.dueAmount - amount).coerceAtLeast(0.0)
                LedgerEntryType.DUE_ADDED -> (customer.dueAmount + amount).coerceAtLeast(0.0)
                LedgerEntryType.SALE -> customer.dueAmount
            }
            val shopRef = db.collection("shops").document(shop.id)
            val customerRef = shopRef.collection("customers").document(customer.id)
            val ledgerRef = shopRef.collection("ledger").document()

            val batch = db.batch()
            batch.update(
                customerRef,
                mapOf(
                    "dueAmount" to newDue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                ledgerRef,
                mapOf(
                    "shopId" to shop.id,
                    "ownerId" to shop.ownerId,
                    "memberUids" to shop.memberUids,
                    "staffEmails" to shop.staffEmails,
                    "customerId" to customer.id,
                    "customerName" to customer.name.take(80),
                    "entryType" to entryType.name,
                    "amount" to amount,
                    "note" to note.trim().take(300),
                    "recordedByEmail" to currentEmailLower().take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- SALES & WARRANTY / GUARANTEE TRACKING ---

    fun observeSales(shop: Shop, userId: String, emailLower: String): Flow<List<WarrantySale>> = flow {
        val path = "shops/${shop.id}/sales"
        emitAll(
            scopedQuery(shop, userId, emailLower, "sales")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WarrantySale::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.purchaseDateMillis }
                }
                .logFirestoreErrors(path, OperationType.LIST, userId)
        )
    }

    fun observeLedger(shop: Shop, userId: String, emailLower: String): Flow<List<LedgerEntry>> = flow {
        val path = "shops/${shop.id}/ledger"
        emitAll(
            scopedQuery(shop, userId, emailLower, "ledger")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(path, OperationType.LIST, userId)
        )
    }

    suspend fun recordWarrantySale(
        shop: Shop,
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
    ): Result<Unit> {
        var path = "shops/${shop.id}/sales"
        return try {
            requireUserId()
            val cleanProductName = (product?.name ?: customProductName).trim()
            require(cleanProductName.isNotEmpty() && cleanProductName.length <= 100) {
                "Product name is required."
            }
            val safeQty = quantity.coerceIn(1L, 100_000L)
            val safeUnitPrice = unitPrice.coerceAtLeast(0.0)
            val total = safeQty * safeUnitPrice
            val safePaid = paidAmount.coerceIn(0.0, total)
            val due = (total - safePaid).coerceAtLeast(0.0)
            val safeWarrantyMonths = warrantyMonths.coerceIn(0, 120)
            val safeGuaranteeMonths = guaranteeMonths.coerceIn(0, 120)
            val warrantyExpiry = addMonthsToMillis(purchaseDateMillis, safeWarrantyMonths)
            val guaranteeExpiry = addMonthsToMillis(purchaseDateMillis, safeGuaranteeMonths)

            val coverageType = when {
                safeWarrantyMonths > 0 && safeGuaranteeMonths > 0 -> CoverageType.BOTH.name
                safeWarrantyMonths > 0 -> CoverageType.WARRANTY.name
                safeGuaranteeMonths > 0 -> CoverageType.GUARANTEE.name
                else -> CoverageType.NONE.name
            }

            val shopRef = db.collection("shops").document(shop.id)
            val saleRef = shopRef.collection("sales").document()
            path = saleRef.path
            val customerRef = shopRef.collection("customers").document(customer.id)
            val ledgerRef = shopRef.collection("ledger").document()

            val batch = db.batch()
            batch.set(
                saleRef,
                mapOf(
                    "shopId" to shop.id,
                    "ownerId" to shop.ownerId,
                    "memberUids" to shop.memberUids,
                    "staffEmails" to shop.staffEmails,
                    "customerId" to customer.id,
                    "customerName" to customer.name.take(80),
                    "customerPhone" to customer.phone.take(25),
                    "productId" to (product?.id ?: ""),
                    "productName" to cleanProductName,
                    "serialOrImei" to serialOrImei.trim().take(80),
                    "quantity" to safeQty,
                    "unitPrice" to safeUnitPrice,
                    "totalAmount" to total,
                    "paidAmount" to safePaid,
                    "dueAmount" to due,
                    "coverageType" to coverageType,
                    "warrantyMonths" to safeWarrantyMonths.toLong(),
                    "guaranteeMonths" to safeGuaranteeMonths.toLong(),
                    "purchaseDateMillis" to purchaseDateMillis.coerceAtLeast(0L),
                    "warrantyExpiryMillis" to warrantyExpiry.coerceAtLeast(0L),
                    "guaranteeExpiryMillis" to guaranteeExpiry.coerceAtLeast(0L),
                    "reminderDaysBefore" to reminderDaysBefore.coerceIn(1L, 90L),
                    "reminderSent" to false,
                    "lastRemindedAtMillis" to 0L,
                    "lastReminderChannel" to "",
                    "notes" to notes.trim().take(300),
                    "recordedByEmail" to currentEmailLower().take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Update customer purchase & due balances
            batch.update(
                customerRef,
                mapOf(
                    "totalPurchased" to (customer.totalPurchased + total),
                    "dueAmount" to (customer.dueAmount + due),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Decrement inventory stock if linked to a catalog product
            if (product != null && product.id.isNotBlank()) {
                val productRef = shopRef.collection("products").document(product.id)
                val updatedStock = (product.stockQty - safeQty).coerceAtLeast(0L)
                batch.update(
                    productRef,
                    mapOf(
                        "stockQty" to updatedStock,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            // Record ledger trail
            batch.set(
                ledgerRef,
                mapOf(
                    "shopId" to shop.id,
                    "ownerId" to shop.ownerId,
                    "memberUids" to shop.memberUids,
                    "staffEmails" to shop.staffEmails,
                    "customerId" to customer.id,
                    "customerName" to customer.name.take(80),
                    "entryType" to LedgerEntryType.SALE.name,
                    "amount" to total,
                    "note" to buildString {
                        append(cleanProductName)
                        append(" x$safeQty")
                        if (due > 0.0) append(" (Due: ৳${due.toLong()})")
                    }.take(300),
                    "recordedByEmail" to currentEmailLower().take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markReminderSent(
        shop: Shop,
        saleId: String,
        channel: ReminderChannel,
    ): Result<Unit> {
        val path = "shops/${shop.id}/sales/$saleId"
        return try {
            requireUserId()
            require(saleId.isNotBlank())
            db.collection("shops").document(shop.id).collection("sales").document(saleId).update(
                mapOf(
                    "reminderSent" to true,
                    "lastRemindedAtMillis" to System.currentTimeMillis(),
                    "lastReminderChannel" to channel.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSale(shop: Shop, saleId: String): Result<Unit> {
        val path = "shops/${shop.id}/sales/$saleId"
        return try {
            requireUserId()
            require(saleId.isNotBlank())
            db.collection("shops").document(shop.id).collection("sales").document(saleId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- JSON BACKUP EXPORT ---

    fun buildBackupJson(
        shop: Shop,
        products: List<Product>,
        customers: List<Customer>,
        sales: List<WarrantySale>,
        ledger: List<LedgerEntry>,
    ): String {
        val root = JSONObject().apply {
            put("app", "Enamul Telecom")
            put("exportedAtMillis", System.currentTimeMillis())
            put("shop", JSONObject().apply {
                put("name", shop.name)
                put("ownerEmail", shop.ownerEmail)
                put("phone", shop.phone)
                put("address", shop.address)
                put("currencySymbol", shop.currencySymbol)
                put("defaultReminderDays", shop.defaultReminderDays)
                put("staffEmails", JSONArray(shop.staffEmails))
            })
            put("products", JSONArray().apply {
                products.forEach { p ->
                    put(JSONObject().apply {
                        put("name", p.name)
                        put("category", p.category)
                        put("sku", p.sku)
                        put("buyPrice", p.buyPrice)
                        put("sellPrice", p.sellPrice)
                        put("stockQty", p.stockQty)
                        put("warrantyMonths", p.warrantyMonths)
                        put("guaranteeMonths", p.guaranteeMonths)
                        put("unit", p.unit)
                        put("notes", p.notes)
                    })
                }
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name)
                        put("phone", c.phone)
                        put("address", c.address)
                        put("dueAmount", c.dueAmount)
                        put("totalPurchased", c.totalPurchased)
                        put("notes", c.notes)
                    })
                }
            })
            put("warrantySales", JSONArray().apply {
                sales.forEach { s ->
                    put(JSONObject().apply {
                        put("customerName", s.customerName)
                        put("customerPhone", s.customerPhone)
                        put("productName", s.productName)
                        put("serialOrImei", s.serialOrImei)
                        put("quantity", s.quantity)
                        put("totalAmount", s.totalAmount)
                        put("paidAmount", s.paidAmount)
                        put("dueAmount", s.dueAmount)
                        put("coverageType", s.coverageType)
                        put("warrantyMonths", s.warrantyMonths)
                        put("guaranteeMonths", s.guaranteeMonths)
                        put("purchaseDateMillis", s.purchaseDateMillis)
                        put("warrantyExpiryMillis", s.warrantyExpiryMillis)
                        put("guaranteeExpiryMillis", s.guaranteeExpiryMillis)
                        put("reminderSent", s.reminderSent)
                        put("lastReminderChannel", s.lastReminderChannel)
                    })
                }
            })
            put("ledgerCount", ledger.size)
        }
        return root.toString(2)
    }
}
