package com.example

import com.example.data.local.AppSettingsDao
import com.example.data.local.AppSettingsEntity
import com.example.data.local.CurrencyCode
import com.example.data.local.FixedExpenseDao
import com.example.data.local.FixedExpenseEntity
import com.example.data.local.FixedExpenseStatus
import com.example.data.local.LoanDao
import com.example.data.local.LoanDirection
import com.example.data.local.LoanEntity
import com.example.data.local.LoanStatus
import com.example.data.local.TransactionDao
import com.example.data.local.TransactionEntity
import com.example.data.remote.BinanceP2pAdItem
import com.example.data.remote.BinanceP2pAdv
import com.example.data.remote.BinanceP2pApi
import com.example.data.remote.BinanceP2pRateSource
import com.example.data.remote.BinanceP2pRequest
import com.example.data.remote.BinanceP2pResponse
import com.example.data.remote.ExchangeRateRemoteSource
import com.example.data.remote.RateFetchResult
import com.example.data.repository.AppSettings
import com.example.data.repository.BackupRepository
import com.example.data.repository.DefaultExchangeRateRepository
import com.example.data.repository.RoomFinanceRepository
import com.example.domain.FinanceCalculator
import com.example.ui.MainViewModel
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.math.BigDecimal

class FinanceWorkflowTest {

    private lateinit var store: InMemoryFinanceStore
    private lateinit var financeRepo: RoomFinanceRepository
    private lateinit var backupRepo: BackupRepository
    private val moshi: Moshi = Moshi.Builder().build()

    @Before
    fun setUp() {
        store = InMemoryFinanceStore()
        financeRepo = store.createFinanceRepository(todayProvider = { "2026-11-29" })
        backupRepo = store.createBackupRepository(moshi)
    }

    @Test
    fun `Binance P2P source calculates median of positive prices and rejects invalid payloads`() = runTest {
        val validApi = object : BinanceP2pApi {
            override suspend fun searchAds(request: BinanceP2pRequest): Response<BinanceP2pResponse> {
                assertEquals("USDT", request.asset)
                assertEquals("VES", request.fiat)
                assertEquals("SELL", request.tradeType)
                assertEquals(1, request.page)
                assertEquals(10, request.rows)
                assertTrue(request.payTypes.isEmpty())
                return Response.success(
                    BinanceP2pResponse(
                        code = "000000",
                        success = true,
                        data = listOf(
                            BinanceP2pAdItem(BinanceP2pAdv("1090.00")),
                            BinanceP2pAdItem(BinanceP2pAdv("1080.00")),
                            BinanceP2pAdItem(BinanceP2pAdv("1086.00")),
                            BinanceP2pAdItem(BinanceP2pAdv("1088.00")),
                            BinanceP2pAdItem(BinanceP2pAdv("0")),
                            BinanceP2pAdItem(BinanceP2pAdv("invalid"))
                        )
                    )
                )
            }
        }
        val source = BinanceP2pRateSource(validApi)
        val result = source.fetchUsdtToVesRate()
        assertTrue(result is RateFetchResult.Success)
        val success = result as RateFetchResult.Success
        assertEquals(4, success.sampleCount)
        // Sorted valid: 1080, 1086, 1088, 1090 -> median = (1086 + 1088) / 2 = 1087
        assertEquals(0, BigDecimal("1087.00").compareTo(success.medianRate))

        // Failure case: HTTP 500
        val errorApi = object : BinanceP2pApi {
            override suspend fun searchAds(request: BinanceP2pRequest): Response<BinanceP2pResponse> =
                Response.error(500, "err".toResponseBody("application/json".toMediaType()))
        }
        val failResult = BinanceP2pRateSource(errorApi).fetchUsdtToVesRate()
        assertTrue(failResult is RateFetchResult.Failure)
    }

    @Test
    fun `historical Bs expenses never change when exchange rate updates or goes manual`() = runTest {
        var nextRemoteResult: RateFetchResult = RateFetchResult.Success(BigDecimal("1087.00"), 10)
        val rateRepo = DefaultExchangeRateRepository(
            remoteSource = object : ExchangeRateRemoteSource {
                override suspend fun fetchUsdtToVesRate(): RateFetchResult = nextRemoteResult
            },
            settingsDao = store.settingsDao
        )

        financeRepo.saveInitialBalance(BigDecimal("100.00"))
        rateRepo.refreshAutomaticRate()

        financeRepo.addExpense(
            description = "Café y pan",
            currency = CurrencyCode.VES,
            originalAmount = BigDecimal("600.00"),
            exchangeRate = BigDecimal("1087.00"),
            dateKey = "2026-11-20"
        )

        val beforeTxs = financeRepo.observeTransactions().first()
        val beforeBalance = FinanceCalculator.calculateTotalBalanceUsd(BigDecimal("100.00"), beforeTxs)
        assertEquals(BigDecimal("0.551978"), beforeTxs.first().usdEquivalent)
        assertEquals(0, BigDecimal("1087.00").compareTo(beforeTxs.first().exchangeRate))

        // Rate jumps automatically and then manually
        nextRemoteResult = RateFetchResult.Success(BigDecimal("1500.00"), 10)
        rateRepo.refreshAutomaticRate()
        rateRepo.setManualRate(BigDecimal("1800.00"))

        val afterTxs = financeRepo.observeTransactions().first()
        val afterBalance = FinanceCalculator.calculateTotalBalanceUsd(BigDecimal("100.00"), afterTxs)

        // Old expense MUST remain untouched
        assertEquals(BigDecimal("0.551978"), afterTxs.first().usdEquivalent)
        assertEquals(0, BigDecimal("1087.00").compareTo(afterTxs.first().exchangeRate))
        assertEquals(0, beforeBalance.compareTo(afterBalance))

        // If remote fails afterwards, last saved auto rate is preserved and stale flag is true
        nextRemoteResult = RateFetchResult.Failure("Sin conexión")
        rateRepo.switchToAutomaticRate()
        val settingsAfterFail = financeRepo.observeSettings().first()
        assertFalse(settingsAfterFail.isUsingManualRate)
        assertEquals(0, BigDecimal("1500.00").compareTo(settingsAfterFail.activeRate))
        assertTrue(rateRepo.syncState.value.isStale)
    }

