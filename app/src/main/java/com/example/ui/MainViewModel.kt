package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CurrencyCode
import com.example.data.local.LoanDirection
import com.example.data.remote.RateFetchResult
import com.example.data.repository.AppSettings
import com.example.data.repository.BackupRepository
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
import kotlinx.coroutines.launch
import java.math.BigDecimal

data class MainUiState(
    val isLoading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val rateSync: RateSyncState = RateSyncState(),
    val totalBalanceUsd: BigDecimal = BigDecimal.ZERO,
    val balanceReferenceBs: BigDecimal? = null,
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

class MainViewModel(
    private val financeRepository: FinanceRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val backupRepository: BackupRepository
) : ViewModel() {

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _pendingImportBackup = MutableStateFlow<ValidatedBackup?>(null)
    val pendingImportBackup: StateFlow<ValidatedBackup?> = _pendingImportBackup.asStateFlow()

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
        val activeRate = settings.activeRate
        val balanceRefBs = if (activeRate != null && activeRate > BigDecimal.ZERO) {
            MoneyFormatter.convertUsdToBs(totalBalanceUsd, activeRate)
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

    fun addIncome(amountUsdt: BigDecimal, description: String, dateKey: String, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                financeRepository.addIncome(amountUsdt, description, dateKey)
                _snackbarMessages.tryEmit("Ingreso registrado")
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al registrar ingreso")
            }
        }
    }

    fun updateIncome(id: Long, amountUsdt: BigDecimal, description: String, dateKey: String, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                financeRepository.updateIncome(id, amountUsdt, description, dateKey)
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
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                financeRepository.addExpense(
                    description = description,
                    currency = currency,
                    originalAmount = originalAmount,
                    exchangeRate = exchangeRate,
                    dateKey = dateKey
                )
                _snackbarMessages.tryEmit("Gasto registrado")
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
                    dateKey = dateKey
                )
                _snackbarMessages.tryEmit("Gasto actualizado")
                onDone()
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Error al actualizar gasto")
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
        private val backupRepository: BackupRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(financeRepository, exchangeRateRepository, backupRepository) as T
        }
    }
}
