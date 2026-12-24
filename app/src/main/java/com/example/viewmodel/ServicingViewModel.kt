package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.QuickService
import com.example.data.QuickServiceType
import com.example.data.RepairJob
import com.example.data.RepairJobStatus
import com.example.data.ServicingRepository
import com.example.data.ServicingSummary
import com.example.data.Shop
import com.example.data.ShopExpense
import com.example.data.TechnicianStat
import com.example.data.UiState
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class ServicingViewModel(
    private val repository: ServicingRepository,
    private val user: FirebaseUser,
) : ViewModel() {

    private val userId: String = user.uid
    private val userEmailLower: String = user.email.orEmpty().trim().lowercase()

    private val _activeShop = MutableStateFlow<Shop?>(null)
    private var observerJob: Job? = null

    private val _repairJobsState = MutableStateFlow<UiState<List<RepairJob>>>(UiState.Loading)
    val repairJobsState: StateFlow<UiState<List<RepairJob>>> = _repairJobsState.asStateFlow()

    private val _expensesState = MutableStateFlow<UiState<List<ShopExpense>>>(UiState.Loading)
    val expensesState: StateFlow<UiState<List<ShopExpense>>> = _expensesState.asStateFlow()

    private val _quickServicesState = MutableStateFlow<UiState<List<QuickService>>>(UiState.Loading)
    val quickServicesState: StateFlow<UiState<List<QuickService>>> = _quickServicesState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val summary: StateFlow<ServicingSummary> = combine(
        _repairJobsState,
        _expensesState,
        _quickServicesState,
    ) { jobsState, expState, qsState ->
        val jobs = (jobsState as? UiState.Success)?.data.orEmpty()
        val expenses = (expState as? UiState.Success)?.data.orEmpty()
        val quickServices = (qsState as? UiState.Success)?.data.orEmpty()

        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val activeCount = jobs.count {
            it.jobStatus() == RepairJobStatus.RECEIVED || it.jobStatus() == RepairJobStatus.IN_PROGRESS
        }
        val readyCount = jobs.count { it.jobStatus() == RepairJobStatus.READY }
        val deliveredJobs = jobs.filter { it.jobStatus() == RepairJobStatus.DELIVERED }

        val jobRevenue = deliveredJobs.sumOf { it.estimatedCost }
        val jobPartsCost = deliveredJobs.sumOf { it.partsCost }
        val todayJobRevenue = deliveredJobs.filter { it.receivedAtMillis >= startOfToday }.sumOf { it.estimatedCost }
        val todayJobParts = deliveredJobs.filter { it.receivedAtMillis >= startOfToday }.sumOf { it.partsCost }

        val qsRevenue = quickServices.sumOf { it.charge }
        val qsCost = quickServices.sumOf { it.cost }
        val todayQsRevenue = quickServices.filter { it.dateMillis >= startOfToday }.sumOf { it.charge }
        val todayQsCost = quickServices.filter { it.dateMillis >= startOfToday }.sumOf { it.cost }

        val totalExp = expenses.sumOf { it.amount }
        val todayExp = expenses.filter { it.dateMillis >= startOfToday }.sumOf { it.amount }

        val totalRev = jobRevenue + qsRevenue
        val totalCost = jobPartsCost + qsCost
        val netProfit = totalRev - totalCost - totalExp

        val todayRev = todayJobRevenue + todayQsRevenue
        val todayNet = todayRev - (todayJobParts + todayQsCost) - todayExp

        // Technician breakdown (delivered jobs + quick services)
        val techMap = linkedMapOf<String, TechnicianStat>()
        jobs.filter { it.jobStatus() != RepairJobStatus.RETURNED }.forEach { job ->
            val key = job.technicianName.trim().ifBlank { "Unassigned" }
            val existing = techMap[key] ?: TechnicianStat(key, 0, 0, 0.0, 0.0)
            val isDelivered = job.jobStatus() == RepairJobStatus.DELIVERED
            techMap[key] = existing.copy(
                jobCount = existing.jobCount + 1,
                revenue = existing.revenue + if (isDelivered) job.estimatedCost else 0.0,
                profit = existing.profit + if (isDelivered) (job.estimatedCost - job.partsCost).coerceAtLeast(0.0) else 0.0,
            )
        }
        quickServices.forEach { qs ->
            val key = qs.technicianName.trim().ifBlank { "Unassigned" }
            val existing = techMap[key] ?: TechnicianStat(key, 0, 0, 0.0, 0.0)
            techMap[key] = existing.copy(
                quickServiceCount = existing.quickServiceCount + 1,
                revenue = existing.revenue + qs.charge,
                profit = existing.profit + (qs.charge - qs.cost).coerceAtLeast(0.0),
            )
        }

        ServicingSummary(
            activeJobCount = activeCount,
            readyJobCount = readyCount,
            deliveredJobCount = deliveredJobs.size,
            todayServiceRevenue = todayRev,
            totalServiceRevenue = totalRev,
            totalPartsAndSwCost = totalCost,
            totalExpenses = totalExp,
            netProfit = netProfit,
            todayNetProfit = todayNet,
            technicianStats = techMap.values.sortedByDescending { it.revenue },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ServicingSummary())

    fun attachShop(shop: Shop) {
        if (_activeShop.value?.id == shop.id && _activeShop.value?.staffEmails == shop.staffEmails) {
            return
        }
        _activeShop.value = shop
        observerJob?.cancel()
        _repairJobsState.value = UiState.Loading
        _expensesState.value = UiState.Loading
        _quickServicesState.value = UiState.Loading

        observerJob = viewModelScope.launch {
            launch {
                repository.observeRepairJobs(shop, userId, userEmailLower)
                    .catch { err ->
                        val fsErr = err.findFirestoreException()
                        if (fsErr == null && err is CancellationException) throw err
                        _repairJobsState.value = UiState.Error(fsErr?.localizedMessage ?: err.localizedMessage ?: "Failed to load repair jobs.")
                    }
                    .collect { _repairJobsState.value = UiState.Success(it) }
            }
            launch {
                repository.observeExpenses(shop, userId, userEmailLower)
                    .catch { err ->
                        val fsErr = err.findFirestoreException()
                        if (fsErr == null && err is CancellationException) throw err
                        _expensesState.value = UiState.Error(fsErr?.localizedMessage ?: err.localizedMessage ?: "Failed to load expenses.")
                    }
                    .collect { _expensesState.value = UiState.Success(it) }
            }
            launch {
                repository.observeQuickServices(shop, userId, userEmailLower)
                    .catch { err ->
                        val fsErr = err.findFirestoreException()
                        if (fsErr == null && err is CancellationException) throw err
                        _quickServicesState.value = UiState.Error(fsErr?.localizedMessage ?: err.localizedMessage ?: "Failed to load SIM & software services.")
                    }
                    .collect { _quickServicesState.value = UiState.Success(it) }
            }
        }
    }

    fun nextSuggestedJobNumber(existingJobs: List<RepairJob>): String {
        val maxNum = existingJobs.mapNotNull { job ->
            job.jobNumber.substringAfterLast("-").toIntOrNull()
        }.maxOrNull() ?: 100
        return "ET-${maxNum + 1}"
    }

    fun saveRepairJob(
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
        onDone: (Boolean) -> Unit = {},
    ) {
        val shop = _activeShop.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveRepairJob(
                shop = shop,
                existingId = existingId,
                jobNumber = jobNumber,
                customerName = customerName,
                customerPhone = customerPhone,
                deviceModel = deviceModel,
                imei = imei,
                problemType = problemType,
                problemDesc = problemDesc,
                lockInfo = lockInfo,
                accessoriesReceived = accessoriesReceived,
                estimatedCost = estimatedCost,
                partsCost = partsCost,
                advancePaid = advancePaid,
                status = status,
                technicianName = technicianName,
                deliveryDateMillis = deliveryDateMillis,
                notes = notes,
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit(if (existingId.isNullOrBlank()) "Repair job card created" else "Repair job updated")
                onDone(true)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not save repair job")
                onDone(false)
            }
        }
    }

    fun setJobStatus(jobId: String, status: RepairJobStatus) {
        val shop = _activeShop.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateJobStatus(shop, jobId, status)
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Status updated: ${status.labelEn}")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not update job status")
            }
        }
    }

    fun advanceJobStatus(job: RepairJob) {
        val next = job.jobStatus().nextStatus() ?: return
        setJobStatus(job.id, next)
    }

    fun deleteRepairJob(jobId: String) {
        val shop = _activeShop.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteRepairJob(shop, jobId)
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Repair job deleted")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not delete job")
            }
        }
    }

    fun saveExpense(
        existingId: String?,
        title: String,
        category: String,
        amount: Double,
        dateMillis: Long,
        note: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        val shop = _activeShop.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveExpense(shop, existingId, title, category, amount, dateMillis, note)
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit(if (existingId.isNullOrBlank()) "Expense added" else "Expense updated")
                onDone(true)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not save expense")
                onDone(false)
            }
        }
    }

    fun deleteExpense(expenseId: String) {
        val shop = _activeShop.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteExpense(shop, expenseId)
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Expense deleted")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not delete expense")
            }
        }
    }

    fun saveQuickService(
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
        onDone: (Boolean) -> Unit = {},
    ) {
        val shop = _activeShop.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveQuickService(
                shop = shop,
                existingId = existingId,
                serviceType = serviceType,
                customerName = customerName,
                customerPhone = customerPhone,
                deviceOrSim = deviceOrSim,
                charge = charge,
                cost = cost,
                technicianName = technicianName,
                dateMillis = dateMillis,
                note = note,
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit(if (existingId.isNullOrBlank()) "Service logged" else "Service updated")
                onDone(true)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not save service entry")
                onDone(false)
            }
        }
    }

    fun deleteQuickService(serviceId: String) {
        val shop = _activeShop.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteQuickService(shop, serviceId)
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Service entry deleted")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not delete service entry")
            }
        }
    }

    private fun Throwable.findFirestoreException(): FirebaseFirestoreException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