    @Test
    fun `loans and partial payments affect balance accurately and never count as income or expense`() = runTest {
        financeRepo.saveInitialBalance(BigDecimal("500.00"))
        financeRepo.addIncome(BigDecimal("100.00"), "Pago cliente", "2026-11-05")
        financeRepo.addExpense(
            description = "Supermercado",
            currency = CurrencyCode.USD,
            originalAmount = BigDecimal("40.00"),
            exchangeRate = null,
            dateKey = "2026-11-06"
        )

        // Lend 80 USD (-80 balance, not expense), receive partial payment 30 USD (+30 balance, not income)
        val lentId = financeRepo.addLoan(
            direction = LoanDirection.OWED_TO_ME,
            personName = "Luis",
            description = "Emergencia",
            currency = CurrencyCode.USD,
            principalAmount = BigDecimal("80.00"),
            dateKey = "2026-11-10",
            dueDateKey = "2026-12-01",
            affectsInitialBalance = true,
            exchangeRate = null
        )
        financeRepo.addLoanPayment(lentId, BigDecimal("30.00"), null, "2026-11-12", "Primer abono")

        // Borrow 50 USD (+50 balance, not income), pay back 20 USD (-20 balance, not expense)
        val borrowedId = financeRepo.addLoan(
            direction = LoanDirection.I_OWE,
            personName = "María",
            description = "Préstamo rápido",
            currency = CurrencyCode.USD,
            principalAmount = BigDecimal("50.00"),
            dateKey = "2026-11-14",
            dueDateKey = null,
            affectsInitialBalance = true,
            exchangeRate = null
        )
        financeRepo.addLoanPayment(borrowedId, BigDecimal("20.00"), null, "2026-11-16", null)

        // Previous debt already reflected in initial balance (does NOT affect balance), subsequent payment DOES (+50)
        val prevLoanId = financeRepo.addLoan(
            direction = LoanDirection.OWED_TO_ME,
            personName = "Ana",
            description = "Deuda anterior",
            currency = CurrencyCode.USD,
            principalAmount = BigDecimal("200.00"),
            dateKey = "2026-10-01",
            dueDateKey = null,
            affectsInitialBalance = false,
            exchangeRate = null
        )
        financeRepo.addLoanPayment(prevLoanId, BigDecimal("50.00"), null, "2026-11-18", "Abono noviembre")

        val txs = financeRepo.observeTransactions().first()
        val loans = financeRepo.observeLoans().first()
        val summary = FinanceCalculator.calculateMonthlySummary("2026-11", txs)
        val balance = FinanceCalculator.calculateTotalBalanceUsd(BigDecimal("500.00"), txs)

        // Strictly only real income (100) and real expense (40); initial balance and loans excluded
        assertEquals(0, BigDecimal("100.00").compareTo(summary.totalIncomeUsd))
        assertEquals(0, BigDecimal("40.00").compareTo(summary.totalExpenseUsd))
        assertEquals(0, BigDecimal("60.00").compareTo(summary.differenceUsd))

        // Balance: 500 + 100 - 40 - 80 + 30 + 50 - 20 + 0 + 50 = 590
        assertEquals(0, BigDecimal("590.00").compareTo(balance))

        val luisLoan = loans.first { it.id == lentId }
        assertEquals(LoanStatus.PARTIAL, luisLoan.status)
        assertEquals(0, BigDecimal("50.00").compareTo(luisLoan.pendingAmount))
    }

