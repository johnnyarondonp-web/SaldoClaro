package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettingsEntity
import com.example.data.local.CurrencyCode
import com.example.data.local.FixedExpenseEntity
import com.example.data.local.LoanDirection
import com.example.data.local.LoanEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.math.BigDecimal

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val app: String = "SaldoClaro",
    val exportedAtMillis: Long,
    val settings: BackupSettings,
    val transactions: List<BackupTransaction>,
    val loans: List<BackupLoan>,
    val fixedExpenses: List<BackupFixedExpense>
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@JsonClass(generateAdapter = true)
data class BackupSettings(
    val initialBalanceUsd: String,
    val isInitialBalanceConfigured: Boolean,
    val autoRate: String?,
    val autoRateUpdatedAtMillis: Long?,
    val manualRate: String?,
    val manualRateUpdatedAtMillis: Long?,
    val isManualRate: Boolean,
    val monthlyBudgetUsd: String?
)

@JsonClass(generateAdapter = true)
data class BackupTransaction(
    val id: Long,
    val type: String,
    val description: String,
    val currency: String,
    val originalAmount: String,
    val exchangeRate: String?,
    val usdEquivalent: String,
    val dateKey: String,
    val createdAtMillis: Long,
    val affectsBalance: Boolean,
    val loanId: Long?,
    val fixedExpenseId: Long?,
    val fixedExpenseMonthKey: String?
)

@JsonClass(generateAdapter = true)
data class BackupLoan(
    val id: Long,
    val direction: String,
    val personName: String,
    val description: String,
    val currency: String,
    val principalAmount: String,
    val dateKey: String,
    val dueDateKey: String?,
    val affectsInitialBalance: Boolean,
    val initialExchangeRate: String?,
    val initialUsdEquivalent: String?,
    val createdAtMillis: Long
)

@JsonClass(generateAdapter = true)
data class BackupFixedExpense(
    val id: Long,
    val name: String,
    val amount: String,
    val currency: String,
    val dueDayOfMonth: Int,
    val createdAtMillis: Long
)

data class ValidatedBackup(
    val payload: BackupPayload,
    val transactionCount: Int,
    val loanCount: Int,
    val fixedExpenseCount: Int
)

interface BackupService {
    suspend fun exportToJson(): String
    fun parseAndValidate(json: String): Result<ValidatedBackup>
    suspend fun replaceAllData(validated: ValidatedBackup)
}

