package com.example

import com.example.data.firebase.CloudBackupChunkData
import com.example.data.firebase.CloudBackupCorruptException
import com.example.data.firebase.CloudBackupManager
import com.example.data.firebase.CloudBackupMetadata
import com.example.data.firebase.CloudBackupOfflineException
import com.example.data.firebase.CloudBackupStorage
import com.example.data.local.AppSettingsDao
import com.example.data.local.AppSettingsEntity
import com.example.data.local.FixedExpenseDao
import com.example.data.local.FixedExpenseEntity
import com.example.data.local.LoanDao
import com.example.data.local.LoanEntity
import com.example.data.local.TransactionDao
import com.example.data.local.TransactionEntity
import com.example.data.repository.BackupRepository
import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudBackupManagerTest {

    private val moshi = Moshi.Builder().build()

    private class InMemoryRoomStore {
        val settings = MutableStateFlow<AppSettingsEntity?>(null)
        val transactions = MutableStateFlow<List<TransactionEntity>>(emptyList())
        val loans = MutableStateFlow<List<LoanEntity>>(emptyList())
        val fixedExpenses = MutableStateFlow<List<FixedExpenseEntity>>(emptyList())

        val settingsDao = object : AppSettingsDao {
            override fun observeSettings(): Flow<AppSettingsEntity?> = settings
            override suspend fun getSettings(): AppSettingsEntity? = settings.value
            override suspend fun upsert(settings: AppSettingsEntity) {
                this@InMemoryRoomStore.settings.value = settings
            }
            override suspend fun deleteAll() {
                this@InMemoryRoomStore.settings.value = null
            }
        }

        val transactionDao = object : TransactionDao {
            override fun observeAll(): Flow<List<TransactionEntity>> = transactions
            override suspend fun getAll(): List<TransactionEntity> = transactions.value
            override suspend fun getById(id: Long): TransactionEntity? =
                transactions.value.firstOrNull { it.id == id }
            override suspend fun insert(entity: TransactionEntity): Long {
                val id = if (entity.id == 0L) (transactions.value.maxOfOrNull { it.id } ?: 0L) + 1L else entity.id
                transactions.value = transactions.value.filterNot { it.id == id } + entity.copy(id = id)
                return id
            }
            override suspend fun insertAll(entities: List<TransactionEntity>) {
                transactions.value = entities.toList()
            }
            override suspend fun update(entity: TransactionEntity) {
                transactions.value = transactions.value.map { if (it.id == entity.id) entity else it }
            }
            override suspend fun deleteById(id: Long) {
                transactions.value = transactions.value.filterNot { it.id == id }
            }
            override suspend fun deleteByLoanId(loanId: Long) {
                transactions.value = transactions.value.filterNot { it.loanId == loanId }
            }
            override suspend fun getByLoanId(loanId: Long): List<TransactionEntity> =
                transactions.value.filter { it.loanId == loanId }
            override suspend fun getFixedExpensePayment(fixedExpenseId: Long, monthKey: String): TransactionEntity? =
                transactions.value.firstOrNull {
                    it.fixedExpenseId == fixedExpenseId && it.fixedExpenseMonthKey == monthKey
                }
            override suspend fun deleteAll() {
                transactions.value = emptyList()
            }
        }

        val loanDao = object : LoanDao {
            override fun observeAll(): Flow<List<LoanEntity>> = loans
            override suspend fun getAll(): List<LoanEntity> = loans.value
            override suspend fun getById(id: Long): LoanEntity? = loans.value.firstOrNull { it.id == id }
            override suspend fun insert(entity: LoanEntity): Long {
                val id = if (entity.id == 0L) (loans.value.maxOfOrNull { it.id } ?: 0L) + 1L else entity.id
                loans.value = loans.value.filterNot { it.id == id } + entity.copy(id = id)
                return id
            }
            override suspend fun insertAll(entities: List<LoanEntity>) {
                loans.value = entities.toList()
            }
            override suspend fun update(loan: LoanEntity) {
                loans.value = loans.value.map { if (it.id == loan.id) loan else it }
            }
            override suspend fun deleteById(id: Long) {
                loans.value = loans.value.filterNot { it.id == id }
            }
            override suspend fun deleteAll() {
                loans.value = emptyList()
            }
        }

        val fixedExpenseDao = object : FixedExpenseDao {
            override fun observeAll(): Flow<List<FixedExpenseEntity>> = fixedExpenses
            override suspend fun getAll(): List<FixedExpenseEntity> = fixedExpenses.value
            override suspend fun getById(id: Long): FixedExpenseEntity? =
                fixedExpenses.value.firstOrNull { it.id == id }
            override suspend fun insert(entity: FixedExpenseEntity): Long {
                val id = if (entity.id == 0L) (fixedExpenses.value.maxOfOrNull { it.id } ?: 0L) + 1L else entity.id
                fixedExpenses.value = fixedExpenses.value.filterNot { it.id == id } + entity.copy(id = id)
                return id
            }
            override suspend fun insertAll(entities: List<FixedExpenseEntity>) {
                fixedExpenses.value = entities.toList()
            }
            override suspend fun update(entity: FixedExpenseEntity) {
                fixedExpenses.value = fixedExpenses.value.map { if (it.id == entity.id) entity else it }
            }
            override suspend fun deleteById(id: Long) {
                fixedExpenses.value = fixedExpenses.value.filterNot { it.id == id }
            }
            override suspend fun deleteAll() {
                fixedExpenses.value = emptyList()
            }
        }

        fun createBackupRepository(moshi: Moshi): BackupRepository = BackupRepository(
            settingsDao = settingsDao,
            transactionDao = transactionDao,
            loanDao = loanDao,
            fixedExpenseDao = fixedExpenseDao,
            runInTransaction = { block -> block() },
            moshi = moshi,
            clock = { 1730000000000L }
        )

        fun seedSampleData(descriptionPrefix: String = "Compra") {
            settings.value = AppSettingsEntity(
                initialBalanceUsd = "320.50",
                isInitialBalanceConfigured = true,
                autoRate = "52.4000",
                autoRateUpdatedAtMillis = 1730000000000L,
                manualRate = null,
                manualRateUpdatedAtMillis = null,
                isManualRate = false,
                monthlyBudgetUsd = "250.00"
            )
            loans.value = listOf(
                LoanEntity(
                    id = 10L,
                    direction = com.example.data.local.LoanDirection.OWED_TO_ME.name,
                    personName = "Carlos",
                    description = "Préstamo de prueba",
                    currency = "USD",
                    principalAmount = "40.00",
                    dateKey = "2026-03-01",
                    dueDateKey = "2026-04-01",
                    affectsInitialBalance = true,
                    initialExchangeRate = null,
                    initialUsdEquivalent = "40.00",
                    createdAtMillis = 1730000000000L
                )
            )
            fixedExpenses.value = listOf(
                FixedExpenseEntity(
                    id = 20L,
                    name = "Internet Fibra",
                    amount = "35.00",
                    currency = "USD",
                    dueDayOfMonth = 15,
                    createdAtMillis = 1730000000000L
                )
            )
            transactions.value = listOf(
                TransactionEntity(
                    id = 1L,
                    type = "INCOME",
                    description = "$descriptionPrefix pago cliente",
                    currency = "USD",
                    originalAmount = "500.00",
                    exchangeRate = null,
                    usdEquivalent = "500.00",
                    dateKey = "2026-03-01",
                    createdAtMillis = 1730000000000L,
                    affectsBalance = true,
                    loanId = null,
                    fixedExpenseId = null,
                    fixedExpenseMonthKey = null
                ),
                TransactionEntity(
                    id = 2L,
                    type = "EXPENSE",
                    description = "$descriptionPrefix Farmatodo medicinas y vitaminas",
                    currency = "VES",
                    originalAmount = "1048.00",
                    exchangeRate = "52.4000",
                    usdEquivalent = "20.00",
                    dateKey = "2026-03-02",
                    createdAtMillis = 1730000001000L,
                    affectsBalance = true,
                    loanId = null,
                    fixedExpenseId = null,
                    fixedExpenseMonthKey = null
                ),
                TransactionEntity(
                    id = 3L,
                    type = "LOAN_GIVEN",
                    description = "Préstamo a Carlos",
                    currency = "USD",
                    originalAmount = "40.00",
                    exchangeRate = null,
                    usdEquivalent = "40.00",
                    dateKey = "2026-03-01",
                    createdAtMillis = 1730000002000L,
                    affectsBalance = true,
                    loanId = 10L,
                    fixedExpenseId = null,
                    fixedExpenseMonthKey = null
                )
            )
        }
    }

    private class FakeCloudBackupStorage : CloudBackupStorage {
        var online: Boolean = true
        var failOnChunkIndex: Int? = null
        var serverClockMillis: Long = 1735000000000L
        var writeAttempts: Int = 0

        val manifests = mutableMapOf<String, CloudBackupMetadata>()
        val chunks = mutableMapOf<Triple<String, String, Int>, CloudBackupChunkData>()

        override fun isOnline(): Boolean = online

        override suspend fun readCurrentManifest(userId: String): CloudBackupMetadata? {
            if (!online) throw CloudBackupOfflineException()
            return manifests[userId]
        }

        override suspend fun writeChunkAndConfirm(userId: String, chunk: CloudBackupChunkData) {
            writeAttempts++
            if (!online) throw CloudBackupOfflineException()
            if (failOnChunkIndex == chunk.index) {
                throw IllegalStateException("Fallo simulado de red al subir fragmento ${chunk.index}")
            }
            chunks[Triple(userId, chunk.backupId, chunk.index)] = chunk
        }

        override suspend fun readChunkFromServer(
            userId: String,
            backupId: String,
            index: Int
        ): CloudBackupChunkData? {
            if (!online) throw CloudBackupOfflineException()
            return chunks[Triple(userId, backupId, index)]
        }

        override suspend fun publishCurrentManifestAndConfirm(
            userId: String,
            metadata: CloudBackupMetadata
        ): CloudBackupMetadata {
            writeAttempts++
            if (!online) throw CloudBackupOfflineException()
            val confirmed = metadata.copy(confirmedAtMillis = serverClockMillis)
            serverClockMillis += 60_000L
            manifests[userId] = confirmed
            return confirmed
        }

        override suspend fun deleteRevisionChunks(userId: String, backupId: String, chunkCount: Int) {
            for (i in 0 until chunkCount) {
                chunks.remove(Triple(userId, backupId, i))
            }
        }

        override suspend fun deleteCurrentManifestAndConfirm(userId: String) {
            if (!online) throw CloudBackupOfflineException()
            manifests.remove(userId)
        }
    }

    @Test
    fun offlineUploadAndRestoreFailCleanlyWithoutWritingOrModifyingLocalData() = runTest {
        val localStore = InMemoryRoomStore().apply { seedSampleData("LocalOriginal") }
        val storage = FakeCloudBackupStorage().apply { online = false }
        val manager = CloudBackupManager(localStore.createBackupRepository(moshi), storage)

        val uploadResult = manager.uploadManualBackup("uid_test")
        assertTrue(uploadResult.isFailure)
        assertTrue(uploadResult.exceptionOrNull() is CloudBackupOfflineException)
        assertEquals(0, storage.writeAttempts)
        assertTrue(storage.manifests.isEmpty())

        val restoreResult = manager.downloadAndValidateCloudBackup("uid_test")
        assertTrue(restoreResult.isFailure)
        assertTrue(restoreResult.exceptionOrNull() is CloudBackupOfflineException)
        assertEquals(3, localStore.transactions.value.size)
        assertEquals("LocalOriginal pago cliente", localStore.transactions.value.first().description)
    }

    @Test
    fun failedUploadMidWayPreservesPreviousCloudBackupIntact() = runTest {
        val localStore = InMemoryRoomStore().apply { seedSampleData("VersionUno") }
        val storage = FakeCloudBackupStorage()
        var seq = 1
        val manager = CloudBackupManager(
            backupService = localStore.createBackupRepository(moshi),
            storage = storage,
            maxChunkUtf8Bytes = 250, // Forces multiple chunks
            backupIdGenerator = { "b_rev_0000000${seq++}" }
        )

        // Upload #1 succeeds across multiple chunks
        val firstUpload = manager.uploadManualBackup("uid_test")
        assertTrue(firstUpload.isSuccess)
        val firstMeta = firstUpload.getOrThrow()
        assertTrue("Expected multi-chunk backup, got ${firstMeta.chunkCount}", firstMeta.chunkCount >= 3)
        assertNotNull(firstMeta.confirmedAtMillis)

        // Modify local data and simulate network drop on chunk index 1 during Upload #2
        localStore.seedSampleData("VersionDosFallida")
        storage.failOnChunkIndex = 1
        val secondUpload = manager.uploadManualBackup("uid_test")
        assertTrue(secondUpload.isFailure)

        // Previous cloud backup MUST remain completely active and restorable!
        storage.failOnChunkIndex = null
        val currentMeta = storage.readCurrentManifest("uid_test")
        assertEquals(firstMeta.backupId, currentMeta?.backupId)

        val restoredCheck = manager.downloadAndValidateCloudBackup("uid_test")
        assertTrue(restoredCheck.isSuccess)
        val restoredPayload = restoredCheck.getOrThrow().validatedBackup.payload
        assertEquals("VersionUno pago cliente", restoredPayload.transactions.first().description)

        // Partial chunk from failed revision #2 should have been cleaned up
        assertNull(storage.chunks[Triple("uid_test", "b_rev_00000002", 0)])
    }

    @Test
    fun corruptCloudBackupIsRejectedAndLocalRoomDataRemainsIntact() = runTest {
        val sourceStore = InMemoryRoomStore().apply { seedSampleData("EnLaNube") }
        val targetStore = InMemoryRoomStore().apply { seedSampleData("LocalSeguro") }
        val storage = FakeCloudBackupStorage()

        val sourceManager = CloudBackupManager(
            backupService = sourceStore.createBackupRepository(moshi),
            storage = storage,
            maxChunkUtf8Bytes = 300
        )
        val upload = sourceManager.uploadManualBackup("uid_test").getOrThrow()
        assertTrue(upload.chunkCount >= 2)

        val targetManager = CloudBackupManager(
            backupService = targetStore.createBackupRepository(moshi),
            storage = storage,
            maxChunkUtf8Bytes = 300
        )

        // Case 1: Tampered chunk payload (same byte length, SHA-256 mismatch)
        val key0 = Triple("uid_test", upload.backupId, 0)
        val originalChunk0 = storage.chunks[key0]!!
        storage.chunks[key0] = originalChunk0.copy(payload = originalChunk0.payload.replace("SaldoClaro", "SaldoXlaro"))

        val tamperedResult = targetManager.downloadAndValidateCloudBackup("uid_test")
        assertTrue(tamperedResult.isFailure)
        assertTrue(tamperedResult.exceptionOrNull() is CloudBackupCorruptException)
        assertEquals("LocalSeguro pago cliente", targetStore.transactions.value.first().description)

        // Case 2: Missing chunk
        storage.chunks[key0] = originalChunk0
        val key1 = Triple("uid_test", upload.backupId, 1)
        val originalChunk1 = storage.chunks.remove(key1)!!

        val missingChunkResult = targetManager.downloadAndValidateCloudBackup("uid_test")
        assertTrue(missingChunkResult.isFailure)
        assertTrue(missingChunkResult.exceptionOrNull() is CloudBackupCorruptException)
        assertEquals("LocalSeguro pago cliente", targetStore.transactions.value.first().description)

        // Case 3: Valid SHA-256, but JSON contains duplicate transaction IDs -> BackupRepository rejects it
        storage.chunks[key1] = originalChunk1
        val badJson = """
            {
              "schemaVersion": 1,
              "app": "SaldoClaro",
              "exportedAtMillis": 1730000000000,
              "settings": {
                "initialBalanceUsd": "10.00",
                "isInitialBalanceConfigured": true,
                "isManualRate": false
              },
              "transactions": [
                {"id": 7, "type": "INCOME", "description": "A", "currency": "USD", "originalAmount": "5.00", "usdEquivalent": "5.00", "dateKey": "2026-03-01", "createdAtMillis": 1, "affectsBalance": true},
                {"id": 7, "type": "INCOME", "description": "B", "currency": "USD", "originalAmount": "5.00", "usdEquivalent": "5.00", "dateKey": "2026-03-01", "createdAtMillis": 2, "affectsBalance": true}
              ],
              "loans": [],
              "fixedExpenses": []
            }
        """.trimIndent()
        val badBytes = badJson.toByteArray(Charsets.UTF_8)
        storage.manifests["uid_test"] = CloudBackupMetadata(
            backupId = "b_bad_json_0001",
            schemaVersion = 1,
            chunkCount = 1,
            totalBytes = badBytes.size.toLong(),
            sha256 = CloudBackupManager.sha256Hex(badBytes),
            transactionCount = 2,
            loanCount = 0,
            fixedExpenseCount = 0,
            confirmedAtMillis = 1735000000000L
        )
        storage.chunks[Triple("uid_test", "b_bad_json_0001", 0)] = CloudBackupChunkData(
            backupId = "b_bad_json_0001",
            index = 0,
            totalChunks = 1,
            payload = badJson
        )

        val duplicateIdResult = targetManager.downloadAndValidateCloudBackup("uid_test")
        assertTrue(duplicateIdResult.isFailure)
        assertTrue(duplicateIdResult.exceptionOrNull() is CloudBackupCorruptException)
        assertEquals("LocalSeguro pago cliente", targetStore.transactions.value.first().description)
    }

    @Test
    fun fullMultiChunkBackupAndRestoreRoundTripAndCloudDeletion() = runTest {
        val deviceA = InMemoryRoomStore().apply { seedSampleData("DispositivoA") }
        val deviceB = InMemoryRoomStore() // Fresh device
        val storage = FakeCloudBackupStorage()

        val managerA = CloudBackupManager(
            backupService = deviceA.createBackupRepository(moshi),
            storage = storage,
            maxChunkUtf8Bytes = 240
        )
        val managerB = CloudBackupManager(
            backupService = deviceB.createBackupRepository(moshi),
            storage = storage,
            maxChunkUtf8Bytes = 240
        )

        val uploaded = managerA.uploadManualBackup("uid_test").getOrThrow()
        assertEquals(3, uploaded.transactionCount)
        assertEquals(1, uploaded.loanCount)
        assertEquals(1, uploaded.fixedExpenseCount)
        assertTrue(uploaded.chunkCount >= 3)
        assertNotNull(uploaded.confirmedAtMillis)

        val downloaded = managerB.downloadAndValidateCloudBackup("uid_test").getOrThrow()
        assertEquals(uploaded.backupId, downloaded.metadata.backupId)
        assertEquals(3, downloaded.validatedBackup.transactionCount)

        val applyResult = managerB.applyCloudRestore(downloaded.validatedBackup)
        assertTrue(applyResult.isSuccess)
        assertEquals("320.50", deviceB.settings.value?.initialBalanceUsd)
        assertEquals(true, deviceB.settings.value?.isInitialBalanceConfigured)
        assertEquals(3, deviceB.transactions.value.size)
        assertEquals(1, deviceB.loans.value.size)
        assertEquals(1, deviceB.fixedExpenses.value.size)
        assertEquals("DispositivoA pago cliente", deviceB.transactions.value.first().description)

        // Delete cloud backup -> cloud empty, local Room on deviceB untouched!
        val deleteResult = managerB.deleteCloudBackup("uid_test")
        assertTrue(deleteResult.isSuccess)
        assertNull(storage.readCurrentManifest("uid_test"))
        assertTrue(storage.chunks.isEmpty())
        assertEquals(3, deviceB.transactions.value.size)
    }
}