    @Test
    fun `fixed expense prevents duplicate monthly payment and resets when expense is deleted`() = runTest {
        financeRepo.saveInitialBalance(BigDecimal("200.00"))
        val fixedId = financeRepo.saveFixedExpense(
            id = null,
            name = "Internet Fibra",
            amount = BigDecimal("35.00"),
            currency = CurrencyCode.USD,
            dueDayOfMonth = 31
        )

        val firstPay = financeRepo.markFixedExpensePaid(
            fixedExpenseId = fixedId,
            monthKey = "2026-11",
            confirmedAmount = BigDecimal("35.00"),
            confirmedDateKey = "2026-11-28",
            confirmedRate = null
        )
        assertTrue(firstPay.isSuccess)

        // Duplicate payment in same month MUST fail
        val secondPay = financeRepo.markFixedExpensePaid(
            fixedExpenseId = fixedId,
            monthKey = "2026-11",
            confirmedAmount = BigDecimal("35.00"),
            confirmedDateKey = "2026-11-29",
            confirmedRate = null
        )
        assertTrue(secondPay.isFailure)

        val fixedItems = financeRepo.observeFixedExpenses().first()
        val txsAfterPay = financeRepo.observeTransactions().first()
        val viewPaid = FinanceCalculator.buildFixedExpensesForMonth(
            fixedItems, txsAfterPay, "2026-11", todayKey = "2026-11-29"
        ).first()
        assertEquals(FixedExpenseStatus.PAID, viewPaid.status)

        // Deleting that expense returns the fixed expense to PENDING
        financeRepo.deleteTransaction(firstPay.getOrThrow())
        val txsAfterDelete = financeRepo.observeTransactions().first()
        val viewReset = FinanceCalculator.buildFixedExpensesForMonth(
            fixedItems, txsAfterDelete, "2026-11", todayKey = "2026-11-29"
        ).first()
        assertEquals(FixedExpenseStatus.PENDING, viewReset.status)
    }

