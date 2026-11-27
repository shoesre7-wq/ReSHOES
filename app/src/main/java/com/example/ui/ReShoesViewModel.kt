package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppRole
import com.example.data.ArchiveBatch
import com.example.data.AssignmentStatus
import com.example.data.AuditLog
import com.example.data.DryRunResetSummary
import com.example.data.FinancialAdjustment
import com.example.data.FinancialPeriodFilter
import com.example.data.FinancialPeriodSnapshot
import com.example.data.NewShoeInput
import com.example.data.OperatingExpense
import com.example.data.OpexCategoryCode
import com.example.data.OpexStatus
import com.example.data.Order
import com.example.data.OrderPhoto
import com.example.data.OtherFinancialEntry
import com.example.data.OtherFinancialType
import com.example.data.OwnerExpenseCategory
import com.example.data.OwnerFinancialRepository
import com.example.data.OwnerFinancialTarget
import com.example.data.PaidStatus
import com.example.data.Payroll
import com.example.data.PayrollPayment
import com.example.data.PayrollStatus
import com.example.data.PendingOrderPhoto
import com.example.data.PhotoType
import com.example.data.PinAccount
import com.example.data.PosOperationsRepository
import com.example.data.PosOrderBillingInput
import com.example.data.PrinterReceiptSettings
import com.example.data.QcInspection
import com.example.data.ReShoesFinanceRepository
import com.example.data.ReShoesRepository
import com.example.data.ServiceStageConfig
import com.example.data.ServiceTemplate
import com.example.data.Shoe
import com.example.data.ShoeStatus
import com.example.data.StageProgressHistory
import com.example.data.SystemSettings
import com.example.data.Technician
import com.example.data.TechnicianEarning
import com.example.data.WhatsAppDeliveryStatus
import com.example.data.WhatsAppMessageLog
import com.example.data.WhatsAppTemplate
import com.example.data.WorkAssignment
import com.example.data.WorkPhoto
import com.example.domain.AiNarrativeUiState
import com.example.domain.FinancialCalculationEngine
import com.example.domain.OwnerAiFinancialAnalyst
import com.example.domain.OwnerFinancialAnalytics
import com.example.util.Formatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

data class DashboardKpis(
    val totalOrders: Int = 0,
    val totalShoes: Int = 0,
    val waitingCount: Int = 0,
    val inProgressCount: Int = 0,
    val pendingQcCount: Int = 0,
    val reworkCount: Int = 0,
    val completedShoesCount: Int = 0,
    val activeTechniciansCount: Int = 0,
    val totalEarningsRp: Long = 0L,
    val outstandingPayrollRp: Long = 0L,
    val totalPaidRp: Long = 0L,
    val qcPassRatePercent: Int = 100,
    val reworkRatePercent: Int = 0,
    val serviceMixCounts: Map<String, Int> = emptyMap()
)

data class EarningsSummary(
    val todayRp: Long = 0L,
    val weekRp: Long = 0L,
    val monthRp: Long = 0L,
    val unpaidRp: Long = 0L,
    val paidRp: Long = 0L,
    val totalRp: Long = 0L
)

