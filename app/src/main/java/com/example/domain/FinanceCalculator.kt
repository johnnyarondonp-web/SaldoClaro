package com.example.domain

import com.example.data.local.CurrencyCode
import com.example.data.local.FixedExpenseStatus
import com.example.data.local.LoanDirection
import com.example.data.local.TransactionType
import com.example.data.repository.BudgetProgress
import com.example.data.repository.FinanceTransaction
import com.example.data.repository.FixedExpenseItem
import com.example.data.repository.FixedExpenseMonthView
import com.example.data.repository.LoanRecord
import com.example.data.repository.MonthlySummary
import com.example.data.repository.SixMonthPoint
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import java.math.BigDecimal
import java.math.RoundingMode

data class LoanTotalsUsd(
    val owedToMeUsd: BigDecimal,
    val iOweUsd: BigDecimal,
    val hasUnconvertedVes: Boolean
)

object FinanceCalculator {

    fun calculateTotalBalanceUsd(
        initialBalanceUsd: BigDecimal,
        transactions: List<FinanceTransaction>
    ): BigDecimal {
        var balance = initialBalanceUsd
        for (tx in transactions) {
            if (!tx.affectsBalance) continue
            balance = if (tx.type.balanceSign() >= 0) {
                balance.add(tx.usdEquivalent)
            } else {
                balance.subtract(tx.usdEquivalent)
            }
        }
        return balance
    }

    fun calculateTotalBalanceBs(
        transactions: List<FinanceTransaction>
    ): BigDecimal {
        var balanceBs = BigDecimal.ZERO
        for (tx in transactions) {
            if (tx.currency != CurrencyCode.VES) continue
            when {
                tx.type == TransactionType.INCOME -> {
                    balanceBs = balanceBs.add(tx.originalAmount)
                }
                tx.type == TransactionType.EXPENSE && !tx.affectsBalance -> {
                    balanceBs = balanceBs.subtract(tx.originalAmount)
                }
            }
        }
        return balanceBs
    }

    fun calculatePagoMovilCommission(baseAmountBs: BigDecimal): BigDecimal {
        if (baseAmountBs <= BigDecimal.ZERO) return BigDecimal.ZERO
        val percentageFee = baseAmountBs
            .multiply(BigDecimal("0.003"))
            .setScale(2, RoundingMode.HALF_UP)
        val minimumFee = BigDecimal("14.00")
        return if (percentageFee < minimumFee) minimumFee else percentageFee
    }

