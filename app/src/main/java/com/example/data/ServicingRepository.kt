package com.example.data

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

class ServicingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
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

    private fun scopedQuery(shop: Shop, userId: String, emailLower: String, subcollection: String) =
        if (shop.ownerId == userId) {
            db.collection("shops").document(shop.id).collection(subcollection)
                .whereEqualTo("ownerId", userId)
        } else {
            db.collection("shops").document(shop.id).collection(subcollection)
                .whereArrayContains("staffEmails", emailLower)
        }

    // --- REPAIR JOBS ---

    fun observeRepairJobs(shop: Shop, userId: String, emailLower: String): Flow<List<RepairJob>> = flow {
        val path = "shops/${shop.id}/repair_jobs"
        emitAll(
            scopedQuery(shop, userId, emailLower, "repair_jobs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(RepairJob::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.receivedAtMillis }
                }
                .logFirestoreErrors(path, OperationType.LIST, userId)
        )
    }

    suspend fun saveRepairJob(
        shop: Shop,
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
    ): Result<String> {
        var path = "shops/${shop.id}/repair_jobs"
        return try {
            requireUserId()
            val email = currentEmailLower().take(120)
            val cleanCustomer = customerName.trim().take(80)
            val cleanPhone = customerPhone.trim().take(25)
            val cleanModel = deviceModel.trim().take(80)
            val cleanProblemType = problemType.trim().ifBlank { "Other" }.take(50)
            require(cleanCustomer.isNotEmpty()) { "Customer name is required." }
            require(cleanPhone.length >= 5) { "Valid phone number is required." }
            require(cleanModel.isNotEmpty()) { "Device model is required." }

            val safeEst = estimatedCost.coerceAtLeast(0.0)
            val safeParts = partsCost.coerceAtLeast(0.0)
            val safeAdv = advancePaid.coerceAtLeast(0.0)
            val safeDue = (safeEst - safeAdv).coerceAtLeast(0.0)
            val cleanDelivery = deliveryDateMillis.coerceAtLeast(0L)
            val colRef = db.collection("shops").document(shop.id).collection("repair_jobs")

            if (existingId.isNullOrBlank()) {
                val docRef = colRef.document()
                path = docRef.path
                val safeMembers = if (shop.ownerId in shop.memberUids) shop.memberUids else listOf(shop.ownerId) + shop.memberUids
                val cleanJobNo = jobNumber.trim().ifBlank { "ET-${System.currentTimeMillis() % 100000}" }.take(30)
                val payload = mapOf(
                    "shopId" to shop.id,
                    "ownerId" to shop.ownerId,
                    "memberUids" to safeMembers,
                    "staffEmails" to shop.staffEmails,
                    "jobNumber" to cleanJobNo,
                    "customerName" to cleanCustomer,
                    "customerPhone" to cleanPhone,
                    "deviceModel" to cleanModel,
                    "imei" to imei.trim().take(40),
                    "problemType" to cleanProblemType,
                    "problemDesc" to problemDesc.trim().take(300),
                    "lockInfo" to lockInfo.trim().take(60),
                    "accessoriesReceived" to accessoriesReceived.trim().take(160),
                    "estimatedCost" to safeEst,
                    "partsCost" to safeParts,
                    "advancePaid" to safeAdv,
                    "dueAmount" to safeDue,
                    "status" to status.name,
                    "technicianName" to technicianName.trim().take(60),
                    "receivedAtMillis" to System.currentTimeMillis(),
                    "deliveryDateMillis" to cleanDelivery,
                    "notes" to notes.trim().take(300),
                    "recordedByEmail" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = colRef.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "customerName" to cleanCustomer,
                        "customerPhone" to cleanPhone,
                        "deviceModel" to cleanModel,
                        "imei" to imei.trim().take(40),
                        "problemType" to cleanProblemType,
                        "problemDesc" to problemDesc.trim().take(300),
                        "lockInfo" to lockInfo.trim().take(60),
                        "accessoriesReceived" to accessoriesReceived.trim().take(160),
                        "estimatedCost" to safeEst,
                        "partsCost" to safeParts,
                        "advancePaid" to safeAdv,
                        "dueAmount" to safeDue,
                        "status" to status.name,
                        "technicianName" to technicianName.trim().take(60),
                        "deliveryDateMillis" to cleanDelivery,
                        "notes" to notes.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateJobStatus(shop: Shop, jobId: String, newStatus: RepairJobStatus): Result<Unit> {
        val path = "shops/${shop.id}/repair_jobs/$jobId"
        return try {
            requireUserId()
            require(jobId.isNotBlank())
            db.collection("shops").document(shop.id).collection("repair_jobs").document(jobId)
                .update(
                    mapOf(
                        "status" to newStatus.name,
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

    suspend fun deleteRepairJob(shop: Shop, jobId: String): Result<Unit> {
        val path = "shops/${shop.id}/repair_jobs/$jobId"
        return try {
            requireUserId()
            require(jobId.isNotBlank())
            db.collection("shops").document(shop.id).collection("repair_jobs").document(jobId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- EXPENSES ---

    fun observeExpenses(shop: Shop, userId: String, emailLower: String): Flow<List<ShopExpense>> = flow {
        val path = "shops/${shop.id}/expenses"
        emitAll(
            scopedQuery(shop, userId, emailLower, "expenses")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ShopExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateMillis }
                }
                .logFirestoreErrors(path, OperationType.LIST, userId)
        )
    }

    suspend fun saveExpense(
        shop: Shop,
        existingId: String?,
        title: String,
        category: String,
        amount: Double,
        dateMillis: Long,
        note: String,
    ): Result<String> {
        var path = "shops/${shop.id}/expenses"
        return try {
            requireUserId()
            val email = currentEmailLower().take(120)
            val cleanTitle = title.trim().take(100)
            val cleanCategory = category.trim().ifBlank { "Other" }.take(50)
            val safeAmount = amount.coerceAtLeast(0.0)
            require(cleanTitle.isNotEmpty()) { "Expense title is required." }
            require(safeAmount > 0.0) { "Amount must be greater than zero." }

            val colRef = db.collection("shops").document(shop.id).collection("expenses")
            if (existingId.isNullOrBlank()) {
                val docRef = colRef.document()
                path = docRef.path
                val safeMembers = if (shop.ownerId in shop.memberUids) shop.memberUids else listOf(shop.ownerId) + shop.memberUids
                docRef.set(
                    mapOf(
                        "shopId" to shop.id,
                        "ownerId" to shop.ownerId,
                        "memberUids" to safeMembers,
                        "staffEmails" to shop.staffEmails,
                        "title" to cleanTitle,
                        "category" to cleanCategory,
                        "amount" to safeAmount,
                        "dateMillis" to dateMillis.coerceAtLeast(0L),
                        "note" to note.trim().take(300),
                        "recordedByEmail" to email,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = colRef.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "category" to cleanCategory,
                        "amount" to safeAmount,
                        "dateMillis" to dateMillis.coerceAtLeast(0L),
                        "note" to note.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(shop: Shop, expenseId: String): Result<Unit> {
        val path = "shops/${shop.id}/expenses/$expenseId"
        return try {
            requireUserId()
            require(expenseId.isNotBlank())
            db.collection("shops").document(shop.id).collection("expenses").document(expenseId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- QUICK SERVICES (SIM & SOFTWARE) ---

    fun observeQuickServices(shop: Shop, userId: String, emailLower: String): Flow<List<QuickService>> = flow {
        val path = "shops/${shop.id}/quick_services"
        emitAll(
            scopedQuery(shop, userId, emailLower, "quick_services")
                .snapshots()
                .map { snap ->
                    snap.toObjects(QuickService::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateMillis }
                }
                .logFirestoreErrors(path, OperationType.LIST, userId)
        )
    }

    suspend fun saveQuickService(
        shop: Shop,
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
    ): Result<String> {
        var path = "shops/${shop.id}/quick_services"
        return try {
            requireUserId()
            val email = currentEmailLower().take(120)
            val cleanDevice = deviceOrSim.trim().take(100)
            require(cleanDevice.isNotEmpty()) { "Device model or SIM number is required." }

            val colRef = db.collection("shops").document(shop.id).collection("quick_services")
            if (existingId.isNullOrBlank()) {
                val docRef = colRef.document()
                path = docRef.path
                val safeMembers = if (shop.ownerId in shop.memberUids) shop.memberUids else listOf(shop.ownerId) + shop.memberUids
                docRef.set(
                    mapOf(
                        "shopId" to shop.id,
                        "ownerId" to shop.ownerId,
                        "memberUids" to safeMembers,
                        "staffEmails" to shop.staffEmails,
                        "serviceType" to serviceType.name,
                        "customerName" to customerName.trim().take(80),
                        "customerPhone" to customerPhone.trim().take(25),
                        "deviceOrSim" to cleanDevice,
                        "charge" to charge.coerceAtLeast(0.0),
                        "cost" to cost.coerceAtLeast(0.0),
                        "technicianName" to technicianName.trim().take(60),
                        "dateMillis" to dateMillis.coerceAtLeast(0L),
                        "note" to note.trim().take(300),
                        "recordedByEmail" to email,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = colRef.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "serviceType" to serviceType.name,
                        "customerName" to customerName.trim().take(80),
                        "customerPhone" to customerPhone.trim().take(25),
                        "deviceOrSim" to cleanDevice,
                        "charge" to charge.coerceAtLeast(0.0),
                        "cost" to cost.coerceAtLeast(0.0),
                        "technicianName" to technicianName.trim().take(60),
                        "dateMillis" to dateMillis.coerceAtLeast(0L),
                        "note" to note.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuickService(shop: Shop, serviceId: String): Result<Unit> {
        val path = "shops/${shop.id}/quick_services/$serviceId"
        return try {
            requireUserId()
            require(serviceId.isNotBlank())
            db.collection("shops").document(shop.id).collection("quick_services").document(serviceId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
