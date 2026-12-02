package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettingsEntity
import com.example.data.local.CurrencyCode
import com.example.data.local.FixedExpenseEntity
import com.example.data.local.LoanDirection
import com.example.data.local.LoanEntity
import com.example.data.local.LoanStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import com.example.util.MoneyFormatter.toStorageString
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

/**
 * Abstract data repository boundary designed to be replaceable with Firebase or another backend later.
 */
interface FinanceRepository {
    fun observeSettings(): Flow<AppSettings>
    fun observeTransactions(): Flow<List<FinanceTransaction>>
    fun observeLoans(): Flow<List<LoanRecord>>
    fun observeFixedExpenses(): Flow<List<FixedExpenseItem>>

    suspend fun saveInitialBalance(amountUsd: BigDecimal)
    suspend fun saveMonthlyBudget(budgetUsd: BigDecimal?)

    suspend fun addIncome(
        amountUsdt: BigDecimal,
        description: String,
        dateKey: String,
        currency: CurrencyCode = CurrencyCode.USD
    ): Long

    suspend fun updateIncome(
        id: Long,
        amountUsdt: BigDecimal,
        description: String,
        dateKey: String,
        currency: CurrencyCode = CurrencyCode.USD
    )

    suspend fun addExpense(
        description: String,
        currency: CurrencyCode,
        originalAmount: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        fixedExpenseId: Long? = null,
        fixedExpenseMonthKey: String? = null,
        deductFromVesBalance: Boolean = false
    ): Long

    suspend fun updateExpense(
        id: Long,
        description: String,
        currency: CurrencyCode,
        originalAmount: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        deductFromVesBalance: Boolean = false
    )

    suspend fun deleteTransaction(id: Long)

    suspend fun addP2pTransfer(
        isSellingUsdt: Boolean,
        inputAmount: BigDecimal,
        exchangeRate: BigDecimal,
        dateKey: String
    )

    suspend fun addLoan(
        direction: LoanDirection,
        personName: String,
        description: String,
        currency: CurrencyCode,
        principalAmount: BigDecimal,
        dateKey: String,
        dueDateKey: String?,
        affectsInitialBalance: Boolean,
        exchangeRate: BigDecimal?
    ): Long

    suspend fun addLoanPayment(
        loanId: Long,
        amountInLoanCurrency: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        note: String?
    ): Long

    suspend fun updateLoanPayment(
        transactionId: Long,
        amountInLoanCurrency: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        description: String
    )

    suspend fun deleteLoan(loanId: Long)

    suspend fun saveFixedExpense(
        id: Long?,
        name: String,
        amount: BigDecimal,
        currency: CurrencyCode,
        dueDayOfMonth: Int
    ): Long

    suspend fun deleteFixedExpense(id: Long)

    suspend fun markFixedExpensePaid(
        fixedExpenseId: Long,
        monthKey: String,
        confirmedAmount: BigDecimal,
        confirmedDateKey: String,
        confirmedRate: BigDecimal?
    ): Result<Long>
}