    @Test
    fun `backup export and import validates and restores full state identically`() = runTest {
        financeRepo.saveInitialBalance(BigDecimal("320.50"))
        financeRepo.saveMonthlyBudget(BigDecimal("150.00"))
        financeRepo.addIncome(BigDecimal("200.00"), "Freelance", "2026-11-01")
        financeRepo.addExpense(
            description = "Almuerzo",
            currency = CurrencyCode.VES,
            originalAmount = BigDecimal("1087.00"),
            exchangeRate = BigDecimal("1087.00"),
            dateKey = "2026-11-10"
        )
        val loanId = financeRepo.addLoan(
            direction = LoanDirection.OWED_TO_ME,
            personName = "Pedro",
            description = "Pasaje",
            currency = CurrencyCode.VES,
            principalAmount = BigDecimal("2174.00"),
            dateKey = "2026-11-11",
            dueDateKey = "2026-11-30",
            affectsInitialBalance = true,
            exchangeRate = BigDecimal("1087.00")
        )
        financeRepo.addLoanPayment(loanId, BigDecimal("1087.00"), BigDecimal("1100.00"), "2026-11-15", "Mitad")
        financeRepo.saveFixedExpense(null, "Teléfono", BigDecimal("12.00"), CurrencyCode.USD, 15)

        val originalSettings = financeRepo.observeSettings().first()
        val originalTxs = financeRepo.observeTransactions().first()
        val originalBalance = FinanceCalculator.calculateTotalBalanceUsd(
            originalSettings.initialBalanceUsd,
            originalTxs
        )

        val exportedJson = backupRepo.exportToJson()

        // Corrupt/invalid backups must fail cleanly
        assertTrue(backupRepo.parseAndValidate("{ invalid json").isFailure)
        assertTrue(backupRepo.parseAndValidate("").isFailure)
        assertTrue(backupRepo.parseAndValidate(exportedJson.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")).isFailure)

        // Restore into a completely fresh store
        val targetStore = InMemoryFinanceStore()
        val targetBackupRepo = targetStore.createBackupRepository(moshi)
        val targetFinanceRepo = targetStore.createFinanceRepository()

        val validated = targetBackupRepo.parseAndValidate(exportedJson).getOrThrow()
        assertEquals(originalTxs.size, validated.transactionCount)
        assertEquals(1, validated.loanCount)
        assertEquals(1, validated.fixedExpenseCount)

        targetBackupRepo.replaceAllData(validated)

        val restoredSettings = targetFinanceRepo.observeSettings().first()
        val restoredTxs = targetFinanceRepo.observeTransactions().first()
        val restoredLoans = targetFinanceRepo.observeLoans().first()
        val restoredFixed = targetFinanceRepo.observeFixedExpenses().first()
        val restoredBalance = FinanceCalculator.calculateTotalBalanceUsd(
            restoredSettings.initialBalanceUsd,
            restoredTxs
        )

        assertEquals(0, originalSettings.initialBalanceUsd.compareTo(restoredSettings.initialBalanceUsd))
        assertEquals(0, originalSettings.monthlyBudgetUsd!!.compareTo(restoredSettings.monthlyBudgetUsd))
        assertEquals(originalTxs.size, restoredTxs.size)
        assertEquals(1, restoredLoans.size)
        assertEquals(0, BigDecimal("1087").compareTo(restoredLoans.first().pendingAmount))
        assertEquals(1, restoredFixed.size)
        assertEquals(0, originalBalance.compareTo(restoredBalance))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `rate refresh message distinguishes manual mode, automatic mode, and failures`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                var nextRemoteResult: RateFetchResult = RateFetchResult.Success(BigDecimal("1105.50"), 10)
                val rateRepo = DefaultExchangeRateRepository(
                    remoteSource = object : ExchangeRateRemoteSource {
                        override suspend fun fetchUsdtToVesRate(): RateFetchResult = nextRemoteResult
                    },
                    settingsDao = store.settingsDao
                )
                val viewModel = MainViewModel(
                    financeRepository = financeRepo,
                    exchangeRateRepository = rateRepo,
                    backupRepository = backupRepo
                )

                val emittedMessages = mutableListOf<String>()
                val collector = launch(dispatcher) {
                    viewModel.snackbarMessages.collect { emittedMessages.add(it) }
                }

                // 1. Automatic mode success: keeps original message format
                viewModel.refreshExchangeRate(showSuccessFeedback = true)
                assertEquals("Tasa actualizada: 1.105,50 Bs/USD", emittedMessages.last())

                // 2. Activate manual rate, then refresh automatic reference: clarifies both values & manual active
                rateRepo.setManualRate(BigDecimal("1200.00"))
                nextRemoteResult = RateFetchResult.Success(BigDecimal("1140.25"), 10)
                viewModel.refreshExchangeRate(showSuccessFeedback = true)

                val settingsAfterManualRefresh = financeRepo.observeSettings().first()
                assertTrue(settingsAfterManualRefresh.isUsingManualRate)
                assertEquals(0, BigDecimal("1200.00").compareTo(settingsAfterManualRefresh.activeRate))
                assertEquals(0, BigDecimal("1140.25").compareTo(settingsAfterManualRefresh.autoRate))

                val manualSuccessMsg = emittedMessages.last()
                assertTrue(manualSuccessMsg.contains("Referencia automática actualizada"))
                assertTrue(manualSuccessMsg.contains("1.140,25"))
                assertTrue(manualSuccessMsg.contains("tasa manual"))
                assertTrue(manualSuccessMsg.contains("1.200,00"))
                assertFalse(manualSuccessMsg.startsWith("Tasa actualizada:"))

                // 3. Failure in manual mode: must NOT show success
                nextRemoteResult = RateFetchResult.Failure("Sin conexión a Binance")
                viewModel.refreshExchangeRate(showSuccessFeedback = true)
                val manualFailMsg = emittedMessages.last()
                assertTrue(manualFailMsg.contains("No se pudo actualizar"))
                assertTrue(manualFailMsg.contains("Sin conexión a Binance"))
                assertFalse(manualFailMsg.contains("actualizada"))

                // 4. Failure in automatic mode: must NOT show success
                val autoFailMsg = MainViewModel.formatRateRefreshMessage(
                    result = RateFetchResult.Failure("Error de red"),
                    settings = AppSettings(isManualRate = false, autoRate = BigDecimal("1140.25"))
                )
                assertTrue(autoFailMsg.contains("No se pudo actualizar"))
                assertFalse(autoFailMsg.contains("actualizada"))

                collector.cancel()
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `backup validation rejects duplicate IDs and invalid loan references while keeping current data intact`() = runTest {
        // Seed existing data that MUST stay completely untouched if any import fails
        financeRepo.saveInitialBalance(BigDecimal("450.00"))
        financeRepo.addIncome(BigDecimal("120.00"), "Pago existente", "2026-11-10")
        val existingLoanId = financeRepo.addLoan(
            direction = LoanDirection.OWED_TO_ME,
            personName = "Carlos",
            description = "Préstamo vigente",
            currency = CurrencyCode.USD,
            principalAmount = BigDecimal("60.00"),
            dateKey = "2026-11-12",
            dueDateKey = "2026-12-20",
            affectsInitialBalance = true,
            exchangeRate = null
        )
        financeRepo.saveFixedExpense(null, "Agua", BigDecimal("15.00"), CurrencyCode.USD, 10)

        val snapshotSettings = financeRepo.observeSettings().first()
        val snapshotTxs = financeRepo.observeTransactions().first()
        val snapshotLoans = financeRepo.observeLoans().first()
        val snapshotFixed = financeRepo.observeFixedExpenses().first()

        // Helper to run the same import path as MainViewModel (validate first, never replace on failure)
        suspend fun attemptImport(rawJson: String): Result<Unit> {
            val validated = backupRepo.parseAndValidate(rawJson)
            if (validated.isFailure) {
                return Result.failure(validated.exceptionOrNull()!!)
            }
            backupRepo.replaceAllData(validated.getOrThrow())
            return Result.success(Unit)
        }

        // 1. Duplicate transaction IDs
        val duplicateTxJson = """
            {
              "schemaVersion": 1,
              "app": "SaldoClaro",
              "exportedAtMillis": 1700000000000,
              "settings": {
                "initialBalanceUsd": "100.00",
                "isInitialBalanceConfigured": true,
                "autoRate": null,
                "autoRateUpdatedAtMillis": null,
                "manualRate": null,
                "manualRateUpdatedAtMillis": null,
                "isManualRate": false,
                "monthlyBudgetUsd": null
              },
              "transactions": [
                {
                  "id": 7,
                  "type": "INCOME",
                  "description": "Pago A",
                  "currency": "USD",
                  "originalAmount": "50.00",
                  "exchangeRate": null,
                  "usdEquivalent": "50.00",
                  "dateKey": "2026-11-01",
                  "createdAtMillis": 1700000000001,
                  "affectsBalance": true,
                  "loanId": null,
                  "fixedExpenseId": null,
                  "fixedExpenseMonthKey": null
                },
                {
                  "id": 7,
                  "type": "EXPENSE",
                  "description": "Gasto B",
                  "currency": "USD",
                  "originalAmount": "10.00",
                  "exchangeRate": null,
                  "usdEquivalent": "10.00",
                  "dateKey": "2026-11-02",
                  "createdAtMillis": 1700000000002,
                  "affectsBalance": true,
                  "loanId": null,
                  "fixedExpenseId": null,
                  "fixedExpenseMonthKey": null
                }
              ],
              "loans": [],
              "fixedExpenses": []
            }
        """.trimIndent()
        val dupTxResult = attemptImport(duplicateTxJson)
        assertTrue(dupTxResult.isFailure)
        assertTrue(dupTxResult.exceptionOrNull()!!.message!!.contains("ID duplicado (7)"))

        // 2. Duplicate loan IDs
        val duplicateLoanJson = """
            {
              "schemaVersion": 1,
              "app": "SaldoClaro",
              "exportedAtMillis": 1700000000000,
              "settings": {
                "initialBalanceUsd": "100.00",
                "isInitialBalanceConfigured": true,
                "autoRate": null,
                "autoRateUpdatedAtMillis": null,
                "manualRate": null,
                "manualRateUpdatedAtMillis": null,
                "isManualRate": false,
                "monthlyBudgetUsd": null
              },
              "transactions": [],
              "loans": [
                {
                  "id": 3,
                  "direction": "OWED_TO_ME",
                  "personName": "Ana",
                  "description": "Préstamo 1",
                  "currency": "USD",
                  "principalAmount": "20.00",
                  "dateKey": "2026-11-01",
                  "dueDateKey": null,
                  "affectsInitialBalance": false,
                  "initialExchangeRate": null,
                  "initialUsdEquivalent": null,
                  "createdAtMillis": 1700000000001
                },
                {
                  "id": 3,
                  "direction": "I_OWE",
                  "personName": "Luis",
                  "description": "Préstamo 2",
                  "currency": "USD",
                  "principalAmount": "30.00",
                  "dateKey": "2026-11-02",
                  "dueDateKey": null,
                  "affectsInitialBalance": false,
                  "initialExchangeRate": null,
                  "initialUsdEquivalent": null,
                  "createdAtMillis": 1700000000002
                }
              ],
              "fixedExpenses": []
            }
        """.trimIndent()
        val dupLoanResult = attemptImport(duplicateLoanJson)
        assertTrue(dupLoanResult.isFailure)
        assertTrue(dupLoanResult.exceptionOrNull()!!.message!!.contains("ID duplicado (3)"))

        // 3. Duplicate fixed expense IDs
        val duplicateFixedJson = """
            {
              "schemaVersion": 1,
              "app": "SaldoClaro",
              "exportedAtMillis": 1700000000000,
              "settings": {
                "initialBalanceUsd": "100.00",
                "isInitialBalanceConfigured": true,
                "autoRate": null,
                "autoRateUpdatedAtMillis": null,
                "manualRate": null,
                "manualRateUpdatedAtMillis": null,
                "isManualRate": false,
                "monthlyBudgetUsd": null
              },
              "transactions": [],
              "loans": [],
              "fixedExpenses": [
                {
                  "id": 5,
                  "name": "Internet",
                  "amount": "30.00",
                  "currency": "USD",
                  "dueDayOfMonth": 15,
                  "createdAtMillis": 1700000000001
                },
                {
                  "id": 5,
                  "name": "Luz",
                  "amount": "10.00",
                  "currency": "USD",
                  "dueDayOfMonth": 20,
                  "createdAtMillis": 1700000000002
                }
              ]
            }
        """.trimIndent()
        val dupFixedResult = attemptImport(duplicateFixedJson)
        assertTrue(dupFixedResult.isFailure)
        assertTrue(dupFixedResult.exceptionOrNull()!!.message!!.contains("ID duplicado (5)"))

        // 4. Transaction referencing a loanId that does not exist in loans[]
        val danglingLoanRefJson = """
            {
              "schemaVersion": 1,
              "app": "SaldoClaro",
              "exportedAtMillis": 1700000000000,
              "settings": {
                "initialBalanceUsd": "100.00",
                "isInitialBalanceConfigured": true,
                "autoRate": null,
                "autoRateUpdatedAtMillis": null,
                "manualRate": null,
                "manualRateUpdatedAtMillis": null,
                "isManualRate": false,
                "monthlyBudgetUsd": null
              },
              "transactions": [
                {
                  "id": 10,
                  "type": "LOAN_PAYMENT_RECEIVED",
                  "description": "Abono huérfano",
                  "currency": "USD",
                  "originalAmount": "25.00",
                  "exchangeRate": null,
                  "usdEquivalent": "25.00",
                  "dateKey": "2026-11-05",
                  "createdAtMillis": 1700000000001,
                  "affectsBalance": true,
                  "loanId": 999,
                  "fixedExpenseId": null,
                  "fixedExpenseMonthKey": null
                }
              ],
              "loans": [],
              "fixedExpenses": []
            }
        """.trimIndent()
        val danglingResult = attemptImport(danglingLoanRefJson)
        assertTrue(danglingResult.isFailure)
        assertTrue(danglingResult.exceptionOrNull()!!.message!!.contains("préstamo inexistente"))

        // 5. Loan movement with null loanId
        val missingLoanIdJson = danglingLoanRefJson.replace("\"loanId\": 999", "\"loanId\": null")
        val missingLoanResult = attemptImport(missingLoanIdJson)
        assertTrue(missingLoanResult.isFailure)
        assertTrue(missingLoanResult.exceptionOrNull()!!.message!!.contains("préstamo asociado"))

        // Verify existing data remained 100% intact after all failed import attempts
        assertEquals(snapshotSettings, financeRepo.observeSettings().first())
        assertEquals(snapshotTxs, financeRepo.observeTransactions().first())
        assertEquals(snapshotLoans, financeRepo.observeLoans().first())
        assertEquals(snapshotFixed, financeRepo.observeFixedExpenses().first())
        assertTrue(financeRepo.observeLoans().first().any { it.id == existingLoanId })
    }

    @Test
    fun `future dates are rejected for incomes, expenses, fixed payments, and loan payments, but allowed for loan due dates`() = runTest {
        financeRepo.saveInitialBalance(BigDecimal("300.00"))
        val loanId = financeRepo.addLoan(
            direction = LoanDirection.OWED_TO_ME,
            personName = "Elena",
            description = "Préstamo con vencimiento futuro",
            currency = CurrencyCode.USD,
            principalAmount = BigDecimal("50.00"),
            dateKey = "2026-11-29",
            dueDateKey = "2027-02-15", // Future due date MUST be allowed
            affectsInitialBalance = true,
            exchangeRate = null
        )
        val savedLoan = financeRepo.observeLoans().first().first { it.id == loanId }
        assertEquals("2027-02-15", savedLoan.dueDateKey)

        val fixedId = financeRepo.saveFixedExpense(null, "Alquiler", BigDecimal("100.00"), CurrencyCode.USD, 5)

        // Future income -> rejected
        val futureIncome = runCatching {
            financeRepo.addIncome(BigDecimal("50.00"), "Pago futuro", "2026-11-30")
        }
        assertTrue(futureIncome.isFailure)

        // Future expense -> rejected
        val futureExpense = runCatching {
            financeRepo.addExpense("Compra futura", CurrencyCode.USD, BigDecimal("10.00"), null, "2026-12-01")
        }
        assertTrue(futureExpense.isFailure)

        // Future loan payment -> rejected
        val futureLoanPay = runCatching {
            financeRepo.addLoanPayment(loanId, BigDecimal("10.00"), null, "2026-12-02", "Abono futuro")
        }
        assertTrue(futureLoanPay.isFailure)

        // Future fixed expense payment -> rejected
        val futureFixedPay = financeRepo.markFixedExpensePaid(
            fixedExpenseId = fixedId,
            monthKey = "2026-11",
            confirmedAmount = BigDecimal("100.00"),
            confirmedDateKey = "2026-12-01",
            confirmedRate = null
        )
        assertTrue(futureFixedPay.isFailure)

        // Today's date -> allowed
        financeRepo.addIncome(BigDecimal("25.00"), "Pago hoy", "2026-11-29")
        financeRepo.addExpense("Gasto hoy", CurrencyCode.USD, BigDecimal("5.00"), null, "2026-11-29")
        financeRepo.addLoanPayment(loanId, BigDecimal("10.00"), null, "2026-11-29", "Abono hoy")
        assertTrue(
            financeRepo.markFixedExpensePaid(fixedId, "2026-11", BigDecimal("100.00"), "2026-11-29", null).isSuccess
        )
    }

    @Test
    fun `Bolivares BDV income and BDV expense stay isolated from USD balance and survive JSON backup`() = runTest {
        financeRepo.saveInitialBalance(BigDecimal("100.00"))

        // User's exact example: mother gave 10,000 Bs (must NOT add to USD total)
        financeRepo.addIncome(
            amountUsdt = BigDecimal("10000.00"),
            description = "Mi mamá me dio 10 mil bolívares",
            dateKey = "2026-11-25",
            currency = CurrencyCode.VES
        )

        val txsAfterBsIncome = financeRepo.observeTransactions().first()
        assertEquals(0, BigDecimal("100.00").compareTo(
            FinanceCalculator.calculateTotalBalanceUsd(BigDecimal("100.00"), txsAfterBsIncome)
        ))
        assertEquals(0, BigDecimal("10000.00").compareTo(
            FinanceCalculator.calculateTotalBalanceBs(txsAfterBsIncome)
        ))
        val summaryAfterBsIncome = FinanceCalculator.calculateMonthlySummary("2026-11", txsAfterBsIncome)
        assertEquals(0, BigDecimal.ZERO.compareTo(summaryAfterBsIncome.totalIncomeUsd))

        // Regular Bs expense (converted from USD at rate 1000 -> -2 USD, leaves BDV Bs untouched)
        financeRepo.addExpense(
            description = "Café en Bs desde USD",
            currency = CurrencyCode.VES,
            originalAmount = BigDecimal("2000.00"),
            exchangeRate = BigDecimal("1000.00"),
            dateKey = "2026-11-26",
            deductFromVesBalance = false
        )

        // BDV-funded Bs expense (no rate needed -> -1500 Bs from BDV, leaves USD untouched)
        financeRepo.addExpense(
            description = "Panadería pagada desde BDV",
            currency = CurrencyCode.VES,
            originalAmount = BigDecimal("1500.00"),
            exchangeRate = null,
            dateKey = "2026-11-27",
            deductFromVesBalance = true
        )

        val txsFinal = financeRepo.observeTransactions().first()
        assertEquals(0, BigDecimal("98.00").compareTo(
            FinanceCalculator.calculateTotalBalanceUsd(BigDecimal("100.00"), txsFinal)
        ))
        assertEquals(0, BigDecimal("8500.00").compareTo(
            FinanceCalculator.calculateTotalBalanceBs(txsFinal)
        ))

        // Verify JSON backup schema v1 exports, validates, and restores both balances identically
        val json = backupRepo.exportToJson()
        val targetStore = InMemoryFinanceStore()
        val targetBackup = targetStore.createBackupRepository(moshi)
        val targetFinance = targetStore.createFinanceRepository()

        val validated = targetBackup.parseAndValidate(json).getOrThrow()
        targetBackup.replaceAllData(validated)

        val restoredSettings = targetFinance.observeSettings().first()
        val restoredTxs = targetFinance.observeTransactions().first()
        assertEquals(0, BigDecimal("98.00").compareTo(
            FinanceCalculator.calculateTotalBalanceUsd(restoredSettings.initialBalanceUsd, restoredTxs)
        ))
        assertEquals(0, BigDecimal("8500.00").compareTo(
            FinanceCalculator.calculateTotalBalanceBs(restoredTxs)
        ))
    }

    @Test
    fun `P2P sell and buy transfers update USD and BDV balances, stay excluded from monthly summary, and survive JSON backup`() = runTest {
        financeRepo.saveInitialBalance(BigDecimal("100.00"))

        // Sell 20 USDT at 1000 Bs/USD -> -20 USD, +20,000 Bs in BDV
        financeRepo.addP2pTransfer(
            isSellingUsdt = true,
            inputAmount = BigDecimal("20.00"),
            exchangeRate = BigDecimal("1000.00"),
            dateKey = "2026-11-28"
        )

        val txsAfterSell = financeRepo.observeTransactions().first()
        assertEquals(2, txsAfterSell.size)
        assertTrue(txsAfterSell.all { it.isP2pTransfer })
        assertEquals(0, BigDecimal("80.00").compareTo(
            FinanceCalculator.calculateTotalBalanceUsd(BigDecimal("100.00"), txsAfterSell)
        ))
        assertEquals(0, BigDecimal("20000.00").compareTo(
            FinanceCalculator.calculateTotalBalanceBs(txsAfterSell)
        ))

        // Buy USDT using 5,000 Bs at 1000 Bs/USD -> -5,000 Bs from BDV, +5 USD
        financeRepo.addP2pTransfer(
            isSellingUsdt = false,
            inputAmount = BigDecimal("5000.00"),
            exchangeRate = BigDecimal("1000.00"),
            dateKey = "2026-11-29"
        )

        val txsAfterBuy = financeRepo.observeTransactions().first()
        assertEquals(4, txsAfterBuy.size)
        assertTrue(txsAfterBuy.all { it.isP2pTransfer })
        assertEquals(0, BigDecimal("85.00").compareTo(
            FinanceCalculator.calculateTotalBalanceUsd(BigDecimal("100.00"), txsAfterBuy)
        ))
        assertEquals(0, BigDecimal("15000.00").compareTo(
            FinanceCalculator.calculateTotalBalanceBs(txsAfterBuy)
        ))

        // Monthly summary must NOT treat P2P internal transfers as income or expense
        val summary = FinanceCalculator.calculateMonthlySummary("2026-11", txsAfterBuy)
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.totalIncomeUsd))
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.totalExpenseUsd))

