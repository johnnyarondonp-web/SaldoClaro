package com.example.data.firebase

import com.example.data.repository.BackupPayload
import com.example.data.repository.BackupService
import com.example.data.repository.ValidatedBackup
import java.security.MessageDigest
import java.util.UUID

class CloudBackupManager(
    private val backupService: BackupService,
    private val storage: CloudBackupStorage,
    private val maxChunkUtf8Bytes: Int = DEFAULT_MAX_CHUNK_UTF8_BYTES,
    private val backupIdGenerator: () -> String = {
        "b_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
    }
) {

    init {
        require(maxChunkUtf8Bytes >= 64) { "maxChunkUtf8Bytes must be at least 64" }
    }

    suspend fun fetchCloudBackupInfo(userId: String): Result<CloudBackupMetadata?> {
        return try {
            if (!storage.isOnline()) {
                return Result.failure(CloudBackupOfflineException())
            }
            Result.success(storage.readCurrentManifest(userId))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadManualBackup(userId: String): Result<CloudBackupMetadata> {
        var newBackupId: String? = null
        var uploadedChunks = 0
        return try {
            if (!storage.isOnline()) {
                return Result.failure(CloudBackupOfflineException())
            }

            // Probe server BEFORE writing anything and capture previous backup for post-commit cleanup
            val previousManifest = storage.readCurrentManifest(userId)

            val json = backupService.exportToJson()
            val validated = backupService.parseAndValidate(json).getOrElse { err ->
                return Result.failure(
                    IllegalStateException("Los datos locales no pasaron la validación antes de subir: ${err.message}", err)
                )
            }

            val fullBytes = json.toByteArray(Charsets.UTF_8)
            val totalBytes = fullBytes.size.toLong()
            val sha256 = sha256Hex(fullBytes)
            val chunks = splitUtf8Safely(json, maxChunkUtf8Bytes)

            if (chunks.isEmpty() || chunks.size > MAX_CHUNK_COUNT) {
                return Result.failure(
                    IllegalStateException("El respaldo excede el límite soportado (${chunks.size} fragmentos).")
                )
            }

            val backupId = backupIdGenerator()
            newBackupId = backupId

            // 1) Upload all chunks to an isolated revision path so the previous backup stays untouched on failure
            for ((idx, chunkPayload) in chunks.withIndex()) {
                val chunk = CloudBackupChunkData(
                    backupId = backupId,
                    index = idx,
                    totalChunks = chunks.size,
                    payload = chunkPayload
                )
                storage.writeChunkAndConfirm(userId, chunk)
                uploadedChunks = idx + 1
            }

            // 2) Atomically switch the active 'current' manifest ONLY after every chunk is confirmed on server
            val pendingMetadata = CloudBackupMetadata(
                backupId = backupId,
                schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
                chunkCount = chunks.size,
                totalBytes = totalBytes,
                sha256 = sha256,
                transactionCount = validated.transactionCount,
                loanCount = validated.loanCount,
                fixedExpenseCount = validated.fixedExpenseCount,
                confirmedAtMillis = null
            )
            val confirmedMetadata = storage.publishCurrentManifestAndConfirm(userId, pendingMetadata)

            // 3) Best-effort cleanup of the previous revision's chunks AFTER new manifest is confirmed
            if (previousManifest != null && previousManifest.backupId != backupId) {
                runCatching {
                    storage.deleteRevisionChunks(
                        userId = userId,
                        backupId = previousManifest.backupId,
                        chunkCount = previousManifest.chunkCount
                    )
                }
            }

            Result.success(confirmedMetadata)
        } catch (e: Exception) {
            // Best-effort cleanup of partially uploaded chunks from the failed attempt; NEVER touch 'current'
            val failedId = newBackupId
            if (failedId != null && uploadedChunks > 0 && storage.isOnline()) {
                runCatching {
                    storage.deleteRevisionChunks(userId, failedId, uploadedChunks)
                }
            }
            Result.failure(e)
        }
    }

    suspend fun downloadAndValidateCloudBackup(userId: String): Result<ValidatedCloudRestore> {
        return try {
            if (!storage.isOnline()) {
                return Result.failure(CloudBackupOfflineException())
            }

            val manifest = storage.readCurrentManifest(userId)
                ?: return Result.failure(CloudBackupNotFoundException())

            if (
                manifest.backupId.isBlank() ||
                manifest.schemaVersion != BackupPayload.CURRENT_SCHEMA_VERSION ||
                manifest.chunkCount !in 1..MAX_CHUNK_COUNT ||
                manifest.totalBytes <= 0L ||
                manifest.sha256.length != 64
            ) {
                return Result.failure(
                    CloudBackupCorruptException(
                        "Los metadatos del respaldo en la nube están dañados o son incompatibles. No se modificaron tus datos locales."
                    )
                )
            }

            val builder = StringBuilder()
            for (idx in 0 until manifest.chunkCount) {
                val chunk = storage.readChunkFromServer(userId, manifest.backupId, idx)
                    ?: return Result.failure(
                        CloudBackupCorruptException(
                            "Falta el fragmento ${idx + 1} de ${manifest.chunkCount} en el respaldo de la nube. No se modificaron tus datos locales."
                        )
                    )
                if (
                    chunk.backupId != manifest.backupId ||
                    chunk.index != idx ||
                    chunk.totalChunks != manifest.chunkCount
                ) {
                    return Result.failure(
                        CloudBackupCorruptException(
                            "El fragmento ${idx + 1} no coincide con el respaldo activo. No se modificaron tus datos locales."
                        )
                    )
                }
                builder.append(chunk.payload)
            }

            val fullJson = builder.toString()
            val fullBytes = fullJson.toByteArray(Charsets.UTF_8)
            if (fullBytes.size.toLong() != manifest.totalBytes) {
                return Result.failure(
                    CloudBackupCorruptException(
                        "El tamaño del respaldo descargado no coincide con el esperado. No se modificaron tus datos locales."
                    )
                )
            }
            val actualSha256 = sha256Hex(fullBytes)
            if (!actualSha256.equals(manifest.sha256, ignoreCase = true)) {
                return Result.failure(
                    CloudBackupCorruptException(
                        "El respaldo en la nube está corrupto (verificación SHA-256 fallida). No se modificaron tus datos locales."
                    )
                )
            }

            val validated = backupService.parseAndValidate(fullJson).getOrElse { err ->
                return Result.failure(
                    CloudBackupCorruptException(
                        err.message ?: "El contenido del respaldo en la nube no es válido. No se modificaron tus datos locales."
                    )
                )
            }

            Result.success(
                ValidatedCloudRestore(
                    metadata = manifest,
                    validatedBackup = validated
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun applyCloudRestore(validated: ValidatedBackup): Result<Unit> {
        return try {
            backupService.replaceAllData(validated)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackup(userId: String): Result<Unit> {
        return try {
            if (!storage.isOnline()) {
                return Result.failure(CloudBackupOfflineException())
            }
            val manifest = storage.readCurrentManifest(userId)
                ?: return Result.failure(CloudBackupNotFoundException())

            storage.deleteCurrentManifestAndConfirm(userId)
            runCatching {
                storage.deleteRevisionChunks(userId, manifest.backupId, manifest.chunkCount)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val DEFAULT_MAX_CHUNK_UTF8_BYTES = 350_000
        const val MAX_CHUNK_COUNT = 200

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val hex = StringBuilder(digest.size * 2)
            for (b in digest) {
                hex.append(String.format("%02x", b))
            }
            return hex.toString()
        }

        fun splitUtf8Safely(text: String, maxChunkBytes: Int): List<String> {
            if (text.isEmpty()) return emptyList()
            val result = mutableListOf<String>()
            var start = 0
            while (start < text.length) {
                var end = start
                var byteCount = 0
                while (end < text.length) {
                    val codePoint = Character.codePointAt(text, end)
                    val charCount = Character.charCount(codePoint)
                    val cpBytes = when {
                        codePoint <= 0x7F -> 1
                        codePoint <= 0x7FF -> 2
                        codePoint <= 0xFFFF -> 3
                        else -> 4
                    }
                    if (byteCount + cpBytes > maxChunkBytes && end > start) {
                        break
                    }
                    byteCount += cpBytes
                    end += charCount
                }
                result.add(text.substring(start, end))
                start = end
            }
            return result
        }
    }
}