class RoomFinanceRepository(
    private val settingsDao: com.example.data.local.AppSettingsDao,
    private val transactionDao: com.example.data.local.TransactionDao,
    private val loanDao: com.example.data.local.LoanDao,
    private val fixedExpenseDao: com.example.data.local.FixedExpenseDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val todayProvider: () -> String = { DateUtils.todayKey() }
) : FinanceRepository {

    constructor(
        database: AppDatabase,
        clock: () -> Long = { System.currentTimeMillis() },
        todayProvider: () -> String = { DateUtils.todayKey() }
    ) : this(
        settingsDao = database.appSettingsDao(),
        transactionDao = database.transactionDao(),
        loanDao = database.loanDao(),
        fixedExpenseDao = database.fixedExpenseDao(),
        runInTransaction = { block -> database.withTransaction { block() } },
        clock = clock,
        todayProvider = todayProvider
    )

    override fun observeSettings(): Flow<AppSettings> =
        settingsDao.observeSettings().map { entity ->
            if (entity == null) {
                AppSettings()
            } else {
                AppSettings(
                    initialBalanceUsd = MoneyFormatter.parseStrictDecimal(entity.initialBalanceUsd)
                        ?: BigDecimal.ZERO,
                    isInitialBalanceConfigured = entity.isInitialBalanceConfigured,
                    autoRate = MoneyFormatter.parseStrictDecimal(entity.autoRate),
                    autoRateUpdatedAtMillis = entity.autoRateUpdatedAtMillis,
                    manualRate = MoneyFormatter.parseStrictDecimal(entity.manualRate),
                    manualRateUpdatedAtMillis = entity.manualRateUpdatedAtMillis,
                    isManualRate = entity.isManualRate,
                    monthlyBudgetUsd = MoneyFormatter.parseStrictDecimal(entity.monthlyBudgetUsd)
                )
            }
        }

    override fun observeTransactions(): Flow<List<FinanceTransaction>> =
        transactionDao.observeAll().map { list -> list.mapNotNull { it.toDomain() } }

    override fun observeLoans(): Flow<List<LoanRecord>> =
        combine(
            loanDao.observeAll(),
            observeTransactions()
        ) { loanEntities, allTransactions ->
            val today = DateUtils.todayKey()
            val paymentsByLoan = allTransactions
                .filter {
                    it.loanId != null &&
                        (it.type == TransactionType.LOAN_PAYMENT_RECEIVED ||
                            it.type == TransactionType.LOAN_PAYMENT_MADE)
                }
                .groupBy { it.loanId!! }

            loanEntities.mapNotNull { entity ->
                val direction = LoanDirection.fromStringOrNull(entity.direction) ?: return@mapNotNull null
                val currency = CurrencyCode.fromStringOrNull(entity.currency) ?: return@mapNotNull null
                val principal = MoneyFormatter.parseStrictDecimal(entity.principalAmount) ?: return@mapNotNull null
                val payments = paymentsByLoan[entity.id].orEmpty()
                val paid = payments.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.originalAmount) }
                val rawPending = principal.subtract(paid)
                val pending = if (rawPending < BigDecimal.ZERO) BigDecimal.ZERO else rawPending
                val status = when {
                    pending.compareTo(BigDecimal.ZERO) == 0 -> LoanStatus.PAID
                    paid > BigDecimal.ZERO -> LoanStatus.PARTIAL
                    else -> LoanStatus.PENDING
                }
                val isOverdue = entity.dueDateKey != null &&
                    pending > BigDecimal.ZERO &&
                    entity.dueDateKey < today

                LoanRecord(
                    id = entity.id,
                    direction = direction,
                    personName = entity.personName,
                    description = entity.description,
                    currency = currency,
                    principalAmount = principal,
                    paidAmount = paid,
                    pendingAmount = pending,
                    status = status,
                    isOverdue = isOverdue,
                    dateKey = entity.dateKey,
                    dueDateKey = entity.dueDateKey,
                    affectsInitialBalance = entity.affectsInitialBalance,
                    initialExchangeRate = MoneyFormatter.parseStrictDecimal(entity.initialExchangeRate),
                    initialUsdEquivalent = MoneyFormatter.parseStrictDecimal(entity.initialUsdEquivalent),
                    payments = payments,
                    createdAtMillis = entity.createdAtMillis
                )
            }
        }

    override fun observeFixedExpenses(): Flow<List<FixedExpenseItem>> =
        fixedExpenseDao.observeAll().map { list ->
            list.mapNotNull { entity ->
                val currency = CurrencyCode.fromStringOrNull(entity.currency) ?: return@mapNotNull null
                val amount = MoneyFormatter.parseStrictDecimal(entity.amount) ?: return@mapNotNull null
                FixedExpenseItem(
                    id = entity.id,
                    name = entity.name,
                    amount = amount,
                    currency = currency,
                    dueDayOfMonth = entity.dueDayOfMonth.coerceIn(1, 31),
                    createdAtMillis = entity.createdAtMillis
                )
            }
        }

    override suspend fun saveInitialBalance(amountUsd: BigDecimal) {
        require(amountUsd >= BigDecimal.ZERO) { "El saldo inicial no puede ser negativo" }
        val current = settingsDao.getSettings() ?: AppSettingsEntity()
        settingsDao.upsert(
            current.copy(
                initialBalanceUsd = amountUsd.toStorageString(),
                isInitialBalanceConfigured = true
            )
        )
    }

    override suspend fun saveMonthlyBudget(budgetUsd: BigDecimal?) {
        if (budgetUsd != null) {
            require(budgetUsd > BigDecimal.ZERO) { "El presupuesto debe ser mayor que cero" }
        }
        val current = settingsDao.getSettings() ?: AppSettingsEntity()
        settingsDao.upsert(
            current.copy(monthlyBudgetUsd = budgetUsd?.toStorageString())
        )
    }

    override suspend fun addIncome(
        amountUsdt: BigDecimal,
        description: String,
        dateKey: String,
        currency: CurrencyCode
    ): Long {
        require(amountUsdt > BigDecimal.ZERO) { "El monto debe ser mayor que cero" }
        val cleanDescription = description.trim()
        require(cleanDescription.isNotEmpty()) { "La descripción es obligatoria" }
        require(DateUtils.isValidDateKey(dateKey)) { "Fecha inválida" }
        require(!DateUtils.isFutureDate(dateKey, todayProvider())) { "No se permiten fechas futuras" }

        val affectsUsdBalance = currency == CurrencyCode.USD
        val usdEquiv = if (affectsUsdBalance) amountUsdt else BigDecimal.ZERO

        return transactionDao.insert(
            TransactionEntity(
                type = TransactionType.INCOME.name,
                description = cleanDescription,
                currency = currency.name,
                originalAmount = amountUsdt.toStorageString(),
                exchangeRate = null,
                usdEquivalent = usdEquiv.toStorageString(),
                dateKey = dateKey,
                createdAtMillis = clock(),
                affectsBalance = affectsUsdBalance
            )
        )
    }

    override suspend fun updateIncome(
        id: Long,
        amountUsdt: BigDecimal,
        description: String,
        dateKey: String,
        currency: CurrencyCode
    ) {
        require(amountUsdt > BigDecimal.ZERO) { "El monto debe ser mayor que cero" }
        val cleanDescription = description.trim()
        require(cleanDescription.isNotEmpty()) { "La descripción es obligatoria" }
        require(DateUtils.isValidDateKey(dateKey)) { "Fecha inválida" }
        require(!DateUtils.isFutureDate(dateKey, todayProvider())) { "No se permiten fechas futuras" }

        val existing = transactionDao.getById(id) ?: return
        val affectsUsdBalance = currency == CurrencyCode.USD
        val usdEquiv = if (affectsUsdBalance) amountUsdt else BigDecimal.ZERO
        transactionDao.update(
            existing.copy(
                description = cleanDescription,
                currency = currency.name,
                originalAmount = amountUsdt.toStorageString(),
                exchangeRate = null,
                usdEquivalent = usdEquiv.toStorageString(),
                dateKey = dateKey,
                affectsBalance = affectsUsdBalance
            )
        )
    }

    override suspend fun addExpense(
        description: String,
        currency: CurrencyCode,
        originalAmount: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        fixedExpenseId: Long?,
        fixedExpenseMonthKey: String?,
        deductFromVesBalance: Boolean
    ): Long {
        val cleanDescription = description.trim()
        require(cleanDescription.isNotEmpty()) { "Indica en qué gastaste el dinero" }
        require(originalAmount > BigDecimal.ZERO) { "El monto debe ser mayor que cero" }
        require(DateUtils.isValidDateKey(dateKey)) { "Fecha inválida" }
        require(!DateUtils.isFutureDate(dateKey, todayProvider())) { "No se permiten fechas futuras" }

        val isBdvDirect = currency == CurrencyCode.VES && deductFromVesBalance
        val (storedRate, usdEquiv) = if (isBdvDirect) {
            null to BigDecimal.ZERO
        } else {
            computeUsdEquivalent(currency, originalAmount, exchangeRate)
        }
        return transactionDao.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE.name,
                description = cleanDescription,
                currency = currency.name,
                originalAmount = originalAmount.toStorageString(),
                exchangeRate = storedRate?.toStorageString(),
                usdEquivalent = usdEquiv.toStorageString(),
                dateKey = dateKey,
                createdAtMillis = clock(),
                affectsBalance = !isBdvDirect,
                fixedExpenseId = fixedExpenseId,
                fixedExpenseMonthKey = fixedExpenseMonthKey
            )
        )
    }

    override suspend fun updateExpense(
        id: Long,
        description: String,
        currency: CurrencyCode,
        originalAmount: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        deductFromVesBalance: Boolean
    ) {
        val cleanDescription = description.trim()
        require(cleanDescription.isNotEmpty()) { "Indica en qué gastaste el dinero" }
        require(originalAmount > BigDecimal.ZERO) { "El monto debe ser mayor que cero" }
        require(DateUtils.isValidDateKey(dateKey)) { "Fecha inválida" }
        require(!DateUtils.isFutureDate(dateKey, todayProvider())) { "No se permiten fechas futuras" }

        val existing = transactionDao.getById(id) ?: return
        val isBdvDirect = currency == CurrencyCode.VES && deductFromVesBalance
        val (storedRate, usdEquiv) = if (isBdvDirect) {
            null to BigDecimal.ZERO
        } else {
            computeUsdEquivalent(currency, originalAmount, exchangeRate)
        }
        transactionDao.update(
            existing.copy(
                description = cleanDescription,
                currency = currency.name,
                originalAmount = originalAmount.toStorageString(),
                exchangeRate = storedRate?.toStorageString(),
                usdEquivalent = usdEquiv.toStorageString(),
                dateKey = dateKey,
                affectsBalance = !isBdvDirect
            )
        )
    }

    override suspend fun deleteTransaction(id: Long) {
        runInTransaction {
            val tx = transactionDao.getById(id) ?: return@runInTransaction
            val txType = TransactionType.fromStringOrNull(tx.type)
            if ((txType == TransactionType.LOAN_GIVEN || txType == TransactionType.LOAN_RECEIVED) && tx.loanId != null) {
                // Deleting the originating loan movement removes the loan and its linked movements cleanly
                transactionDao.deleteByLoanId(tx.loanId)
                loanDao.deleteById(tx.loanId)
            } else {
                transactionDao.deleteById(id)
            }
        }
    }

    override suspend fun addP2pTransfer(
        isSellingUsdt: Boolean,
        inputAmount: BigDecimal,
        exchangeRate: BigDecimal,
        dateKey: String
    ) {
        require(inputAmount > BigDecimal.ZERO) { "El monto debe ser mayor que cero" }
        require(exchangeRate > BigDecimal.ZERO) { "La tasa debe ser mayor que cero" }
        require(DateUtils.isValidDateKey(dateKey)) { "Fecha inválida" }
        require(!DateUtils.isFutureDate(dateKey, todayProvider())) { "No se permiten fechas futuras" }

        val now = clock()
        runInTransaction {
            if (isSellingUsdt) {
                val amountUsd = inputAmount
                val amountBs = MoneyFormatter.convertUsdToBs(amountUsd, exchangeRate)
                require(amountBs > BigDecimal.ZERO) { "El monto resultante en bolívares debe ser mayor que cero" }

                transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.EXPENSE.name,
                        description = "Venta P2P USDT",
                        currency = CurrencyCode.USD.name,
                        originalAmount = amountUsd.toStorageString(),
                        exchangeRate = exchangeRate.toStorageString(),
                        usdEquivalent = amountUsd.toStorageString(),
                        dateKey = dateKey,
                        createdAtMillis = now,
                        affectsBalance = true
                    )
                )
                transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.INCOME.name,
                        description = "Venta P2P recibida en BDV",
                        currency = CurrencyCode.VES.name,
                        originalAmount = amountBs.toStorageString(),
                        exchangeRate = exchangeRate.toStorageString(),
                        usdEquivalent = BigDecimal.ZERO.toStorageString(),
                        dateKey = dateKey,
                        createdAtMillis = now + 1,
                        affectsBalance = false
                    )
                )
            } else {
                val amountBs = inputAmount
                val amountUsd = MoneyFormatter.convertBsToUsd(amountBs, exchangeRate)
                require(amountUsd > BigDecimal.ZERO) { "El monto resultante en dólares debe ser mayor que cero" }

                transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.EXPENSE.name,
                        description = "Compra P2P desde BDV",
                        currency = CurrencyCode.VES.name,
                        originalAmount = amountBs.toStorageString(),
                        exchangeRate = exchangeRate.toStorageString(),
                        usdEquivalent = BigDecimal.ZERO.toStorageString(),
                        dateKey = dateKey,
                        createdAtMillis = now,
                        affectsBalance = false
                    )
                )
                transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.INCOME.name,
                        description = "Compra P2P USDT",
                        currency = CurrencyCode.USD.name,
                        originalAmount = amountUsd.toStorageString(),
                        exchangeRate = exchangeRate.toStorageString(),
                        usdEquivalent = amountUsd.toStorageString(),
                        dateKey = dateKey,
                        createdAtMillis = now + 1,
                        affectsBalance = true
                    )
                )
            }
        }
    }

    override suspend fun addLoan(
        direction: LoanDirection,
        personName: String,
        description: String,
        currency: CurrencyCode,
        principalAmount: BigDecimal,
        dateKey: String,
        dueDateKey: String?,
        affectsInitialBalance: Boolean,
        exchangeRate: BigDecimal?
    ): Long {
        val cleanPerson = personName.trim()
        val cleanDesc = description.trim()
        require(cleanPerson.isNotEmpty()) { "Indica el nombre de la persona" }
        require(cleanDesc.isNotEmpty()) { "Indica la descripción del préstamo" }
        require(principalAmount > BigDecimal.ZERO) { "El monto debe ser mayor que cero" }
        require(DateUtils.isValidDateKey(dateKey)) { "Fecha inválida" }
        if (dueDateKey != null) {
            require(DateUtils.isValidDateKey(dueDateKey)) { "Fecha límite inválida" }
        }

        val storedRate: BigDecimal?
        val usdEquiv: BigDecimal
        if (currency == CurrencyCode.VES) {
            if (affectsInitialBalance) {
                require(exchangeRate != null && exchangeRate > BigDecimal.ZERO) {
                    "Ingresa una tasa válida para el préstamo en bolívares"
                }
                storedRate = exchangeRate
                usdEquiv = MoneyFormatter.convertBsToUsd(principalAmount, exchangeRate)
            } else {
                storedRate = exchangeRate?.takeIf { it > BigDecimal.ZERO }
                usdEquiv = if (storedRate != null) {
                    MoneyFormatter.convertBsToUsd(principalAmount, storedRate)
                } else {
                    BigDecimal.ZERO
                }
            }
        } else {
            storedRate = null
            usdEquiv = principalAmount
        }

        val now = clock()
        var insertedLoanId = 0L
        runInTransaction {
            insertedLoanId = loanDao.insert(
                LoanEntity(
                    direction = direction.name,
                    personName = cleanPerson,
                    description = cleanDesc,
                    currency = currency.name,
                    principalAmount = principalAmount.toStorageString(),
                    dateKey = dateKey,
                    dueDateKey = dueDateKey,
                    affectsInitialBalance = affectsInitialBalance,
                    initialExchangeRate = storedRate?.toStorageString(),
                    initialUsdEquivalent = usdEquiv.toStorageString(),
                    createdAtMillis = now
                )
            )
            val txType = if (direction == LoanDirection.OWED_TO_ME) {
                TransactionType.LOAN_GIVEN
            } else {
                TransactionType.LOAN_RECEIVED
            }
            val labelPrefix = if (direction == LoanDirection.OWED_TO_ME) {
                "Préstamo a $cleanPerson"
            } else {
                "Préstamo de $cleanPerson"
            }
            transactionDao.insert(
                TransactionEntity(
                    type = txType.name,
                    description = "$labelPrefix: $cleanDesc",
                    currency = currency.name,
                    originalAmount = principalAmount.toStorageString(),
                    exchangeRate = storedRate?.toStorageString(),
                    usdEquivalent = usdEquiv.toStorageString(),
                    dateKey = dateKey,
                    createdAtMillis = now,
                    affectsBalance = affectsInitialBalance,
                    loanId = insertedLoanId
                )
            )
        }
        return insertedLoanId
    }

    override suspend fun addLoanPayment(
        loanId: Long,
        amountInLoanCurrency: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        note: String?
    ): Long {
        require(amountInLoanCurrency > BigDecimal.ZERO) { "El abono debe ser mayor que cero" }
        require(DateUtils.isValidDateKey(dateKey)) { "Fecha inválida" }
        require(!DateUtils.isFutureDate(dateKey, todayProvider())) { "No se permiten fechas futuras" }

        val loan = loanDao.getById(loanId) ?: throw IllegalArgumentException("Préstamo no encontrado")
        val direction = LoanDirection.fromStringOrNull(loan.direction)
            ?: throw IllegalStateException("Dirección de préstamo inválida")
        val currency = CurrencyCode.fromStringOrNull(loan.currency)
            ?: throw IllegalStateException("Moneda de préstamo inválida")
        val principal = MoneyFormatter.parseStrictDecimal(loan.principalAmount) ?: BigDecimal.ZERO

        val existingPayments = transactionDao.getByLoanId(loanId).filter {
            val type = TransactionType.fromStringOrNull(it.type)
            type == TransactionType.LOAN_PAYMENT_RECEIVED || type == TransactionType.LOAN_PAYMENT_MADE
        }
        val alreadyPaid = existingPayments.fold(BigDecimal.ZERO) { acc, tx ->
            acc.add(MoneyFormatter.parseStrictDecimal(tx.originalAmount) ?: BigDecimal.ZERO)
        }
        val pending = principal.subtract(alreadyPaid)
        require(pending > BigDecimal.ZERO) { "Este préstamo ya está pagado" }
        require(amountInLoanCurrency <= pending) {
            "El abono no puede superar el monto pendiente (${MoneyFormatter.formatNumber(pending)})"
        }

        val (storedRate, usdEquiv) = computeUsdEquivalent(currency, amountInLoanCurrency, exchangeRate)
        val txType = if (direction == LoanDirection.OWED_TO_ME) {
            TransactionType.LOAN_PAYMENT_RECEIVED
        } else {
            TransactionType.LOAN_PAYMENT_MADE
        }
        val cleanNote = note?.trim().orEmpty()
        val baseTitle = if (direction == LoanDirection.OWED_TO_ME) {
            "Abono recibido de ${loan.personName}"
        } else {
            "Abono pagado a ${loan.personName}"
        }
        val fullDescription = if (cleanNote.isNotEmpty()) "$baseTitle: $cleanNote" else "$baseTitle (${loan.description})"

        return transactionDao.insert(
            TransactionEntity(
                type = txType.name,
                description = fullDescription,
                currency = currency.name,
                originalAmount = amountInLoanCurrency.toStorageString(),
                exchangeRate = storedRate?.toStorageString(),
                usdEquivalent = usdEquiv.toStorageString(),
                dateKey = dateKey,
                createdAtMillis = clock(),
                affectsBalance = true, // Subsequent payments ALWAYS affect balance
                loanId = loanId
            )
        )
    }

    override suspend fun updateLoanPayment(
        transactionId: Long,
        amountInLoanCurrency: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        description: String
    ) {
        require(amountInLoanCurrency > BigDecimal.ZERO) { "El abono debe ser mayor que cero" }
        require(DateUtils.isValidDateKey(dateKey)) { "Fecha inválida" }
        require(!DateUtils.isFutureDate(dateKey, todayProvider())) { "No se permiten fechas futuras" }
        val cleanDesc = description.trim()
        require(cleanDesc.isNotEmpty()) { "La descripción es obligatoria" }

        val existing = transactionDao.getById(transactionId) ?: return
        val currency = CurrencyCode.fromStringOrNull(existing.currency) ?: return
        val loanId = existing.loanId
        if (loanId != null) {
            val loan = loanDao.getById(loanId)
            if (loan != null) {
                val principal = MoneyFormatter.parseStrictDecimal(loan.principalAmount) ?: BigDecimal.ZERO
                val otherPayments = transactionDao.getByLoanId(loanId)
                    .filter {
                        it.id != transactionId &&
                            (it.type == TransactionType.LOAN_PAYMENT_RECEIVED.name ||
                                it.type == TransactionType.LOAN_PAYMENT_MADE.name)
                    }
                    .fold(BigDecimal.ZERO) { acc, tx ->
                        acc.add(MoneyFormatter.parseStrictDecimal(tx.originalAmount) ?: BigDecimal.ZERO)
                    }
                val maxAllowed = principal.subtract(otherPayments)
                require(amountInLoanCurrency <= maxAllowed) {
                    "El abono supera el saldo pendiente del préstamo"
                }
            }
        }
        val (storedRate, usdEquiv) = computeUsdEquivalent(currency, amountInLoanCurrency, exchangeRate)
        transactionDao.update(
            existing.copy(
                description = cleanDesc,
                originalAmount = amountInLoanCurrency.toStorageString(),
                exchangeRate = storedRate?.toStorageString(),
                usdEquivalent = usdEquiv.toStorageString(),
                dateKey = dateKey
            )
        )
    }

    override suspend fun deleteLoan(loanId: Long) {
        runInTransaction {
            transactionDao.deleteByLoanId(loanId)
            loanDao.deleteById(loanId)
        }
    }

    override suspend fun saveFixedExpense(
        id: Long?,
        name: String,
        amount: BigDecimal,
        currency: CurrencyCode,
        dueDayOfMonth: Int
    ): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "El nombre es obligatorio" }
        require(amount > BigDecimal.ZERO) { "El monto debe ser mayor que cero" }
        require(dueDayOfMonth in 1..31) { "El día de pago debe estar entre 1 y 31" }

        return if (id == null) {
            fixedExpenseDao.insert(
                FixedExpenseEntity(
                    name = cleanName,
                    amount = amount.toStorageString(),
                    currency = currency.name,
                    dueDayOfMonth = dueDayOfMonth,
                    createdAtMillis = clock()
                )
            )
        } else {
            val existing = fixedExpenseDao.getById(id)
            fixedExpenseDao.update(
                FixedExpenseEntity(
                    id = id,
                    name = cleanName,
                    amount = amount.toStorageString(),
                    currency = currency.name,
                    dueDayOfMonth = dueDayOfMonth,
                    createdAtMillis = existing?.createdAtMillis ?: clock()
                )
            )
            id
        }
    }

    override suspend fun deleteFixedExpense(id: Long) {
        fixedExpenseDao.deleteById(id)
    }

    override suspend fun markFixedExpensePaid(
        fixedExpenseId: Long,
        monthKey: String,
        confirmedAmount: BigDecimal,
        confirmedDateKey: String,
        confirmedRate: BigDecimal?
    ): Result<Long> {
        return try {
            require(DateUtils.isValidMonthKey(monthKey)) { "Mes inválido" }
            require(DateUtils.isValidDateKey(confirmedDateKey)) { "Fecha inválida" }
            require(!DateUtils.isFutureDate(confirmedDateKey, todayProvider())) { "No se permiten fechas futuras" }
            require(confirmedAmount > BigDecimal.ZERO) { "El monto debe ser mayor que cero" }

            var txId = 0L
            runInTransaction {
                val fixed = fixedExpenseDao.getById(fixedExpenseId)
                    ?: throw IllegalArgumentException("Gasto fijo no encontrado")
                val existingPayment = transactionDao.getFixedExpensePayment(fixedExpenseId, monthKey)
                if (existingPayment != null) {
                    throw IllegalStateException("Este gasto fijo ya fue pagado en este mes.")
                }
                val currency = CurrencyCode.fromStringOrNull(fixed.currency)
                    ?: throw IllegalStateException("Moneda inválida")
                val (storedRate, usdEquiv) = computeUsdEquivalent(currency, confirmedAmount, confirmedRate)

                txId = transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.EXPENSE.name,
                        description = "${fixed.name} (Gasto fijo)",
                        currency = currency.name,
                        originalAmount = confirmedAmount.toStorageString(),
                        exchangeRate = storedRate?.toStorageString(),
                        usdEquivalent = usdEquiv.toStorageString(),
                        dateKey = confirmedDateKey,
                        createdAtMillis = clock(),
                        affectsBalance = true,
                        fixedExpenseId = fixedExpenseId,
                        fixedExpenseMonthKey = monthKey
                    )
                )
            }
            Result.success(txId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun computeUsdEquivalent(
        currency: CurrencyCode,
        originalAmount: BigDecimal,
        exchangeRate: BigDecimal?
    ): Pair<BigDecimal?, BigDecimal> {
        return when (currency) {
            CurrencyCode.USD -> null to originalAmount
            CurrencyCode.VES -> {
                require(exchangeRate != null && exchangeRate > BigDecimal.ZERO) {
                    "Debes indicar una tasa mayor que cero para operaciones en bolívares"
                }
                exchangeRate to MoneyFormatter.convertBsToUsd(originalAmount, exchangeRate)
            }
        }
    }

    private fun TransactionEntity.toDomain(): FinanceTransaction? {
        val parsedType = TransactionType.fromStringOrNull(type) ?: return null
        val parsedCurrency = CurrencyCode.fromStringOrNull(currency) ?: return null
        val parsedAmount = MoneyFormatter.parseStrictDecimal(originalAmount) ?: return null
        val parsedUsd = MoneyFormatter.parseStrictDecimal(usdEquivalent) ?: return null
        return FinanceTransaction(
            id = id,
            type = parsedType,
            description = description,
            currency = parsedCurrency,
            originalAmount = parsedAmount,
            exchangeRate = MoneyFormatter.parseStrictDecimal(exchangeRate),
            usdEquivalent = parsedUsd,
            dateKey = dateKey,
            createdAtMillis = createdAtMillis,
            affectsBalance = affectsBalance,
            loanId = loanId,
            fixedExpenseId = fixedExpenseId,
            fixedExpenseMonthKey = fixedExpenseMonthKey
        )
    }
}