        // JSON backup schema v1 round-trip
        val json = backupRepo.exportToJson()
        val targetStore = InMemoryFinanceStore()
        val targetBackup = targetStore.createBackupRepository(moshi)
        val targetFinance = targetStore.createFinanceRepository()

        val validated = targetBackup.parseAndValidate(json).getOrThrow()
        assertEquals(4, validated.transactionCount)
        targetBackup.replaceAllData(validated)

        val restoredSettings = targetFinance.observeSettings().first()
        val restoredTxs = targetFinance.observeTransactions().first()
        assertEquals(0, BigDecimal("85.00").compareTo(
            FinanceCalculator.calculateTotalBalanceUsd(restoredSettings.initialBalanceUsd, restoredTxs)
        ))
        assertEquals(0, BigDecimal("15000.00").compareTo(
            FinanceCalculator.calculateTotalBalanceBs(restoredTxs)
        ))
    }
}

private class InMemoryFinanceStore {
    private val settingsFlow = MutableStateFlow<AppSettingsEntity?>(null)
    private val txFlow = MutableStateFlow<List<TransactionEntity>>(emptyList())
    private val loanFlow = MutableStateFlow<List<LoanEntity>>(emptyList())
    private val fixedFlow = MutableStateFlow<List<FixedExpenseEntity>>(emptyList())
    private var txSeq = 1L
    private var loanSeq = 1L
    private var fixedSeq = 1L

