package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CloudBackupManager
import com.example.data.firebase.CloudBackupMetadata
import com.example.data.firebase.CloudBackupOfflineException
import com.example.data.firebase.ValidatedCloudRestore
import com.example.data.local.CurrencyCode
import com.example.data.local.LoanDirection
import com.example.data.remote.RateFetchResult
import com.example.data.repository.AppSettings
import com.example.data.repository.BackupService
import com.example.data.repository.BudgetProgress
import com.example.data.repository.ExchangeRateRepository
import com.example.data.repository.FinanceRepository
import com.example.data.repository.FinanceTransaction
import com.example.data.repository.FixedExpenseItem
import com.example.data.repository.FixedExpenseMonthView
import com.example.data.repository.LoanRecord
import com.example.data.repository.MonthlySummary
import com.example.data.repository.RateSyncState
import com.example.data.repository.SixMonthPoint
import com.example.data.repository.ValidatedBackup
import com.example.domain.FinanceCalculator
import com.example.domain.LoanTotalsUsd
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal

data class MainUiState(
    val isLoading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val rateSync: RateSyncState = RateSyncState(),
    val totalBalanceUsd: BigDecimal = BigDecimal.ZERO,
    val balanceReferenceBs: BigDecimal? = null,
    val totalBalanceBs: BigDecimal = BigDecimal.ZERO,
    val balanceBsReferenceUsd: BigDecimal? = null,
    val transactions: List<FinanceTransaction> = emptyList(),
    val currentMonthSummary: MonthlySummary = MonthlySummary(
        monthKey = DateUtils.currentMonthKey(),
        totalIncomeUsd = BigDecimal.ZERO,
        totalExpenseUsd = BigDecimal.ZERO,
        differenceUsd = BigDecimal.ZERO,
        expenseVesOriginalTotal = BigDecimal.ZERO,
        expenseVesUsdEquivalent = BigDecimal.ZERO,
        expenseUsdDirectTotal = BigDecimal.ZERO,
        topExpenses = emptyList()
    ),
    val currentMonthBudget: BudgetProgress? = null,
    val loans: List<LoanRecord> = emptyList(),
    val loanTotalsUsd: LoanTotalsUsd = LoanTotalsUsd(BigDecimal.ZERO, BigDecimal.ZERO, false),
    val fixedExpenses: List<FixedExpenseItem> = emptyList()
)

data class CloudBackupUiState(
    val isBusy: Boolean = false,
    val busyLabel: String? = null,
    val hasCheckedCloud: Boolean = false,
    val cloudMetadata: CloudBackupMetadata? = null,
    val statusNotice: String? = null,
    val pendingOverwriteConfirm: CloudBackupMetadata? = null,
    val pendingRestoreConfirm: ValidatedCloudRestore? = null,
    val pendingDeleteConfirm: CloudBackupMetadata? = null
)