class BackupRepository(
    private val settingsDao: com.example.data.local.AppSettingsDao,
    private val transactionDao: com.example.data.local.TransactionDao,
    private val loanDao: com.example.data.local.LoanDao,
    private val fixedExpenseDao: com.example.data.local.FixedExpenseDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit,
    private val moshi: Moshi,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : BackupService {
    constructor(
        database: AppDatabase,
        moshi: Moshi,
        clock: () -> Long = { System.currentTimeMillis() }
    ) : this(
        settingsDao = database.appSettingsDao(),
        transactionDao = database.transactionDao(),
        loanDao = database.loanDao(),
        fixedExpenseDao = database.fixedExpenseDao(),
        runInTransaction = { block -> database.withTransaction { block() } },
        moshi = moshi,
        clock = clock
    )

    private val adapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    override suspend fun exportToJson(): String {
        val settings = settingsDao.getSettings() ?: AppSettingsEntity()
        val transactions = transactionDao.getAll()
        val loans = loanDao.getAll()
        val fixedExpenses = fixedExpenseDao.getAll()

        val payload = BackupPayload(
            schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtMillis = clock(),
            settings = BackupSettings(
                initialBalanceUsd = settings.initialBalanceUsd,
                isInitialBalanceConfigured = settings.isInitialBalanceConfigured,
                autoRate = settings.autoRate,
                autoRateUpdatedAtMillis = settings.autoRateUpdatedAtMillis,
                manualRate = settings.manualRate,
                manualRateUpdatedAtMillis = settings.manualRateUpdatedAtMillis,
                isManualRate = settings.isManualRate,
                monthlyBudgetUsd = settings.monthlyBudgetUsd
            ),
            transactions = transactions.map {
                BackupTransaction(
                    id = it.id,
                    type = it.type,
                    description = it.description,
                    currency = it.currency,
                    originalAmount = it.originalAmount,
                    exchangeRate = it.exchangeRate,
                    usdEquivalent = it.usdEquivalent,
                    dateKey = it.dateKey,
                    createdAtMillis = it.createdAtMillis,
                    affectsBalance = it.affectsBalance,
                    loanId = it.loanId,
                    fixedExpenseId = it.fixedExpenseId,
                    fixedExpenseMonthKey = it.fixedExpenseMonthKey
                )
            },
            loans = loans.map {
                BackupLoan(
                    id = it.id,
                    direction = it.direction,
                    personName = it.personName,
                    description = it.description,
                    currency = it.currency,
                    principalAmount = it.principalAmount,
                    dateKey = it.dateKey,
                    dueDateKey = it.dueDateKey,
                    affectsInitialBalance = it.affectsInitialBalance,
                    initialExchangeRate = it.initialExchangeRate,
                    initialUsdEquivalent = it.initialUsdEquivalent,
                    createdAtMillis = it.createdAtMillis
                )
            },
            fixedExpenses = fixedExpenses.map {
                BackupFixedExpense(
                    id = it.id,
                    name = it.name,
                    amount = it.amount,
                    currency = it.currency,
                    dueDayOfMonth = it.dueDayOfMonth,
                    createdAtMillis = it.createdAtMillis
                )
            }
        )
        return adapter.toJson(payload)
    }

    override fun parseAndValidate(json: String): Result<ValidatedBackup> {
        return try {
            if (json.isBlank()) {
                return Result.failure(IllegalArgumentException("El archivo de respaldo está vacío."))
            }
            val payload = adapter.fromJson(json)
                ?: return Result.failure(IllegalArgumentException("No se pudo leer el archivo JSON."))

            if (payload.schemaVersion != BackupPayload.CURRENT_SCHEMA_VERSION) {
                return Result.failure(
                    IllegalArgumentException("Versión de respaldo no soportada (${payload.schemaVersion}).")
                )
            }

            // Validate settings
            val initialBalance = MoneyFormatter.parseStrictDecimal(payload.settings.initialBalanceUsd)
                ?: return Result.failure(IllegalArgumentException("Saldo inicial inválido en el respaldo."))
            if (initialBalance < BigDecimal.ZERO) {
                return Result.failure(IllegalArgumentException("El saldo inicial no puede ser negativo."))
            }
            payload.settings.autoRate?.let { raw ->
                val rate = MoneyFormatter.parseStrictDecimal(raw)
                if (rate == null || rate <= BigDecimal.ZERO) {
                    return Result.failure(IllegalArgumentException("Tasa automática inválida en el respaldo."))
                }
            }
            payload.settings.manualRate?.let { raw ->
                val rate = MoneyFormatter.parseStrictDecimal(raw)
                if (rate == null || rate <= BigDecimal.ZERO) {
                    return Result.failure(IllegalArgumentException("Tasa manual inválida en el respaldo."))
                }
            }
            payload.settings.monthlyBudgetUsd?.let { raw ->
                val budget = MoneyFormatter.parseStrictDecimal(raw)
                if (budget == null || budget <= BigDecimal.ZERO) {
                    return Result.failure(IllegalArgumentException("Presupuesto mensual inválido en el respaldo."))
                }
            }

            // Validate loans first so transaction loanId references can be verified against existing loan IDs
            val seenLoanIds = HashSet<Long>(payload.loans.size)
            for (loan in payload.loans) {
                if (!seenLoanIds.add(loan.id)) {
                    return Result.failure(
                        IllegalArgumentException(
                            "El respaldo contiene préstamos con ID duplicado (${loan.id}). No se modificaron tus datos."
                        )
                    )
                }
                if (LoanDirection.fromStringOrNull(loan.direction) == null) {
                    return Result.failure(IllegalArgumentException("Tipo de préstamo inválido: ${loan.direction}"))
                }
                if (CurrencyCode.fromStringOrNull(loan.currency) == null) {
                    return Result.failure(IllegalArgumentException("Moneda de préstamo inválida: ${loan.currency}"))
                }
                val principal = MoneyFormatter.parseStrictDecimal(loan.principalAmount)
                if (principal == null || principal <= BigDecimal.ZERO) {
                    return Result.failure(IllegalArgumentException("Monto inválido en préstamo de '${loan.personName}'."))
                }
                if (loan.personName.isBlank() || loan.description.isBlank()) {
                    return Result.failure(IllegalArgumentException("Hay un préstamo con datos incompletos."))
                }
                if (!DateUtils.isValidDateKey(loan.dateKey)) {
                    return Result.failure(IllegalArgumentException("Fecha inválida en préstamo de '${loan.personName}'."))
                }
                if (loan.dueDateKey != null && !DateUtils.isValidDateKey(loan.dueDateKey)) {
                    return Result.failure(IllegalArgumentException("Fecha límite inválida en préstamo de '${loan.personName}'."))
                }
            }

            // Validate transactions (duplicate IDs + valid loan references)
            val seenTransactionIds = HashSet<Long>(payload.transactions.size)
            for (tx in payload.transactions) {
                if (!seenTransactionIds.add(tx.id)) {
                    return Result.failure(
                        IllegalArgumentException(
                            "El respaldo contiene movimientos con ID duplicado (${tx.id}). No se modificaron tus datos."
                        )
                    )
                }
                val txType = TransactionType.fromStringOrNull(tx.type)
                    ?: return Result.failure(IllegalArgumentException("Tipo de movimiento inválido: ${tx.type}"))
                val currency = CurrencyCode.fromStringOrNull(tx.currency)
                    ?: return Result.failure(IllegalArgumentException("Moneda inválida: ${tx.currency}"))
                val origAmount = MoneyFormatter.parseStrictDecimal(tx.originalAmount)
                if (origAmount == null || origAmount <= BigDecimal.ZERO) {
                    return Result.failure(IllegalArgumentException("Monto inválido en movimiento '${tx.description}'."))
                }
                val usdEquiv = MoneyFormatter.parseStrictDecimal(tx.usdEquivalent)
                if (usdEquiv == null || usdEquiv < BigDecimal.ZERO) {
                    return Result.failure(IllegalArgumentException("Equivalente USD inválido en '${tx.description}'."))
                }
                if (currency == CurrencyCode.VES && tx.affectsBalance) {
                    val rate = MoneyFormatter.parseStrictDecimal(tx.exchangeRate)
                    if (rate == null || rate <= BigDecimal.ZERO) {
                        return Result.failure(IllegalArgumentException("Tasa faltante o inválida en '${tx.description}'."))
                    }
                }
                if (!DateUtils.isValidDateKey(tx.dateKey)) {
                    return Result.failure(IllegalArgumentException("Fecha inválida en '${tx.description}'."))
                }
                if (tx.description.isBlank()) {
                    return Result.failure(IllegalArgumentException("Hay un movimiento sin descripción."))
                }
                if (tx.loanId != null && tx.loanId !in seenLoanIds) {
                    return Result.failure(
                        IllegalArgumentException(
                            "El movimiento '${tx.description}' hace referencia a un préstamo inexistente (ID ${tx.loanId}). No se modificaron tus datos."
                        )
                    )
                }
                if (txType.isLoanMovement() && tx.loanId == null) {
                    return Result.failure(
                        IllegalArgumentException(
                            "El movimiento de préstamo '${tx.description}' no tiene un préstamo asociado válido. No se modificaron tus datos."
                        )
                    )
                }
            }

            // Validate fixed expenses (duplicate IDs)
            val seenFixedExpenseIds = HashSet<Long>(payload.fixedExpenses.size)
            for (fixed in payload.fixedExpenses) {
                if (!seenFixedExpenseIds.add(fixed.id)) {
                    return Result.failure(
                        IllegalArgumentException(
                            "El respaldo contiene gastos fijos con ID duplicado (${fixed.id}). No se modificaron tus datos."
                        )
                    )
                }
                if (fixed.name.isBlank()) {
                    return Result.failure(IllegalArgumentException("Hay un gasto fijo sin nombre."))
                }
                if (CurrencyCode.fromStringOrNull(fixed.currency) == null) {
                    return Result.failure(IllegalArgumentException("Moneda inválida en gasto fijo '${fixed.name}'."))
                }
                val amount = MoneyFormatter.parseStrictDecimal(fixed.amount)
                if (amount == null || amount <= BigDecimal.ZERO) {
                    return Result.failure(IllegalArgumentException("Monto inválido en gasto fijo '${fixed.name}'."))
                }
                if (fixed.dueDayOfMonth !in 1..31) {
                    return Result.failure(IllegalArgumentException("Día de pago inválido en gasto fijo '${fixed.name}'."))
                }
            }

            Result.success(
                ValidatedBackup(
                    payload = payload,
                    transactionCount = payload.transactions.size,
                    loanCount = payload.loans.size,
                    fixedExpenseCount = payload.fixedExpenses.size
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("El archivo no es un respaldo válido de SaldoClaro."))
        }
    }

    override suspend fun replaceAllData(validated: ValidatedBackup) {
        val payload = validated.payload
        val hasImportedContent = payload.transactions.isNotEmpty() ||
            payload.loans.isNotEmpty() ||
            payload.fixedExpenses.isNotEmpty()
        runInTransaction {
            transactionDao.deleteAll()
            loanDao.deleteAll()
            fixedExpenseDao.deleteAll()
            settingsDao.deleteAll()

            settingsDao.upsert(
                AppSettingsEntity(
                    id = AppSettingsEntity.SINGLETON_ID,
                    initialBalanceUsd = payload.settings.initialBalanceUsd,
                    isInitialBalanceConfigured = payload.settings.isInitialBalanceConfigured || hasImportedContent,
                    autoRate = payload.settings.autoRate,
                    autoRateUpdatedAtMillis = payload.settings.autoRateUpdatedAtMillis,
                    manualRate = payload.settings.manualRate,
                    manualRateUpdatedAtMillis = payload.settings.manualRateUpdatedAtMillis,
                    isManualRate = payload.settings.isManualRate,
                    monthlyBudgetUsd = payload.settings.monthlyBudgetUsd
                )
            )
            loanDao.insertAll(
                payload.loans.map {
                    LoanEntity(
                        id = it.id,
                        direction = it.direction,
                        personName = it.personName,
                        description = it.description,
                        currency = it.currency,
                        principalAmount = it.principalAmount,
                        dateKey = it.dateKey,
                        dueDateKey = it.dueDateKey,
                        affectsInitialBalance = it.affectsInitialBalance,
                        initialExchangeRate = it.initialExchangeRate,
                        initialUsdEquivalent = it.initialUsdEquivalent,
                        createdAtMillis = it.createdAtMillis
                    )
                }
            )
            fixedExpenseDao.insertAll(
                payload.fixedExpenses.map {
                    FixedExpenseEntity(
                        id = it.id,
                        name = it.name,
                        amount = it.amount,
                        currency = it.currency,
                        dueDayOfMonth = it.dueDayOfMonth,
                        createdAtMillis = it.createdAtMillis
                    )
                }
            )
            transactionDao.insertAll(
                payload.transactions.map {
                    TransactionEntity(
                        id = it.id,
                        type = it.type,
                        description = it.description,
                        currency = it.currency,
                        originalAmount = it.originalAmount,
                        exchangeRate = it.exchangeRate,
                        usdEquivalent = it.usdEquivalent,
                        dateKey = it.dateKey,
                        createdAtMillis = it.createdAtMillis,
                        affectsBalance = it.affectsBalance,
                        loanId = it.loanId,
                        fixedExpenseId = it.fixedExpenseId,
                        fixedExpenseMonthKey = it.fixedExpenseMonthKey
                    )
                }
            )
        }
    }
}