    val settingsDao = object : AppSettingsDao {
        override fun observeSettings(): Flow<AppSettingsEntity?> = settingsFlow
        override suspend fun getSettings(): AppSettingsEntity? = settingsFlow.value
        override suspend fun upsert(settings: AppSettingsEntity) {
            settingsFlow.value = settings
        }
        override suspend fun deleteAll() {
            settingsFlow.value = null
        }
    }

    val transactionDao = object : TransactionDao {
        override fun observeAll(): Flow<List<TransactionEntity>> = txFlow
        override suspend fun getAll(): List<TransactionEntity> = txFlow.value
        override suspend fun getById(id: Long): TransactionEntity? = txFlow.value.firstOrNull { it.id == id }
        override suspend fun getByLoanId(loanId: Long): List<TransactionEntity> =
            txFlow.value.filter { it.loanId == loanId }
        override suspend fun getFixedExpensePayment(fixedExpenseId: Long, monthKey: String): TransactionEntity? =
            txFlow.value.firstOrNull { it.fixedExpenseId == fixedExpenseId && it.fixedExpenseMonthKey == monthKey }
        override suspend fun insert(transaction: TransactionEntity): Long {
            val id = if (transaction.id == 0L) txSeq++ else {
                txSeq = maxOf(txSeq, transaction.id + 1)
                transaction.id
            }
            val saved = transaction.copy(id = id)
            txFlow.value = (txFlow.value.filterNot { it.id == id } + saved)
                .sortedWith(compareByDescending<TransactionEntity> { it.dateKey }.thenByDescending { it.createdAtMillis }.thenByDescending { it.id })
            return id
        }
        override suspend fun insertAll(transactions: List<TransactionEntity>) {
            transactions.forEach { insert(it) }
        }
        override suspend fun update(transaction: TransactionEntity) {
            insert(transaction)
        }
        override suspend fun deleteById(id: Long) {
            txFlow.value = txFlow.value.filterNot { it.id == id }
        }
        override suspend fun deleteByLoanId(loanId: Long) {
            txFlow.value = txFlow.value.filterNot { it.loanId == loanId }
        }
        override suspend fun deleteAll() {
            txFlow.value = emptyList()
        }
    }