data class ReShoesUiState(
    val isInitializing: Boolean = true,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val authErrorMessage: String? = null,
    val failedPinAttempts: Int = 0,
    val lockoutSecondsRemaining: Int = 0,
    val loggedInAccount: PinAccount? = null,
    val pinAccounts: List<PinAccount> = emptyList(),
    val settings: SystemSettings? = null,
    val technicians: List<Technician> = emptyList(),
    val serviceTemplates: List<ServiceTemplate> = emptyList(),
    val orders: List<Order> = emptyList(),
    val shoes: List<Shoe> = emptyList(),
    val assignments: List<WorkAssignment> = emptyList(),
    val photos: List<WorkPhoto> = emptyList(),
    val qcInspections: List<QcInspection> = emptyList(),
    val earnings: List<TechnicianEarning> = emptyList(),
    val payrolls: List<Payroll> = emptyList(),
    val payments: List<PayrollPayment> = emptyList(),
    val adjustments: List<FinancialAdjustment> = emptyList(),
    val archiveBatches: List<ArchiveBatch> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList(),
    val selectedPayrollMonth: String = Formatters.currentPeriodMonth(),
    val selectedEarningsPeriod: String = "ALL",
    val lastDryRunSummary: DryRunResetSummary? = null,
    // Owner Financial Intelligence Module State (Strictly gated by isOwner)
    val ownerExpenseCategories: List<OwnerExpenseCategory> = emptyList(),
    val operatingExpenses: List<OperatingExpense> = emptyList(),
    val ownerFinancialTarget: OwnerFinancialTarget = OwnerFinancialTarget(),
    val financialSnapshots: List<FinancialPeriodSnapshot> = emptyList(),
    val otherFinancialEntries: List<OtherFinancialEntry> = emptyList(),
    val selectedFinancialFilter: FinancialPeriodFilter = FinancialPeriodFilter.THIS_MONTH,
    val customFinancialStartMillis: Long? = null,
    val customFinancialEndMillis: Long? = null,
    val aiNarrativeState: AiNarrativeUiState = AiNarrativeUiState.Idle,
    // Additive POS Photo, Thermal Printer/Receipt, WhatsApp & Stage History State
    val orderPhotos: List<OrderPhoto> = emptyList(),
    val printerReceiptSettings: PrinterReceiptSettings = PrinterReceiptSettings(),
    val whatsAppTemplates: List<WhatsAppTemplate> = emptyList(),
    val whatsAppMessageLogs: List<WhatsAppMessageLog> = emptyList(),
    val stageProgressHistory: List<StageProgressHistory> = emptyList(),
    val recentlyCreatedOrderNumber: String? = null
) {
    val currentUserId: String get() = loggedInAccount?.id ?: ""
    val currentUserName: String get() = loggedInAccount?.displayName ?: "ReShoes User"
    val activeViewRole: AppRole get() = loggedInAccount?.appRole ?: AppRole.TECHNICIAN
    val isOwner: Boolean get() = activeViewRole == AppRole.OWNER
    val isAdmin: Boolean get() = activeViewRole == AppRole.ADMIN
    val isManager: Boolean get() = isOwner || isAdmin
    val isTechnician: Boolean get() = activeViewRole == AppRole.TECHNICIAN

    val currentTechnician: Technician?
        get() = loggedInAccount?.linkedTechnicianId?.let { id ->
            technicians.firstOrNull { it.id == id }
        }

    val activeOrders: List<Order> get() = orders.filter { !it.archived }
    val activeShoes: List<Shoe> get() = shoes.filter { !it.archived }
    val activeAssignments: List<WorkAssignment> get() = assignments.filter { !it.archived }

    val scopedEarnings: List<TechnicianEarning>
        get() = if (isTechnician) {
            val tid = loggedInAccount?.linkedTechnicianId
            if (tid.isNullOrBlank()) emptyList() else earnings.filter { it.technicianId == tid }
        } else earnings

    val scopedPayrolls: List<Payroll>
        get() = if (isTechnician) {
            val tid = loggedInAccount?.linkedTechnicianId
            if (tid.isNullOrBlank()) emptyList() else payrolls.filter { it.technicianId == tid }
        } else payrolls

    val kpis: DashboardKpis
        get() {
            val activeOrd = activeOrders
            val activeSh = activeShoes
            val activeAsg = activeAssignments
            val myTechId = loggedInAccount?.linkedTechnicianId
            val relevantAsg = if (isTechnician && !myTechId.isNullOrBlank()) {
                activeAsg.filter { it.technicianId == myTechId || it.status == AssignmentStatus.WAITING.name }
            } else activeAsg
            val relevantQc = if (isTechnician && !myTechId.isNullOrBlank()) {
                qcInspections.filter { it.technicianId == myTechId }
            } else qcInspections

            val totalQc = relevantQc.size
            val approvedQc = relevantQc.count { it.result == "APPROVED" }
            val rejectedQc = totalQc - approvedQc
            val qcPassRate = if (totalQc > 0) (approvedQc * 100) / totalQc else 100
            val reworkRate = if (totalQc > 0) (rejectedQc * 100) / totalQc else 0
            val mix = activeSh.groupingBy { it.serviceName }.eachCount()

            val myEarnings = scopedEarnings
            val myPayrolls = scopedPayrolls

            return DashboardKpis(
                totalOrders = activeOrd.size,
                totalShoes = activeSh.size,
                waitingCount = activeAsg.count { it.status == AssignmentStatus.WAITING.name },
                inProgressCount = relevantAsg.count {
                    it.status in listOf(AssignmentStatus.CLAIMED.name, AssignmentStatus.IN_PROGRESS.name)
                },
                pendingQcCount = relevantAsg.count { it.status == AssignmentStatus.PENDING_QC.name },
                reworkCount = relevantAsg.count { it.status == AssignmentStatus.REWORK.name },
                completedShoesCount = activeSh.count { it.status == ShoeStatus.COMPLETED.name },
                activeTechniciansCount = technicians.count { it.active },
                totalEarningsRp = myEarnings.sumOf { it.amountRp },
                outstandingPayrollRp = myPayrolls.sumOf { it.outstandingRp }.coerceAtLeast(
                    myEarnings.filter { it.paidStatus != PaidStatus.PAID.name }.sumOf { it.amountRp }
                ),
                totalPaidRp = myPayrolls.sumOf { it.totalPaidRp },
                qcPassRatePercent = qcPassRate,
                reworkRatePercent = reworkRate,
                serviceMixCounts = mix
            )
        }

    fun computeEarningsSummary(filterTechnicianId: String? = null): EarningsSummary {
        val base = scopedEarnings
        val list = if (filterTechnicianId.isNullOrBlank()) base
        else base.filter { it.technicianId == filterTechnicianId }

        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfToday = cal.timeInMillis
        val startOfWeek = startOfToday - (6L * 24L * 3600L * 1000L)
        val currentMonth = Formatters.currentPeriodMonth()

        return EarningsSummary(
            todayRp = list.filter { it.earnedAtMillis >= startOfToday }.sumOf { it.amountRp },
            weekRp = list.filter { it.earnedAtMillis >= startOfWeek }.sumOf { it.amountRp },
            monthRp = list.filter { it.periodMonth == currentMonth }.sumOf { it.amountRp },
            unpaidRp = list.filter { it.paidStatus != PaidStatus.PAID.name }.sumOf { it.amountRp },
            paidRp = list.filter { it.paidStatus == PaidStatus.PAID.name }.sumOf { it.amountRp },
            totalRp = list.sumOf { it.amountRp }
        )
    }
    fun computeOwnerAnalytics(): OwnerFinancialAnalytics? {
        if (!isOwner) return null
        return FinancialCalculationEngine.computeFullAnalytics(
            orders = orders,
            shoes = shoes,
            earnings = earnings,
            operatingExpenses = operatingExpenses,
            otherEntries = otherFinancialEntries,
            qcInspections = qcInspections,
            target = ownerFinancialTarget,
            filter = selectedFinancialFilter,
            customStartMillis = customFinancialStartMillis,
            customEndMillis = customFinancialEndMillis
        )
    }
}