class MainViewModel(
    private val financeRepository: FinanceRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val backupRepository: BackupService,
    private val cloudBackupManager: CloudBackupManager? = null
) : ViewModel() {

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _pendingImportBackup = MutableStateFlow<ValidatedBackup?>(null)
    val pendingImportBackup: StateFlow<ValidatedBackup?> = _pendingImportBackup.asStateFlow()

    private val _cloudBackupState = MutableStateFlow(CloudBackupUiState())
    val cloudBackupState: StateFlow<CloudBackupUiState> = _cloudBackupState.asStateFlow()

    val uiState: StateFlow<MainUiState> = combine(
        financeRepository.observeSettings(),
        exchangeRateRepository.syncState,
        financeRepository.observeTransactions(),
        financeRepository.observeLoans(),
        financeRepository.observeFixedExpenses()
    ) { settings, rateSync, transactions, loans, fixedExpenses ->
        val totalBalanceUsd = FinanceCalculator.calculateTotalBalanceUsd(
            settings.initialBalanceUsd,
            transactions
        )
        val totalBalanceBs = FinanceCalculator.calculateTotalBalanceBs(transactions)
        val activeRate = settings.activeRate
        val balanceRefBs = if (activeRate != null && activeRate > BigDecimal.ZERO) {
            MoneyFormatter.convertUsdToBs(totalBalanceUsd, activeRate)
        } else {
            null
        }
        val balanceBsRefUsd = if (activeRate != null && activeRate > BigDecimal.ZERO) {
            MoneyFormatter.convertBsToUsd(totalBalanceBs, activeRate)
        } else {
            null
        }
        val currentMonthKey = DateUtils.currentMonthKey()
        val currentMonthSummary = FinanceCalculator.calculateMonthlySummary(
            currentMonthKey,
            transactions
        )
        val currentMonthBudget = FinanceCalculator.calculateBudgetProgress(
            settings.monthlyBudgetUsd,
            currentMonthSummary.totalExpenseUsd
        )
        val loanTotalsUsd = FinanceCalculator.calculateLoanTotalsUsd(loans, activeRate)

        MainUiState(
            isLoading = false,
            settings = settings,
            rateSync = rateSync,
            totalBalanceUsd = totalBalanceUsd,
            balanceReferenceBs = balanceRefBs,
            totalBalanceBs = totalBalanceBs,
            balanceBsReferenceUsd = balanceBsRefUsd,
            transactions = transactions,
            currentMonthSummary = currentMonthSummary,
            currentMonthBudget = currentMonthBudget,
            loans = loans,
            loanTotalsUsd = loanTotalsUsd,
            fixedExpenses = fixedExpenses
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    fun refreshExchangeRate(showSuccessFeedback: Boolean = false) {
        viewModelScope.launch {
            val res = exchangeRateRepository.refreshAutomaticRate()
            if (showSuccessFeedback) {
                val latestSettings = financeRepository.observeSettings().first()
                _snackbarMessages.tryEmit(formatRateRefreshMessage(res, latestSettings))
            }
        }
    }

    fun setManualRate(rate: BigDecimal) {
        viewModelScope.launch {
            try {
                exchangeRateRepository.setManualRate(rate)
                _snackbarMessages.tryEmit("Tasa manual guardada: ${MoneyFormatter.formatRate(rate)} Bs/USD")
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al guardar la tasa manual")
            }
        }
    }

    fun switchToAutomaticRate() {
        viewModelScope.launch {
            when (val res = exchangeRateRepository.switchToAutomaticRate()) {
                is RateFetchResult.Success -> {
                    _snackbarMessages.tryEmit(
                        "Tasa automática activada: ${MoneyFormatter.formatRate(res.medianRate)} Bs/USD"
                    )
                }
                is RateFetchResult.Failure -> {
                    _snackbarMessages.tryEmit(
                        "Modo automático activado, pero no se pudo consultar ahora."
                    )
                }
            }
        }
    }

    fun saveInitialBalance(amountUsd: BigDecimal, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            try {
                financeRepository.saveInitialBalance(amountUsd)
                _snackbarMessages.tryEmit("Saldo inicial guardado")
                onSaved?.invoke()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al guardar saldo inicial")
            }
        }
    }

    fun saveMonthlyBudget(budgetUsd: BigDecimal?) {
        viewModelScope.launch {
            try {
                financeRepository.saveMonthlyBudget(budgetUsd)
                if (budgetUsd == null) {
                    _snackbarMessages.tryEmit("Presupuesto mensual desactivado")
                } else {
                    _snackbarMessages.tryEmit(
                        "Presupuesto guardado: ${MoneyFormatter.formatUsd(budgetUsd)}"
                    )
                }
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al guardar presupuesto")
            }
        }
    }

    fun addIncome(
        amount: BigDecimal,
        description: String,
        dateKey: String,
        currency: CurrencyCode = CurrencyCode.USD,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                financeRepository.addIncome(amount, description, dateKey, currency)
                val msg = if (currency == CurrencyCode.VES) {
                    "Ingreso en bolívares registrado en Cuenta BDV"
                } else {
                    "Ingreso registrado"
                }
                _snackbarMessages.tryEmit(msg)
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al registrar ingreso")
            }
        }
    }

    fun updateIncome(
        id: Long,
        amount: BigDecimal,
        description: String,
        dateKey: String,
        currency: CurrencyCode = CurrencyCode.USD,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                financeRepository.updateIncome(id, amount, description, dateKey, currency)
                _snackbarMessages.tryEmit("Ingreso actualizado")
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al actualizar ingreso")
            }
        }
    }

    fun addExpense(
        description: String,
        currency: CurrencyCode,
        originalAmount: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        deductFromVesBalance: Boolean = false,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                financeRepository.addExpense(
                    description = description,
                    currency = currency,
                    originalAmount = originalAmount,
                    exchangeRate = exchangeRate,
                    dateKey = dateKey,
                    deductFromVesBalance = deductFromVesBalance
                )
                val msg = if (currency == CurrencyCode.VES && deductFromVesBalance) {
                    "Gasto descontado de Cuenta BDV"
                } else {
                    "Gasto registrado"
                }
                _snackbarMessages.tryEmit(msg)
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al registrar gasto")
            }
        }
    }

    fun updateExpense(
        id: Long,
        description: String,
        currency: CurrencyCode,
        originalAmount: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        deductFromVesBalance: Boolean = false,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                financeRepository.updateExpense(
                    id = id,
                    description = description,
                    currency = currency,
                    originalAmount = originalAmount,
                    exchangeRate = exchangeRate,
                    dateKey = dateKey,
                    deductFromVesBalance = deductFromVesBalance
                )
                _snackbarMessages.tryEmit("Gasto actualizado")
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al actualizar gasto")
            }
        }
    }

    fun addP2pTransfer(
        isSellingUsdt: Boolean,
        inputAmount: BigDecimal,
        exchangeRate: BigDecimal,
        dateKey: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                financeRepository.addP2pTransfer(
                    isSellingUsdt = isSellingUsdt,
                    inputAmount = inputAmount,
                    exchangeRate = exchangeRate,
                    dateKey = dateKey
                )
                val msg = if (isSellingUsdt) {
                    val bs = MoneyFormatter.convertUsdToBs(inputAmount, exchangeRate)
                    "P2P registrado: -${MoneyFormatter.formatUsdt(inputAmount)} → +${MoneyFormatter.formatBs(bs)} en BDV"
                } else {
                    val usd = MoneyFormatter.convertBsToUsd(inputAmount, exchangeRate)
                    "P2P registrado: -${MoneyFormatter.formatBs(inputAmount)} en BDV → +${MoneyFormatter.formatUsdt(usd)}"
                }
                _snackbarMessages.tryEmit(msg)
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al registrar cambio P2P")
            }
        }
    }

    fun updateLoanPayment(
        transactionId: Long,
        amountInLoanCurrency: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        description: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                financeRepository.updateLoanPayment(
                    transactionId = transactionId,
                    amountInLoanCurrency = amountInLoanCurrency,
                    exchangeRate = exchangeRate,
                    dateKey = dateKey,
                    description = description
                )
                _snackbarMessages.tryEmit("Abono actualizado")
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al actualizar abono")
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            try {
                financeRepository.deleteTransaction(id)
                _snackbarMessages.tryEmit("Movimiento eliminado")
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al eliminar movimiento")
            }
        }
    }

    fun addLoan(
        direction: LoanDirection,
        personName: String,
        description: String,
        currency: CurrencyCode,
        principalAmount: BigDecimal,
        dateKey: String,
        dueDateKey: String?,
        affectsInitialBalance: Boolean,
        exchangeRate: BigDecimal?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                financeRepository.addLoan(
                    direction = direction,
                    personName = personName,
                    description = description,
                    currency = currency,
                    principalAmount = principalAmount,
                    dateKey = dateKey,
                    dueDateKey = dueDateKey,
                    affectsInitialBalance = affectsInitialBalance,
                    exchangeRate = exchangeRate
                )
                _snackbarMessages.tryEmit("Préstamo registrado")
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al registrar préstamo")
            }
        }
    }

    fun addLoanPayment(
        loanId: Long,
        amountInLoanCurrency: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        note: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                financeRepository.addLoanPayment(
                    loanId = loanId,
                    amountInLoanCurrency = amountInLoanCurrency,
                    exchangeRate = exchangeRate,
                    dateKey = dateKey,
                    note = note
                )
                _snackbarMessages.tryEmit("Abono registrado")
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al registrar abono")
            }
        }
    }

    fun deleteLoan(loanId: Long) {
        viewModelScope.launch {
            try {
                financeRepository.deleteLoan(loanId)
                _snackbarMessages.tryEmit("Préstamo eliminado")
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al eliminar préstamo")
            }
        }
    }

    fun saveFixedExpense(
        id: Long?,
        name: String,
        amount: BigDecimal,
        currency: CurrencyCode,
        dueDayOfMonth: Int,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                financeRepository.saveFixedExpense(id, name, amount, currency, dueDayOfMonth)
                _snackbarMessages.tryEmit(if (id == null) "Gasto fijo creado" else "Gasto fijo actualizado")
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al guardar gasto fijo")
            }
        }
    }

    fun deleteFixedExpense(id: Long) {
        viewModelScope.launch {
            try {
                financeRepository.deleteFixedExpense(id)
                _snackbarMessages.tryEmit("Gasto fijo eliminado")
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al eliminar gasto fijo")
            }
        }
    }

    fun markFixedExpensePaid(
        fixedExpenseId: Long,
        monthKey: String,
        confirmedAmount: BigDecimal,
        confirmedDateKey: String,
        confirmedRate: BigDecimal?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val result = financeRepository.markFixedExpensePaid(
                fixedExpenseId = fixedExpenseId,
                monthKey = monthKey,
                confirmedAmount = confirmedAmount,
                confirmedDateKey = confirmedDateKey,
                confirmedRate = confirmedRate
            )
            result.onSuccess {
                _snackbarMessages.tryEmit("Gasto fijo marcado como pagado")
                onDone()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "No se pudo registrar el pago")
            }
        }
    }

    suspend fun exportBackupJson(): String = backupRepository.exportToJson()

    fun prepareBackupImport(rawJson: String) {
        backupRepository.parseAndValidate(rawJson)
            .onSuccess { validated ->
                _pendingImportBackup.value = validated
            }
            .onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Archivo de respaldo inválido")
            }
    }

    fun cancelBackupImport() {
        _pendingImportBackup.value = null
    }

    fun confirmBackupImport() {
        val validated = _pendingImportBackup.value ?: return
        viewModelScope.launch {
            try {
                backupRepository.replaceAllData(validated)
                _pendingImportBackup.value = null
                _snackbarMessages.tryEmit("Respaldo restaurado correctamente")
            } catch (e: Exception) {
                _pendingImportBackup.value = null
                _snackbarMessages.tryEmit("Error al restaurar respaldo: ${e.message ?: "desconocido"}")
            }
        }
    }

    // --- Manual Firebase Cloud Backup (strictly user-triggered, never auto-syncs) ---

    fun clearCloudBackupStateOnSignOut() {
        _cloudBackupState.value = CloudBackupUiState()
    }

    fun refreshCloudBackupInfo(userId: String, showErrorSnackbar: Boolean = false) {
        val manager = cloudBackupManager ?: return
        if (_cloudBackupState.value.isBusy) return
        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(isBusy = true, busyLabel = "Consultando respaldo en la nube...", statusNotice = null)
            }
            manager.fetchCloudBackupInfo(userId)
                .onSuccess { metadata ->
                    _cloudBackupState.update {
                        it.copy(
                            isBusy = false,
                            busyLabel = null,
                            hasCheckedCloud = true,
                            cloudMetadata = metadata,
                            statusNotice = null
                        )
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: "No se pudo consultar el respaldo en la nube."
                    _cloudBackupState.update {
                        it.copy(
                            isBusy = false,
                            busyLabel = null,
                            statusNotice = if (err is CloudBackupOfflineException) {
                                "Sin conexión para consultar la nube."
                            } else {
                                msg
                            }
                        )
                    }
                    if (showErrorSnackbar) {
                        _snackbarMessages.tryEmit(msg)
                    }
                }
        }
    }

    fun requestUploadCloudBackup(userId: String) {
        val manager = cloudBackupManager ?: return
        if (_cloudBackupState.value.isBusy) return
        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(isBusy = true, busyLabel = "Verificando respaldo existente...", statusNotice = null)
            }
            manager.fetchCloudBackupInfo(userId)
                .onSuccess { existing ->
                    if (existing != null) {
                        _cloudBackupState.update {
                            it.copy(
                                isBusy = false,
                                busyLabel = null,
                                hasCheckedCloud = true,
                                cloudMetadata = existing,
                                pendingOverwriteConfirm = existing
                            )
                        }
                    } else {
                        performUploadCloudBackup(userId)
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: "No se pudo conectar con Firebase."
                    _cloudBackupState.update {
                        it.copy(isBusy = false, busyLabel = null, statusNotice = msg)
                    }
                    _snackbarMessages.tryEmit(msg)
                }
        }
    }

    fun confirmUploadCloudBackup(userId: String) {
        if (_cloudBackupState.value.isBusy) return
        _cloudBackupState.update { it.copy(pendingOverwriteConfirm = null) }
        viewModelScope.launch {
            performUploadCloudBackup(userId)
        }
    }

    private suspend fun performUploadCloudBackup(userId: String) {
        val manager = cloudBackupManager ?: return
        _cloudBackupState.update {
            it.copy(isBusy = true, busyLabel = "Guardando respaldo en la nube...", statusNotice = null)
        }
        manager.uploadManualBackup(userId)
            .onSuccess { confirmed ->
                _cloudBackupState.update {
                    it.copy(
                        isBusy = false,
                        busyLabel = null,
                        hasCheckedCloud = true,
                        cloudMetadata = confirmed,
                        statusNotice = null
                    )
                }
                val dateLabel = confirmed.confirmedAtMillis?.let { DateUtils.formatDateTime(it) } ?: "confirmado"
                _snackbarMessages.tryEmit("Respaldo guardado en la nube ($dateLabel).")
            }
            .onFailure { err ->
                val msg = err.message ?: "No se pudo guardar el respaldo en la nube."
                _cloudBackupState.update {
                    it.copy(isBusy = false, busyLabel = null, statusNotice = msg)
                }
                _snackbarMessages.tryEmit(msg)
            }
    }

    fun requestRestoreFromCloud(userId: String) {
        val manager = cloudBackupManager ?: return
        if (_cloudBackupState.value.isBusy) return
        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(isBusy = true, busyLabel = "Descargando y validando respaldo...", statusNotice = null)
            }
            manager.downloadAndValidateCloudBackup(userId)
                .onSuccess { validatedRestore ->
                    _cloudBackupState.update {
                        it.copy(
                            isBusy = false,
                            busyLabel = null,
                            hasCheckedCloud = true,
                            cloudMetadata = validatedRestore.metadata,
                            pendingRestoreConfirm = validatedRestore
                        )
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: "No se pudo descargar el respaldo desde la nube."
                    _cloudBackupState.update {
                        it.copy(isBusy = false, busyLabel = null, statusNotice = msg)
                    }
                    _snackbarMessages.tryEmit(msg)
                }
        }
    }

    fun confirmRestoreFromCloud() {
        val manager = cloudBackupManager ?: return
        val pending = _cloudBackupState.value.pendingRestoreConfirm ?: return
        if (_cloudBackupState.value.isBusy) return
        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(
                    isBusy = true,
                    busyLabel = "Restaurando datos en el dispositivo...",
                    pendingRestoreConfirm = null
                )
            }
            manager.applyCloudRestore(pending.validatedBackup)
                .onSuccess {
                    _cloudBackupState.update { it.copy(isBusy = false, busyLabel = null) }
                    _snackbarMessages.tryEmit("Respaldo restaurado desde la nube correctamente.")
                }
                .onFailure { err ->
                    val msg = err.message ?: "Error al aplicar el respaldo en este dispositivo."
                    _cloudBackupState.update {
                        it.copy(isBusy = false, busyLabel = null, statusNotice = msg)
                    }
                    _snackbarMessages.tryEmit(msg)
                }
        }
    }

    fun requestDeleteCloudBackup(userId: String) {
        val manager = cloudBackupManager ?: return
        if (_cloudBackupState.value.isBusy) return
        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(isBusy = true, busyLabel = "Consultando respaldo en la nube...", statusNotice = null)
            }
            manager.fetchCloudBackupInfo(userId)
                .onSuccess { existing ->
                    if (existing == null) {
                        _cloudBackupState.update {
                            it.copy(
                                isBusy = false,
                                busyLabel = null,
                                hasCheckedCloud = true,
                                cloudMetadata = null
                            )
                        }
                        _snackbarMessages.tryEmit("No hay ningún respaldo guardado en la nube para eliminar.")
                    } else {
                        _cloudBackupState.update {
                            it.copy(
                                isBusy = false,
                                busyLabel = null,
                                hasCheckedCloud = true,
                                cloudMetadata = existing,
                                pendingDeleteConfirm = existing
                            )
                        }
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: "No se pudo consultar el respaldo en la nube."
                    _cloudBackupState.update {
                        it.copy(isBusy = false, busyLabel = null, statusNotice = msg)
                    }
                    _snackbarMessages.tryEmit(msg)
                }
        }
    }

    fun confirmDeleteCloudBackup(userId: String) {
        val manager = cloudBackupManager ?: return
        if (_cloudBackupState.value.isBusy) return
        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(
                    isBusy = true,
                    busyLabel = "Eliminando respaldo de la nube...",
                    pendingDeleteConfirm = null,
                    statusNotice = null
                )
            }
            manager.deleteCloudBackup(userId)
                .onSuccess {
                    _cloudBackupState.update {
                        it.copy(
                            isBusy = false,
                            busyLabel = null,
                            hasCheckedCloud = true,
                            cloudMetadata = null,
                            statusNotice = null
                        )
                    }
                    _snackbarMessages.tryEmit("Respaldo eliminado de la nube. Tus datos locales no cambiaron.")
                }
                .onFailure { err ->
                    val msg = err.message ?: "No se pudo eliminar el respaldo de la nube."
                    _cloudBackupState.update {
                        it.copy(isBusy = false, busyLabel = null, statusNotice = msg)
                    }
                    _snackbarMessages.tryEmit(msg)
                }
        }
    }

    fun dismissCloudBackupDialogs() {
        _cloudBackupState.update {
            it.copy(
                pendingOverwriteConfirm = null,
                pendingRestoreConfirm = null,
                pendingDeleteConfirm = null
            )
        }
    }

    fun postMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    fun monthlySummaryFor(monthKey: String): MonthlySummary =
        FinanceCalculator.calculateMonthlySummary(monthKey, uiState.value.transactions)

    fun sixMonthSeriesFor(endMonthKey: String): List<SixMonthPoint> =
        FinanceCalculator.calculateSixMonthSeries(endMonthKey, uiState.value.transactions)

    fun fixedExpensesForMonth(monthKey: String): List<FixedExpenseMonthView> =
        FinanceCalculator.buildFixedExpensesForMonth(
            uiState.value.fixedExpenses,
            uiState.value.transactions,
            monthKey
        )

    companion object {
        fun formatRateRefreshMessage(result: RateFetchResult, settings: AppSettings): String {
            return when (result) {
                is RateFetchResult.Success -> {
                    val autoFormatted = MoneyFormatter.formatRate(result.medianRate)
                    val manualRate = settings.manualRate
                    if (settings.isUsingManualRate && manualRate != null) {
                        val manualFormatted = MoneyFormatter.formatRate(manualRate)
                        "Referencia automática actualizada ($autoFormatted Bs/USD). Sigue activa la tasa manual ($manualFormatted Bs/USD)."
                    } else {
                        "Tasa actualizada: $autoFormatted Bs/USD"
                    }
                }
                is RateFetchResult.Failure -> {
                    "No se pudo actualizar la tasa. ${result.reason}"
                }
            }
        }
    }

    class Factory(
        private val financeRepository: FinanceRepository,
        private val exchangeRateRepository: ExchangeRateRepository,
        private val backupRepository: BackupService,
        private val cloudBackupManager: CloudBackupManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                financeRepository = financeRepository,
                exchangeRateRepository = exchangeRateRepository,
                backupRepository = backupRepository,
                cloudBackupManager = cloudBackupManager
            ) as T
        }
    }
}