    val loanDao = object : LoanDao {
        override fun observeAll(): Flow<List<LoanEntity>> = loanFlow
        override suspend fun getAll(): List<LoanEntity> = loanFlow.value
        override suspend fun getById(id: Long): LoanEntity? = loanFlow.value.firstOrNull { it.id == id }
        override suspend fun insert(loan: LoanEntity): Long {
            val id = if (loan.id == 0L) loanSeq++ else {
                loanSeq = maxOf(loanSeq, loan.id + 1)
                loan.id
            }
            val saved = loan.copy(id = id)
            loanFlow.value = (loanFlow.value.filterNot { it.id == id } + saved)
                .sortedWith(compareByDescending<LoanEntity> { it.dateKey }.thenByDescending { it.createdAtMillis }.thenByDescending { it.id })
            return id
        }
        override suspend fun insertAll(loans: List<LoanEntity>) {
            loans.forEach { insert(it) }
        }
        override suspend fun update(loan: LoanEntity) {
            insert(loan)
        }
        override suspend fun deleteById(id: Long) {
            loanFlow.value = loanFlow.value.filterNot { it.id == id }
        }
        override suspend fun deleteAll() {
            loanFlow.value = emptyList()
        }
    }

    val fixedExpenseDao = object : FixedExpenseDao {
        override fun observeAll(): Flow<List<FixedExpenseEntity>> = fixedFlow
        override suspend fun getAll(): List<FixedExpenseEntity> = fixedFlow.value
        override suspend fun getById(id: Long): FixedExpenseEntity? = fixedFlow.value.firstOrNull { it.id == id }
        override suspend fun insert(fixedExpense: FixedExpenseEntity): Long {
            val id = if (fixedExpense.id == 0L) fixedSeq++ else {
                fixedSeq = maxOf(fixedSeq, fixedExpense.id + 1)
                fixedExpense.id
            }
            val saved = fixedExpense.copy(id = id)
            fixedFlow.value = (fixedFlow.value.filterNot { it.id == id } + saved)
                .sortedWith(compareBy<FixedExpenseEntity> { it.dueDayOfMonth }.thenBy { it.name })
            return id
        }
        override suspend fun insertAll(fixedExpenses: List<FixedExpenseEntity>) {
            fixedExpenses.forEach { insert(it) }
        }
        override suspend fun update(fixedExpense: FixedExpenseEntity) {
            insert(fixedExpense)
        }
        override suspend fun deleteById(id: Long) {
            fixedFlow.value = fixedFlow.value.filterNot { it.id == id }
        }
        override suspend fun deleteAll() {
            fixedFlow.value = emptyList()
        }
    }

    fun createFinanceRepository(
        todayProvider: () -> String = { "2026-11-29" }
    ): RoomFinanceRepository =
        RoomFinanceRepository(
            settingsDao = settingsDao,
            transactionDao = transactionDao,
            loanDao = loanDao,
            fixedExpenseDao = fixedExpenseDao,
            runInTransaction = { block -> block() },
            todayProvider = todayProvider
        )

    fun createBackupRepository(moshi: Moshi): BackupRepository =
        BackupRepository(
            settingsDao = settingsDao,
            transactionDao = transactionDao,
            loanDao = loanDao,
            fixedExpenseDao = fixedExpenseDao,
            runInTransaction = { block -> block() },
            moshi = moshi
        )
}
