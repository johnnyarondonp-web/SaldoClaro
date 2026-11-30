package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.repository.ValidatedBackup
import com.example.ui.CloudBackupUiState
import com.example.ui.components.BackupImportConfirmDialog
import com.example.ui.components.BankingCard
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingBlueSoft
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceWhite
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal

@Composable
fun InitialBalanceScreen(
    snackbarHostState: SnackbarHostState,
    pendingImportBackup: ValidatedBackup?,
    signedInUserEmail: String? = null,
    cloudBackupState: CloudBackupUiState = CloudBackupUiState(),
    onRestoreFromCloudClick: () -> Unit = {},
    onConfirmCloudRestore: () -> Unit = {},
    onDismissCloudDialogs: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onSaveInitialBalance: (BigDecimal) -> Unit,
    onPrepareImportJson: (String) -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImport: () -> Unit,
    onPostMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var balanceText by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: throw IllegalStateException("No se pudo leer el archivo seleccionado.")
                }
                onPrepareImportJson(json)
            } catch (e: Exception) {
                onPostMessage("Error al leer el archivo: ${e.message ?: "desconocido"}")
            }
        }
    }

    Scaffold(
        containerColor = AppBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppBackground)
                .padding(innerPadding)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            BankingCard(
                modifier = Modifier.widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(BankingBlueSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = "Saldo inicial",
                            tint = BankingBlue,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Text(
                        text = "Bienvenido a SaldoClaro",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Indica tu saldo inicial en dólares (USD / USDT) para comenzar. La app funciona sin internet y sin cuenta; podrás editar este saldo luego en Ajustes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = {
                            balanceText = it
                            errorMessage = null
                        },
                        label = { Text("Saldo inicial en USD") },
                        placeholder = { Text("Ej. 0,00 o 250,00") },
                        suffix = { Text("USD") },
                        singleLine = true,
                        isError = errorMessage != null,
                        supportingText = errorMessage?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("initial_balance_input")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            val parsed = MoneyFormatter.parseNonNegativeAmount(balanceText)
                            if (parsed == null) {
                                errorMessage = "Ingresa un monto válido (puede ser 0,00 o mayor)."
                            } else {
                                onSaveInitialBalance(parsed)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("initial_balance_save_button")
                    ) {
                        Text("Comenzar", style = MaterialTheme.typography.labelLarge)
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = OutlineSubtle
                    )

                    Text(
                        text = "¿Ya tienes un respaldo de SaldoClaro?",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        textAlign = TextAlign.Center
                    )

                    OutlinedButton(
                        onClick = onRestoreFromCloudClick,
                        enabled = !cloudBackupState.isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("initial_cloud_restore_button")
                    ) {
                        if (cloudBackupState.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = BankingBlue
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(cloudBackupState.busyLabel ?: "Consultando nube...")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restaurar desde la nube", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        enabled = !cloudBackupState.isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("initial_import_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Importar respaldo JSON", style = MaterialTheme.typography.labelLarge)
                    }

                    if (!signedInUserEmail.isNullOrBlank()) {
                        Text(
                            text = "Cuenta de respaldo: $signedInUserEmail",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                            textAlign = TextAlign.Center
                        )
                        TextButton(
                            onClick = onSignOut,
                            enabled = !cloudBackupState.isBusy,
                            modifier = Modifier.testTag("initial_sign_out_button")
                        ) {
                            Text("Cerrar sesión de Google")
                        }
                    }
                }
            }
        }
    }

    pendingImportBackup?.let { backup ->
        BackupImportConfirmDialog(
            backup = backup,
            isFreshInstall = true,
            onConfirm = onConfirmImport,
            onDismiss = onCancelImport
        )
    }

    cloudBackupState.pendingRestoreConfirm?.let { pendingRestore ->
        val meta = pendingRestore.metadata
        val dateText = meta.confirmedAtMillis?.let { DateUtils.formatDateTime(it) }
            ?: "Fecha no disponible"
        AlertDialog(
            onDismissRequest = onDismissCloudDialogs,
            containerColor = SurfaceWhite,
            title = { Text("Restaurar desde la nube") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Se restaurará en este dispositivo el respaldo validado de tu cuenta de Firebase:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Fecha confirmada: $dateText\nContenido: ${formatBackupCounts(meta)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmCloudRestore,
                    modifier = Modifier.testTag("initial_confirm_cloud_restore_button")
                ) {
                    Text("Restaurar ahora")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCloudDialogs) {
                    Text("Cancelar")
                }
            }
        )
    }
}
