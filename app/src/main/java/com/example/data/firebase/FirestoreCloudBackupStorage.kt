package com.example.data.firebase

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

class FirestoreCloudBackupStorage(
    private val context: Context,
    private val db: FirebaseFirestore
) : CloudBackupStorage {

    private fun currentManifestDoc(userId: String) =
        db.collection("users").document(userId)
            .collection("backups").document(CURRENT_DOC_ID)

    private fun chunkDoc(userId: String, backupId: String, index: Int) =
        db.collection("users").document(userId)
            .collection("backupRevisions").document(backupId)
            .collection("chunks").document(index.toString())

    override fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun requireOnline() {
        if (!isOnline()) {
            throw CloudBackupOfflineException()
        }
    }

    override suspend fun readCurrentManifest(userId: String): CloudBackupMetadata? {
        requireOnline()
        val path = "users/$userId/backups/$CURRENT_DOC_ID"
        return try {
            withTimeout(SERVER_TIMEOUT_MS) {
                val snapshot = currentManifestDoc(userId).get(Source.SERVER).await()
                if (!snapshot.exists()) return@withTimeout null
                val dto = snapshot.toObject(FirestoreBackupManifest::class.java) ?: return@withTimeout null
                dto.toDomain()
            }
        } catch (e: TimeoutCancellationException) {
            throw CloudBackupOfflineException("Tiempo de espera agotado al consultar el servidor de Firebase.")
        } catch (e: CloudBackupOfflineException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            throw IllegalStateException(
                friendlyFirestoreErrorMessage(e, "No se pudo consultar el respaldo en la nube."),
                e
            )
        }
    }

    override suspend fun writeChunkAndConfirm(userId: String, chunk: CloudBackupChunkData) {
        requireOnline()
        val path = "users/$userId/backupRevisions/${chunk.backupId}/chunks/${chunk.index}"
        try {
            withTimeout(SERVER_TIMEOUT_MS) {
                val docRef = chunkDoc(userId, chunk.backupId, chunk.index)
                docRef.set(FirestoreBackupChunk.toCreateMap(userId, chunk)).await()
                val confirmed = docRef.get(Source.SERVER).await()
                if (!confirmed.exists()) {
                    throw IllegalStateException("El servidor no confirmó la escritura del fragmento ${chunk.index + 1}.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            throw CloudBackupOfflineException("Se agotó el tiempo de espera al subir el respaldo al servidor.")
        } catch (e: CloudBackupOfflineException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw IllegalStateException(
                friendlyFirestoreErrorMessage(e, "Error al subir un fragmento del respaldo a Firebase."),
                e
            )
        }
    }

    override suspend fun readChunkFromServer(
        userId: String,
        backupId: String,
        index: Int
    ): CloudBackupChunkData? {
        requireOnline()
        val path = "users/$userId/backupRevisions/$backupId/chunks/$index"
        return try {
            withTimeout(SERVER_TIMEOUT_MS) {
                val snapshot = chunkDoc(userId, backupId, index).get(Source.SERVER).await()
                if (!snapshot.exists()) return@withTimeout null
                snapshot.toObject(FirestoreBackupChunk::class.java)?.toDomain()
            }
        } catch (e: TimeoutCancellationException) {
            throw CloudBackupOfflineException("Tiempo de espera agotado al descargar el respaldo del servidor.")
        } catch (e: CloudBackupOfflineException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            throw IllegalStateException(
                friendlyFirestoreErrorMessage(e, "Error al descargar un fragmento del respaldo desde Firebase."),
                e
            )
        }
    }

    override suspend fun publishCurrentManifestAndConfirm(
        userId: String,
        metadata: CloudBackupMetadata
    ): CloudBackupMetadata {
        requireOnline()
        val path = "users/$userId/backups/$CURRENT_DOC_ID"
        return try {
            withTimeout(SERVER_TIMEOUT_MS) {
                val docRef = currentManifestDoc(userId)
                docRef.set(FirestoreBackupManifest.toCreateMap(userId, metadata)).await()
                val confirmedSnap = docRef.get(Source.SERVER).await()
                val confirmedDto = confirmedSnap.toObject(FirestoreBackupManifest::class.java)
                    ?: throw IllegalStateException("No se pudo confirmar la publicación del respaldo en el servidor.")
                if (confirmedDto.backupId != metadata.backupId || confirmedDto.confirmedAt == null) {
                    throw IllegalStateException("El servidor no devolvió una confirmación válida del respaldo.")
                }
                confirmedDto.toDomain()
            }
        } catch (e: TimeoutCancellationException) {
            throw CloudBackupOfflineException("Se agotó el tiempo de espera al confirmar el respaldo en el servidor.")
        } catch (e: CloudBackupOfflineException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw IllegalStateException(
                friendlyFirestoreErrorMessage(e, "No se pudo confirmar el respaldo en Firebase."),
                e
            )
        }
    }

    override suspend fun deleteRevisionChunks(userId: String, backupId: String, chunkCount: Int) {
        if (!isOnline() || chunkCount <= 0) return
        for (idx in 0 until chunkCount) {
            val path = "users/$userId/backupRevisions/$backupId/chunks/$idx"
            try {
                withTimeout(CLEANUP_TIMEOUT_MS) {
                    chunkDoc(userId, backupId, idx).delete().await()
                }
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, path)
            }
        }
    }

    override suspend fun deleteCurrentManifestAndConfirm(userId: String) {
        requireOnline()
        val path = "users/$userId/backups/$CURRENT_DOC_ID"
        try {
            withTimeout(SERVER_TIMEOUT_MS) {
                val docRef = currentManifestDoc(userId)
                docRef.delete().await()
                val verify = docRef.get(Source.SERVER).await()
                if (verify.exists()) {
                    throw IllegalStateException("El servidor no confirmó la eliminación del respaldo.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            throw CloudBackupOfflineException("Tiempo de espera agotado al eliminar el respaldo del servidor.")
        } catch (e: CloudBackupOfflineException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw IllegalStateException(
                friendlyFirestoreErrorMessage(e, "No se pudo eliminar el respaldo de Firebase."),
                e
            )
        }
    }

    companion object {
        const val CURRENT_DOC_ID = "current"
        private const val SERVER_TIMEOUT_MS = 25_000L
        private const val CLEANUP_TIMEOUT_MS = 10_000L
    }
}