class ReShoesViewModel(
    private val repository: ReShoesRepository
) : ViewModel() {

    private val financeRepo = ReShoesFinanceRepository(repository)
    private val ownerFinanceRepo = OwnerFinancialRepository(repository)
    private val posOpsRepo = PosOperationsRepository(repository)
    private val aiFinancialAnalyst = OwnerAiFinancialAnalyst()
    private var aiAnalysisJob: Job? = null

    private val _uiState = MutableStateFlow(ReShoesUiState())
    val uiState: StateFlow<ReShoesUiState> = _uiState.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    init {
        bootstrapAndObserve()
    }

    private fun bootstrapAndObserve() {
        viewModelScope.launch {
            val initResult = repository.ensureWorkshopInitialized()
            if (initResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isInitializing = false,
                        errorMessage = initResult.exceptionOrNull()?.localizedMessage
                            ?: "Gagal menginisialisasi database ReShoes"
                    )
                }
            }
            ownerFinanceRepo.ensureOwnerFinancialMasterInitialized()
            posOpsRepo.ensureDefaultsSeeded()
            startObservers()
        }
    }

    private fun startObservers() {
        observeFlow(repository.observePinAccounts()) { accounts ->
            _uiState.update { state ->
                val refreshedLoggedIn = state.loggedInAccount?.let { cur ->
                    accounts.firstOrNull { it.id == cur.id }
                }
                state.copy(
                    pinAccounts = accounts,
                    loggedInAccount = refreshedLoggedIn ?: state.loggedInAccount,
                    isInitializing = false
                )
            }
        }
        observeFlow(repository.observeSystemSettings()) { settings ->
            _uiState.update { it.copy(settings = settings, isInitializing = false) }
        }
        observeFlow(repository.observeTechnicians()) { list ->
            _uiState.update { it.copy(technicians = list) }
        }
        observeFlow(repository.observeServiceTemplates()) { list ->
            _uiState.update { it.copy(serviceTemplates = list) }
        }
        observeFlow(repository.observeOrders()) { list ->
            _uiState.update { it.copy(orders = list) }
        }
        observeFlow(repository.observeShoes()) { list ->
            _uiState.update { it.copy(shoes = list) }
        }
        observeFlow(repository.observeAssignments()) { list ->
            _uiState.update { it.copy(assignments = list) }
        }
        observeFlow(repository.observeWorkPhotos()) { list ->
            _uiState.update { it.copy(photos = list) }
        }
        observeFlow(repository.observeQcInspections()) { list ->
            _uiState.update { it.copy(qcInspections = list) }
        }
        observeFlow(repository.observeEarnings()) { list ->
            _uiState.update { it.copy(earnings = list) }
        }
        observeFlow(repository.observePayrolls()) { list ->
            _uiState.update { it.copy(payrolls = list) }
        }
        observeFlow(repository.observePayrollPayments()) { list ->
            _uiState.update { it.copy(payments = list) }
        }
        observeFlow(repository.observeFinancialAdjustments()) { list ->
            _uiState.update { it.copy(adjustments = list) }
        }
        observeFlow(repository.observeArchiveBatches()) { list ->
            _uiState.update { it.copy(archiveBatches = list) }
        }
        observeFlow(repository.observeAuditLogs()) { list ->
            _uiState.update { it.copy(auditLogs = list) }
        }
        observeFlow(ownerFinanceRepo.observeExpenseCategories()) { list ->
            _uiState.update { it.copy(ownerExpenseCategories = list) }
        }
        observeFlow(ownerFinanceRepo.observeOperatingExpenses()) { list ->
            _uiState.update { it.copy(operatingExpenses = list) }
        }
        observeFlow(ownerFinanceRepo.observeDefaultTarget()) { target ->
            if (target != null) {
                _uiState.update { it.copy(ownerFinancialTarget = target) }
            }
        }
        observeFlow(ownerFinanceRepo.observeSnapshots()) { list ->
            _uiState.update { it.copy(financialSnapshots = list) }
        }
        observeFlow(ownerFinanceRepo.observeOtherFinancialEntries()) { list ->
            _uiState.update { it.copy(otherFinancialEntries = list) }
        }
        observeFlow(posOpsRepo.observeOrderPhotos()) { list ->
            _uiState.update { it.copy(orderPhotos = list) }
        }
        observeFlow(posOpsRepo.observePrinterReceiptSettings()) { cfg ->
            if (cfg != null) {
                _uiState.update { it.copy(printerReceiptSettings = cfg) }
            }
        }
        observeFlow(posOpsRepo.observeWhatsAppTemplates()) { list ->
            _uiState.update { it.copy(whatsAppTemplates = list) }
        }
        observeFlow(posOpsRepo.observeWhatsAppMessageLogs()) { list ->
            _uiState.update { it.copy(whatsAppMessageLogs = list) }
        }
        observeFlow(posOpsRepo.observeStageProgressHistory()) { list ->
            _uiState.update { it.copy(stageProgressHistory = list) }
        }
    }

    private fun <T> observeFlow(
        source: kotlinx.coroutines.flow.Flow<T>,
        onValue: (T) -> Unit
    ) {
        viewModelScope.launch {
            source
                .catch { error ->
                    _uiState.update {
                        it.copy(
                            isInitializing = false,
                            errorMessage = error.localizedMessage ?: "Gagal memuat data lokal"
                        )
                    }
                }
                .collect { value ->
                    onValue(value)
                }
        }
    }

    // --- PIN Login & Lockout ---
    fun verifyPinLogin(accountId: String, rawPin: String) {
        val current = _uiState.value
        if (current.lockoutSecondsRemaining > 0) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, authErrorMessage = null) }
            val result = repository.verifyAccountPin(accountId, rawPin)
            result.onSuccess { account ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        loggedInAccount = account,
                        authErrorMessage = null,
                        failedPinAttempts = 0,
                        lockoutSecondsRemaining = 0
                    )
                }
                _snackbar.tryEmit("Selamat datang, ${account.displayName} (${account.appRole.labelId})")
            }.onFailure { err ->
                val nextAttempts = _uiState.value.failedPinAttempts + 1
                if (nextAttempts >= 5) {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            failedPinAttempts = nextAttempts,
                            lockoutSecondsRemaining = 30,
                            authErrorMessage = "Terlalu banyak percobaan gagal. Coba lagi dalam 30 detik."
                        )
                    }
                    startLockoutCountdown()
                } else {
                    val remaining = 5 - nextAttempts
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            failedPinAttempts = nextAttempts,
                            authErrorMessage = "${err.localizedMessage ?: "PIN salah"} (Sisa percobaan: $remaining)"
                        )
                    }
                }
            }
        }
    }

    private fun startLockoutCountdown() {
        viewModelScope.launch {
            while (_uiState.value.lockoutSecondsRemaining > 0) {
                delay(1000L)
                _uiState.update { state ->
                    val next = (state.lockoutSecondsRemaining - 1).coerceAtLeast(0)
                    state.copy(
                        lockoutSecondsRemaining = next,
                        failedPinAttempts = if (next == 0) 0 else state.failedPinAttempts,
                        authErrorMessage = if (next > 0) "Terlalu banyak percobaan gagal. Tunggu $next detik." else null
                    )
                }
            }
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authErrorMessage = null) }
    }

    fun logout() {
        _uiState.update {
            it.copy(
                loggedInAccount = null,
                authErrorMessage = null,
                errorMessage = null
            )
        }
    }

    fun changeAccountPin(
        targetAccountId: String,
        currentPinForSelf: String?,
        newPin: String,
        onSuccess: () -> Unit = {}
    ) {
        val actor = _uiState.value.loggedInAccount ?: return
        launchAction(
            successMsg = {
                onSuccess()
                "PIN akun berhasil diperbarui"
            }
        ) {
            repository.changeAccountPin(actor, targetAccountId, currentPinForSelf, newPin)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun setSelectedPayrollMonth(month: String) {
        _uiState.update { it.copy(selectedPayrollMonth = month) }
    }

    private fun launchAction(
        successMsg: (Any?) -> String? = { null },
        block: suspend () -> Result<Any?>
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            val result = block()
            _uiState.update { it.copy(isBusy = false) }
            result.onSuccess { data ->
                successMsg(data)?.let { _snackbar.tryEmit(it) }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Terjadi kesalahan saat memproses data"
                _snackbar.tryEmit(msg)
            }
        }
    }

    private fun requireActor(): PinAccount? {
        val acc = _uiState.value.loggedInAccount
        if (acc == null) {
            _snackbar.tryEmit("Silakan masuk dengan PIN terlebih dahulu.")
        }
        return acc
    }

    fun createOrder(
        customerName: String,
        customerPhone: String,
        notes: String,
        deadlineMillis: Long,
        shoeInputs: List<NewShoeInput>,
        billing: PosOrderBillingInput = PosOrderBillingInput(),
        appContext: Context? = null,
        initialPhotos: List<PendingOrderPhoto> = emptyList(),
        onSuccess: (String) -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { num ->
                val orderNum = (num as? String).orEmpty()
                if (orderNum.isNotBlank()) {
                    _uiState.update { it.copy(recentlyCreatedOrderNumber = orderNum) }
                    onSuccess(orderNum)
                }
                "Order POS $orderNum berhasil dibuat beserta foto kondisi awal!"
            }
        ) {
            repository.createOrderWithShoes(
                actor = actor,
                customerName = customerName,
                customerPhone = customerPhone,
                notes = notes,
                deadlineMillis = deadlineMillis,
                shoeInputs = shoeInputs,
                activeTemplates = _uiState.value.serviceTemplates,
                billing = billing,
                appContext = appContext,
                initialPhotos = initialPhotos,
                requireInitialPhoto = true
            )
        }
    }

    fun clearRecentlyCreatedOrderNumber() {
        _uiState.update { it.copy(recentlyCreatedOrderNumber = null) }
    }

    fun addPhotosToOrder(
        context: Context,
        order: Order,
        shoeId: String?,
        pendingPhotos: List<PendingOrderPhoto>,
        onSuccess: () -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { count ->
                onSuccess()
                "$count foto berhasil ditambahkan ke ${order.orderNumber}"
            }
        ) {
            posOpsRepo.addPhotosToExistingOrder(context, actor, order.id, order.orderNumber, shoeId, pendingPhotos)
        }
    }

    fun savePrinterReceiptSettings(settings: PrinterReceiptSettings, onSuccess: () -> Unit = {}) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = {
                onSuccess()
                "Pengaturan printer & template kwitansi berhasil disimpan"
            }
        ) {
            posOpsRepo.savePrinterReceiptSettings(actor, settings)
        }
    }

    fun saveWhatsAppTemplate(template: WhatsAppTemplate, onSuccess: () -> Unit = {}) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = {
                onSuccess()
                "Template WhatsApp '${template.title}' berhasil disimpan"
            }
        ) {
            posOpsRepo.saveWhatsAppTemplate(actor, template)
        }
    }

    fun recordWhatsAppMessageLog(
        eventKey: String,
        orderId: String,
        orderNumber: String,
        shoeId: String?,
        stageCode: String?,
        templateKey: String,
        recipientPhone: String,
        messageBody: String,
        attachmentPath: String?,
        status: WhatsAppDeliveryStatus,
        isResend: Boolean,
        errorMessage: String? = null,
        toastMessage: String? = null
    ) {
        val actor = requireActor() ?: return
        viewModelScope.launch {
            posOpsRepo.recordWhatsAppLog(
                actor = actor,
                eventKey = eventKey,
                orderId = orderId,
                orderNumber = orderNumber,
                shoeId = shoeId,
                stageCode = stageCode,
                templateKey = templateKey,
                recipientPhone = recipientPhone,
                messageBody = messageBody,
                attachmentPath = attachmentPath,
                status = status,
                isResend = isResend,
                errorMessage = errorMessage
            )
            if (!toastMessage.isNullOrBlank()) {
                _snackbar.tryEmit(toastMessage)
            }
        }
    }

    fun recordOrderPosPayment(
        order: Order,
        additionalAmountRp: Long,
        paymentMethod: String,
        onSuccess: () -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = {
                onSuccess()
                "Pembayaran ${Formatters.formatRupiah(additionalAmountRp)} untuk ${order.orderNumber} tercatat"
            }
        ) {
            repository.recordOrderPosPayment(actor, order, additionalAmountRp, paymentMethod)
        }
    }

    fun updateShoeFinancials(
        shoe: Shoe,
        posPriceRp: Long,
        directMaterialCostRp: Long,
        onSuccess: () -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = {
                onSuccess()
                "Harga & biaya bahan ${shoe.shoeCode} diperbarui"
            }
        ) {
            repository.updateShoeFinancials(actor, shoe, posPriceRp, directMaterialCostRp)
        }
    }

    fun claimAssignment(assignment: WorkAssignment, technician: Technician) {
        val actor = requireActor() ?: return
        val state = _uiState.value
        val activeForTech = state.activeAssignments.count {
            it.technicianId == technician.id && it.status in listOf(
                AssignmentStatus.CLAIMED.name,
                AssignmentStatus.IN_PROGRESS.name,
                AssignmentStatus.REWORK.name
            )
        }
        val globalCap = state.settings?.maxActiveTasksPerTech ?: 3L
        launchAction(
            successMsg = { "${assignment.shoeCode} (${assignment.stageName}) diambil oleh ${technician.name}" }
        ) {
            repository.claimAssignment(actor, assignment, technician, activeForTech, globalCap)
        }
    }

    fun startAssignment(assignment: WorkAssignment) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { "Pengerjaan ${assignment.shoeCode} - ${assignment.stageName} dimulai" }
        ) {
            repository.startAssignment(actor, assignment)
        }
    }

    fun uploadWorkPhoto(
        assignment: WorkAssignment,
        photoType: PhotoType,
        imageBase64: String,
        caption: String
    ) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { "${photoType.labelId} berhasil disimpan" }
        ) {
            repository.uploadWorkPhoto(actor, assignment, photoType, imageBase64, caption)
        }
    }

    fun submitToQc(assignment: WorkAssignment, workNotes: String, onSuccess: () -> Unit = {}) {
        val actor = requireActor() ?: return
        val photos = _uiState.value.photos.filter { it.assignmentId == assignment.id }
        launchAction(
            successMsg = {
                onSuccess()
                "${assignment.shoeCode} (${assignment.stageName}) dikirim ke Quality Control"
            }
        ) {
            repository.submitAssignmentToQc(actor, assignment, workNotes, photos)
        }
    }

    fun reassignAssignment(assignment: WorkAssignment, newTech: Technician, reason: String) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { "Tugas dipindahkan ke ${newTech.name}" }
        ) {
            repository.reassignAssignment(actor, assignment, newTech, reason)
        }
    }

    fun processQcInspection(
        assignment: WorkAssignment,
        inspectorId: String,
        inspectorName: String,
        approved: Boolean,
        notes: String,
        rejectionReason: String,
        evidenceBase64: String?,
        onSuccess: () -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        val state = _uiState.value
        launchAction(
            successMsg = {
                onSuccess()
                if (approved) "QC Disetujui! Upah ${Formatters.formatRupiah(assignment.wageSnapshotRp)} dicatat."
                else "QC Ditolak. Status berubah menjadi Rework."
            }
        ) {
            var photoId: String? = null
            if (!evidenceBase64.isNullOrBlank()) {
                val uploadRes = repository.uploadWorkPhoto(
                    actor = actor,
                    assignment = assignment,
                    photoType = PhotoType.QC_EVIDENCE,
                    imageBase64 = evidenceBase64,
                    caption = if (approved) "Bukti QC Disetujui" else "Bukti QC Rework"
                )
                if (uploadRes.isSuccess) photoId = uploadRes.getOrNull()
            }
            repository.processQcInspection(
                actor = actor,
                assignment = assignment,
                inspectorId = inspectorId,
                inspectorName = inspectorName,
                approved = approved,
                notes = notes,
                rejectionReason = rejectionReason,
                evidencePhotoId = photoId,
                siblingShoesInOrder = state.shoes.filter { it.orderId == assignment.orderId }
            )
        }
    }

    fun saveServiceTemplate(
        template: ServiceTemplate,
        name: String,
        description: String,
        stages: List<ServiceStageConfig>,
        onSuccess: () -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = {
                onSuccess()
                "Template $name disimpan sebagai versi v${template.version + 1}"
            }
        ) {
            financeRepo.saveServiceTemplateVersion(actor, template, name, description, stages)
        }
    }

    fun saveTechnician(
        existingId: String?,
        name: String,
        phone: String,
        roleTitle: AppRole,
        skills: List<String>,
        maxActiveTasks: Long,
        active: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = {
                onSuccess()
                if (existingId == null) "Teknisi $name ditambahkan beserta akun PIN-nya" else "Profil $name diperbarui"
            }
        ) {
            financeRepo.saveTechnician(actor, existingId, name, phone, roleTitle, skills, maxActiveTasks, active)
        }
    }

    fun updateSettings(shopName: String, maxActiveTasks: Long, cycleMonths: Long) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { "Pengaturan sistem berhasil disimpan" }
        ) {
            financeRepo.updateSystemSettings(actor, shopName, maxActiveTasks, cycleMonths)
        }
    }

    fun generateMonthlyPayroll(periodMonth: String) {
        val actor = requireActor() ?: return
        val state = _uiState.value
        launchAction(
            successMsg = { count -> "Payroll $periodMonth berhasil digenerate untuk $count teknisi" }
        ) {
            financeRepo.generateMonthlyPayroll(
                actor = actor,
                periodMonth = periodMonth,
                earnings = state.earnings,
                existingPayrolls = state.payrolls,
                existingAdjustments = state.adjustments,
                existingPayments = state.payments
            )
        }
    }

    fun advancePayrollStatus(payroll: Payroll, targetStatus: PayrollStatus) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { "Status payroll diubah ke ${targetStatus.labelId}" }
        ) {
            financeRepo.advancePayrollStatus(actor, payroll, targetStatus)
        }
    }

    fun addAdjustment(payroll: Payroll, amountRp: Long, reason: String, onSuccess: () -> Unit = {}) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = {
                onSuccess()
                "Adjustment ${Formatters.formatRupiah(amountRp)} berhasil dicatat"
            }
        ) {
            financeRepo.addFinancialAdjustment(actor, payroll, amountRp, reason)
        }
    }

    fun recordPayment(
        payroll: Payroll,
        amountRp: Long,
        method: String,
        referenceNote: String,
        receiptBase64: String?,
        onSuccess: () -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        val earnings = _uiState.value.earnings
        launchAction(
            successMsg = {
                onSuccess()
                "Pembayaran ${Formatters.formatRupiah(amountRp)} berhasil dicatat"
            }
        ) {
            financeRepo.recordPayrollPayment(actor, payroll, amountRp, method, referenceNote, receiptBase64, earnings)
        }
    }

    fun runArchiveDryRun() {
        val s = _uiState.value
        val summary = financeRepo.evaluateDryRunReset(s.orders, s.shoes, s.assignments, s.payrolls)
        _uiState.update { it.copy(lastDryRunSummary = summary) }
        _snackbar.tryEmit(
            if (summary.canExecute) "Dry-Run lulus: ${summary.eligibleOrders} order siap diarsipkan"
            else "Dry-Run menemukan item tertunda (Pending QC: ${summary.blockedPendingQc}, Rework: ${summary.blockedRework}, Payroll belum lunas: ${summary.blockedUnpaidPayrolls})"
        )
    }

    fun generateArchiveBatch() {
        val actor = requireActor() ?: return
        val s = _uiState.value
        launchAction(
            successMsg = { "Batch arsip dua bulanan berhasil dibuat & dihitung hash integritasnya" }
        ) {
            financeRepo.generateArchiveBatch(actor, s.orders, s.shoes, s.assignments, s.photos, s.earnings, s.payrolls)
        }
    }

    fun verifyArchiveBatch(batch: ArchiveBatch) {
        val actor = requireActor() ?: return
        val s = _uiState.value
        launchAction(
            successMsg = { "Integritas arsip ${batch.periodLabel} terverifikasi!" }
        ) {
            financeRepo.verifyArchiveBatch(actor, batch, s.orders, s.shoes, s.assignments, s.payrolls)
        }
    }

    fun approveArchiveReset(batch: ArchiveBatch) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { "Reset operasional periode ${batch.periodLabel} disetujui Owner" }
        ) {
            financeRepo.approveArchiveReset(actor, batch)
        }
    }

    fun executeArchiveReset(batch: ArchiveBatch) {
        val actor = requireActor() ?: return
        val s = _uiState.value
        launchAction(
            successMsg = { count -> "Reset operasional selesai ($count order dipindah ke Historical Archive). Data keuangan & audit tetap utuh." }
        ) {
            financeRepo.executeSafeOperationalReset(actor, batch, s.orders, s.shoes, s.assignments, s.payrolls)
        }
    }

    // --- Owner Financial Intelligence Center Actions (Strictly Owner Only) ---
    fun setFinancialPeriodFilter(
        filter: FinancialPeriodFilter,
        customStartMillis: Long? = null,
        customEndMillis: Long? = null
    ) {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(
                selectedFinancialFilter = filter,
                customFinancialStartMillis = customStartMillis ?: it.customFinancialStartMillis,
                customFinancialEndMillis = customEndMillis ?: it.customFinancialEndMillis,
                aiNarrativeState = AiNarrativeUiState.Idle
            )
        }
    }

    fun saveOperatingExpense(
        existingId: String?,
        expenseDateMillis: Long,
        categoryCode: OpexCategoryCode,
        title: String,
        description: String,
        amountRp: Long,
        paymentMethod: String,
        vendorName: String,
        paymentAccount: String,
        receiptImageBase64: String?,
        status: OpexStatus,
        onSuccess: () -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = {
                onSuccess()
                if (existingId == null) "Pengeluaran OPEX berhasil dicatat" else "Pengeluaran OPEX diperbarui"
            }
        ) {
            ownerFinanceRepo.saveOperatingExpense(
                actor = actor,
                existingId = existingId,
                expenseDateMillis = expenseDateMillis,
                categoryCode = categoryCode,
                title = title,
                description = description,
                amountRp = amountRp,
                paymentMethod = paymentMethod,
                vendorName = vendorName,
                paymentAccount = paymentAccount,
                receiptImageBase64 = receiptImageBase64,
                status = status
            )
        }
    }

    fun updateOperatingExpenseStatus(expenseId: String, targetStatus: OpexStatus) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { "Status OPEX diubah ke ${targetStatus.labelId}" }
        ) {
            ownerFinanceRepo.updateOperatingExpenseStatus(actor, expenseId, targetStatus)
        }
    }

    fun deleteOperatingExpense(expenseId: String) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { "Pengeluaran OPEX dihapus" }
        ) {
            ownerFinanceRepo.deleteOperatingExpense(actor, expenseId)
        }
    }

    fun saveFinancialTarget(
        targetMonthlyRevenueRp: Long,
        targetContributionMarginPct: Double,
        targetOperatingProfitMarginPct: Double,
        maxOpexRatioPct: Double,
        onSuccess: () -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = {
                onSuccess()
                "Target keuangan Owner berhasil disimpan"
            }
        ) {
            ownerFinanceRepo.saveFinancialTarget(
                actor = actor,
                targetMonthlyRevenueRp = targetMonthlyRevenueRp,
                targetContributionMarginPct = targetContributionMarginPct,
                targetOperatingProfitMarginPct = targetOperatingProfitMarginPct,
                maxOpexRatioPct = maxOpexRatioPct
            )
        }
    }

    fun saveOtherFinancialEntry(
        entryDateMillis: Long,
        entryType: OtherFinancialType,
        title: String,
        notes: String,
        amountRp: Long,
        onSuccess: () -> Unit = {}
    ) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = {
                onSuccess()
                "${entryType.labelId} berhasil dicatat"
            }
        ) {
            ownerFinanceRepo.saveOtherFinancialEntry(actor, entryDateMillis, entryType, title, notes, amountRp)
        }
    }

    fun deleteOtherFinancialEntry(entryId: String) {
        val actor = requireActor() ?: return
        launchAction(
            successMsg = { "Pos non-operasional dihapus" }
        ) {
            ownerFinanceRepo.deleteOtherFinancialEntry(actor, entryId)
        }
    }

    fun lockCurrentFinancialSnapshot() {
        val actor = requireActor() ?: return
        val analytics = _uiState.value.computeOwnerAnalytics() ?: run {
            _snackbar.tryEmit("Akses ditolak: Khusus Owner.")
            return
        }
        val c = analytics.current
        val snapshot = FinancialPeriodSnapshot(
            periodLabel = analytics.window.label,
            periodStartMillis = analytics.window.startMillis,
            periodEndMillis = analytics.window.endMillis,
            recognizedRevenueRp = c.recognizedRevenueRp,
            directMaterialCostRp = c.directMaterialCostRp,
            approvedTechnicianWagesRp = c.approvedTechnicianWagesRp,
            contributionProfitRp = c.contributionProfitRp,
            totalOpexRp = c.totalOpexRp,
            operatingProfitRp = c.operatingProfitRp,
            otherIncomeRp = c.otherIncomeRp,
            otherExpenseRp = c.otherExpenseRp,
            taxExpenseRp = c.taxExpenseRp,
            netProfitRp = c.netProfitRp,
            totalOrdersCount = c.newOrdersCount,
            totalPairsCount = c.completedPairsCount
        )
        launchAction(
            successMsg = { "Snapshot Laba Rugi ${analytics.window.label} berhasil dikunci permanen" }
        ) {
            ownerFinanceRepo.lockPeriodSnapshot(actor, snapshot)
        }
    }

    fun runAiFinancialAnalysis() {
        val state = _uiState.value
        if (!state.isOwner) {
            _snackbar.tryEmit("Akses ditolak: Analisis AI Keuangan khusus Owner.")
            return
        }
        val analytics = state.computeOwnerAnalytics() ?: return
        aiAnalysisJob?.cancel()
        aiAnalysisJob = viewModelScope.launch {
            aiFinancialAnalyst.streamExecutiveAnalysis(analytics).collect { aiState ->
                _uiState.update { it.copy(aiNarrativeState = aiState) }
            }
        }
    }
}
