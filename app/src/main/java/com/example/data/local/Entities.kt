package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val initialBalanceUsd: String = "0",
    val isInitialBalanceConfigured: Boolean = false,
    val autoRate: String? = null,
    val autoRateUpdatedAtMillis: Long? = null,
    val manualRate: String? = null,
    val manualRateUpdatedAtMillis: Long? = null,
    val isManualRate: Boolean = false,
    val monthlyBudgetUsd: String? = null
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["dateKey"]),
        Index(value = ["loanId"]),
        Index(value = ["fixedExpenseId", "fixedExpenseMonthKey"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val description: String,
    val currency: String,
    val originalAmount: String,
    val exchangeRate: String? = null,
    val usdEquivalent: String,
    val dateKey: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val affectsBalance: Boolean = true,
    val loanId: Long? = null,
    val fixedExpenseId: Long? = null,
    val fixedExpenseMonthKey: String? = null
)

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val direction: String,
    val personName: String,
    val description: String,
    val currency: String,
    val principalAmount: String,
    val dateKey: String,
    val dueDateKey: String? = null,
    val affectsInitialBalance: Boolean = true,
    val initialExchangeRate: String? = null,
    val initialUsdEquivalent: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "fixed_expenses")
data class FixedExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val amount: String,
    val currency: String,
    val dueDayOfMonth: Int,
    val createdAtMillis: Long = System.currentTimeMillis()
)