    fun calculateMonthlySummary(
        monthKey: String,
        transactions: List<FinanceTransaction>
    ): MonthlySummary {
        val monthTxs = transactions.filter { DateUtils.monthKeyOf(it.dateKey) == monthKey }
        val incomes = monthTxs.filter { it.type == TransactionType.INCOME && !it.isP2pTransfer }
        val expenses = monthTxs.filter { it.type == TransactionType.EXPENSE && !it.isP2pTransfer }

        val totalIncomeUsd = incomes.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.usdEquivalent) }
        val totalExpenseUsd = expenses.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.usdEquivalent) }

        val vesExpenses = expenses.filter { it.currency == CurrencyCode.VES }
        val usdExpenses = expenses.filter { it.currency == CurrencyCode.USD }

        val vesOriginal = vesExpenses.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.originalAmount) }
        val vesUsd = vesExpenses.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.usdEquivalent) }
        val usdDirect = usdExpenses.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.usdEquivalent) }

        val topExpenses = expenses
            .sortedWith(compareByDescending<FinanceTransaction> { it.usdEquivalent }.thenByDescending { it.dateKey })
            .take(10)

        return MonthlySummary(
            monthKey = monthKey,
            totalIncomeUsd = totalIncomeUsd,
            totalExpenseUsd = totalExpenseUsd,
            differenceUsd = totalIncomeUsd.subtract(totalExpenseUsd),
            expenseVesOriginalTotal = vesOriginal,
            expenseVesUsdEquivalent = vesUsd,
            expenseUsdDirectTotal = usdDirect,
            topExpenses = topExpenses
        )
    }

    fun calculateSixMonthSeries(
        endMonthKey: String,
        transactions: List<FinanceTransaction>
    ): List<SixMonthPoint> {
        val months = DateUtils.lastNMonths(endMonthKey, 6)
        val byMonth = transactions.groupBy { DateUtils.monthKeyOf(it.dateKey) }
        return months.map { mk ->
            val list = byMonth[mk].orEmpty()
            val income = list.filter { it.type == TransactionType.INCOME && !it.isP2pTransfer }
                .fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.usdEquivalent) }
            val expense = list.filter { it.type == TransactionType.EXPENSE && !it.isP2pTransfer }
                .fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.usdEquivalent) }
            SixMonthPoint(
                monthKey = mk,
                shortLabel = DateUtils.formatShortMonthLabel(mk),
                incomeUsd = income,
                expenseUsd = expense
            )
        }
    }

    fun calculateBudgetProgress(
        budgetUsd: BigDecimal?,
        monthExpenseUsd: BigDecimal
    ): BudgetProgress? {
        if (budgetUsd == null || budgetUsd <= BigDecimal.ZERO) return null
        val available = budgetUsd.subtract(monthExpenseUsd)
        val percent = monthExpenseUsd
            .multiply(BigDecimal(100))
            .divide(budgetUsd, 2, RoundingMode.HALF_UP)
        val isExceeded = monthExpenseUsd > budgetUsd
        val isWarning80 = !isExceeded && percent >= BigDecimal("80")
        return BudgetProgress(
            budgetUsd = budgetUsd,
            spentUsd = monthExpenseUsd,
            availableUsd = available,
            percentUsed = percent,
            isWarning80 = isWarning80,
            isExceeded = isExceeded
        )
    }

    fun calculateLoanTotalsUsd(
        loans: List<LoanRecord>,
        activeRate: BigDecimal?
    ): LoanTotalsUsd {
        var owedToMe = BigDecimal.ZERO
        var iOwe = BigDecimal.ZERO
        var hasUnconverted = false

        for (loan in loans) {
            if (loan.pendingAmount <= BigDecimal.ZERO) continue
            val pendingUsd = when (loan.currency) {
                CurrencyCode.USD -> loan.pendingAmount
                CurrencyCode.VES -> {
                    if (activeRate != null && activeRate > BigDecimal.ZERO) {
                        MoneyFormatter.convertBsToUsd(loan.pendingAmount, activeRate)
                    } else {
                        hasUnconverted = true
                        BigDecimal.ZERO
                    }
                }
            }
            if (loan.direction == LoanDirection.OWED_TO_ME) {
                owedToMe = owedToMe.add(pendingUsd)
            } else {
                iOwe = iOwe.add(pendingUsd)
            }
        }
        return LoanTotalsUsd(
            owedToMeUsd = owedToMe,
            iOweUsd = iOwe,
            hasUnconvertedVes = hasUnconverted
        )
    }

    fun buildFixedExpensesForMonth(
        items: List<FixedExpenseItem>,
        transactions: List<FinanceTransaction>,
        monthKey: String,
        todayKey: String = DateUtils.todayKey()
    ): List<FixedExpenseMonthView> {
        val paidByFixedId = transactions
            .filter { it.fixedExpenseId != null && it.fixedExpenseMonthKey == monthKey }
            .associateBy { it.fixedExpenseId!! }

        return items.map { item ->
            val dueDateKey = DateUtils.resolveDueDateForMonth(monthKey, item.dueDayOfMonth)
            val paidTx = paidByFixedId[item.id]
            val status = when {
                paidTx != null -> FixedExpenseStatus.PAID
                dueDateKey < todayKey -> FixedExpenseStatus.OVERDUE
                else -> FixedExpenseStatus.PENDING
            }
            FixedExpenseMonthView(
                item = item,
                monthKey = monthKey,
                resolvedDueDateKey = dueDateKey,
                status = status,
                paidTransaction = paidTx
            )
        }.sortedWith(
            compareBy<FixedExpenseMonthView> {
                when (it.status) {
                    FixedExpenseStatus.OVERDUE -> 0
                    FixedExpenseStatus.PENDING -> 1
                    FixedExpenseStatus.PAID -> 2
                }
            }.thenBy { it.resolvedDueDateKey }
        )
    }
}
