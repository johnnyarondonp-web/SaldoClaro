package com.example.data.local

enum class CurrencyCode {
    USD,
    VES;

    companion object {
        fun fromStringOrNull(value: String?): CurrencyCode? =
            entries.firstOrNull { it.name == value }
    }
}

enum class TransactionType {
    INCOME,
    EXPENSE,
    LOAN_GIVEN,
    LOAN_RECEIVED,
    LOAN_PAYMENT_RECEIVED,
    LOAN_PAYMENT_MADE;

    fun isLoanMovement(): Boolean =
        this == LOAN_GIVEN || this == LOAN_RECEIVED ||
            this == LOAN_PAYMENT_RECEIVED || this == LOAN_PAYMENT_MADE

    /**
     * Sign of this transaction's impact on total USD balance (+1 or -1).
     */
    fun balanceSign(): Int = when (this) {
        INCOME, LOAN_RECEIVED, LOAN_PAYMENT_RECEIVED -> 1
        EXPENSE, LOAN_GIVEN, LOAN_PAYMENT_MADE -> -1
    }

    companion object {
        fun fromStringOrNull(value: String?): TransactionType? =
            entries.firstOrNull { it.name == value }
    }
}

enum class LoanDirection {
    OWED_TO_ME,
    I_OWE;

    companion object {
        fun fromStringOrNull(value: String?): LoanDirection? =
            entries.firstOrNull { it.name == value }
    }
}

enum class LoanStatus {
    PENDING,
    PARTIAL,
    PAID
}

enum class FixedExpenseStatus {
    OVERDUE,
    PENDING,
    PAID
}
