package com.example.data.firebase

import androidx.annotation.Keep
import com.example.data.repository.ValidatedBackup
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

data class CloudBackupMetadata(
    val backupId: String,
    val schemaVersion: Int,
    val chunkCount: Int,
    val totalBytes: Long,
    val sha256: String,
    val transactionCount: Int,
    val loanCount: Int,
    val fixedExpenseCount: Int,
    val confirmedAtMillis: Long?
)

data class CloudBackupChunkData(
    val backupId: String,
    val index: Int,
    val totalChunks: Int,
    val payload: String
)

data class ValidatedCloudRestore(
    val metadata: CloudBackupMetadata,
    val validatedBackup: ValidatedBackup
)

class CloudBackupOfflineException(
    message: String = "Sin conexión a internet. Conéctate e inténtalo de nuevo."
) : IllegalStateException(message)

class CloudBackupNotFoundException(
    message: String = "No se encontró ningún respaldo guardado en la nube para esta cuenta."
) : IllegalStateException(message)

class CloudBackupCorruptException(
    message: String = "El respaldo en la nube está dañado o incompleto. No se modificaron tus datos locales."
) : IllegalStateException(message)

interface CloudBackupStorage {
    fun isOnline(): Boolean
    suspend fun readCurrentManifest(userId: String): CloudBackupMetadata?
    suspend fun writeChunkAndConfirm(userId: String, chunk: CloudBackupChunkData)
    suspend fun readChunkFromServer(userId: String, backupId: String, index: Int): CloudBackupChunkData?
    suspend fun publishCurrentManifestAndConfirm(
        userId: String,
        metadata: CloudBackupMetadata
    ): CloudBackupMetadata
    suspend fun deleteRevisionChunks(userId: String, backupId: String, chunkCount: Int)
    suspend fun deleteCurrentManifestAndConfirm(userId: String)
}

@Keep
@IgnoreExtraProperties
data class FirestoreBackupManifest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val backupId: String = "",
    val schemaVersion: Int = 1,
    val chunkCount: Int = 0,
    val totalBytes: Long = 0L,
    val sha256: String = "",
    val transactionCount: Int = 0,
    val loanCount: Int = 0,
    val fixedExpenseCount: Int = 0,
    val confirmedAt: Timestamp? = null
) {
    fun toDomain(): CloudBackupMetadata = CloudBackupMetadata(
        backupId = backupId,
        schemaVersion = schemaVersion,
        chunkCount = chunkCount,
        totalBytes = totalBytes,
        sha256 = sha256,
        transactionCount = transactionCount,
        loanCount = loanCount,
        fixedExpenseCount = fixedExpenseCount,
        confirmedAtMillis = confirmedAt?.toDate()?.time
    )

    companion object {
        fun toCreateMap(userId: String, metadata: CloudBackupMetadata): Map<String, Any> = mapOf(
            "userId" to userId,
            "backupId" to metadata.backupId,
            "schemaVersion" to metadata.schemaVersion,
            "chunkCount" to metadata.chunkCount,
            "totalBytes" to metadata.totalBytes,
            "sha256" to metadata.sha256,
            "transactionCount" to metadata.transactionCount,
            "loanCount" to metadata.loanCount,
            "fixedExpenseCount" to metadata.fixedExpenseCount,
            "confirmedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreBackupChunk(
    @DocumentId val id: String = "",
    val userId: String = "",
    val backupId: String = "",
    val index: Int = 0,
    val totalChunks: Int = 0,
    val payload: String = "",
    val createdAt: Timestamp? = null
) {
    fun toDomain(): CloudBackupChunkData = CloudBackupChunkData(
        backupId = backupId,
        index = index,
        totalChunks = totalChunks,
        payload = payload
    )

    companion object {
        fun toCreateMap(userId: String, chunk: CloudBackupChunkData): Map<String, Any> = mapOf(
            "userId" to userId,
            "backupId" to chunk.backupId,
            "index" to chunk.index,
            "totalChunks" to chunk.totalChunks,
            "payload" to chunk.payload,
            "createdAt" to FieldValue.serverTimestamp()
        )
    }
}
