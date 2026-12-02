package com.example.data.repository

import com.example.data.local.CurrencyCode
import com.example.data.local.FixedExpenseStatus
import com.example.data.local.LoanDirection
import com.example.data.local.LoanStatus
import com.example.data.local.TransactionType
import java.math.BigDecimal

data class AppSettings(
    val initialBalanceUsd: BigDecimal = BigDecimal.ZERO,
    val isInitialBalanceConfigured: Boolean = false,
    val autoRate: BigDecimal? = null,
    val autoRateUpdatedAtMillis: Long? = null,
    val manualRate: BigDecimal? = null,
    val manualRateUpdatedAtMillis: Long? = null,
    val isManualRate: Boolean = false,
    val monthlyBudgetUsd: BigDecimal? = null
) {
    val activeRate: BigDecimal?
        get() = if (isManualRate) manualRate ?: autoRate else autoRate

    val activeRateUpdatedAtMillis: Long?
        get() = if (isManualRate) manualRateUpdatedAtMillis ?: autoRateUpdatedAtMillis else autoRateUpdatedAtMillis

    val isUsingManualRate: Boolean
        get() = isManualRate && manualRate != null
}

data class FinanceTransaction(
    val id: Long,
    val type: TransactionType,
    val description: String,
    val currency: CurrencyCode,
    val originalAmount: BigDecimal,
    val exchangeRate: BigDecimal?,
    val usdEquivalent: BigDecimal,
    val dateKey: String,
    val createdAtMillis: Long,
    val affectsBalance: Boolean,
    val loanId: Long?,
    val fixedExpenseId: Long?,
    val fixedExpenseMonthKey: String?
) {
    val isP2pTransfer: Boolean
        get() = exchangeRate != null &&
            (type == TransactionType.INCOME || type == TransactionType.EXPENSE) &&
            (description.startsWith("Venta P2P") || description.startsWith("Compra P2P"))
}

data class LoanRecord(
    val id: Long,
    val direction: LoanDirection,
    val personName: String,
    val description: String,
    val currency: CurrencyCode,
    val principalAmount: BigDecimal,
    val paidAmount: BigDecimal,
    val pendingAmount: BigDecimal,
    val status: LoanStatus,
    val isOverdue: Boolean,
    val dateKey: String,
    val dueDateKey: String?,
    val affectsInitialBalance: Boolean,
    val initialExchangeRate: BigDecimal?,
    val initialUsdEquivalent: BigDecimal?,
    val payments: List<FinanceTransaction>,
    val createdAtMillis: Long
)

data class FixedExpenseItem(
    val id: Long,
    val name: String,
    val amount: BigDecimal,
    val currency: CurrencyCode,
    val dueDayOfMonth: Int,
    val createdAtMillis: Long
)

data class FixedExpenseMonthView(
    val item: FixedExpenseItem,
    val monthKey: String,
    val resolvedDueDateKey: String,
    val status: FixedExpenseStatus,
    val paidTransaction: FinanceTransaction?
)

data class MonthlySummary(
    val monthKey: String,
    val totalIncomeUsd: BigDecimal,
    val totalExpenseUsd: BigDecimal,
    val differenceUsd: BigDecimal,
    val expenseVesOriginalTotal: BigDecimal,
    val expenseVesUsdEquivalent: BigDecimal,
    val expenseUsdDirectTotal: BigDecimal,
    val topExpenses: List<FinanceTransaction>
)

data class SixMonthPoint(
    val monthKey: String,
    val shortLabel: String,
    val incomeUsd: BigDecimal,
    val expenseUsd: BigDecimal
)

data class BudgetProgress(
    val budgetUsd: BigDecimal,
    val spentUsd: BigDecimal,
    val availableUsd: BigDecimal,
    val percentUsed: BigDecimal,
    val isWarning80: Boolean,
    val isExceeded: Boolean
)
