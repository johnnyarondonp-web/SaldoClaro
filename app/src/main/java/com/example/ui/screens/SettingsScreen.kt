package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.firebase.CloudBackupMetadata
import com.example.data.repository.ValidatedBackup
import com.example.ui.CloudBackupUiState
import com.example.ui.MainUiState
import com.example.ui.components.BackupImportConfirmDialog
import com.example.ui.components.BankingCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingBlueSoft
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceSubtle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    pendingImportBackup: ValidatedBackup?,
    signedInUserId: String? = null,
    signedInUserEmail: String? = null,
    cloudBackupState: CloudBackupUiState = CloudBackupUiState(),
    onSignInWithGoogle: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onRefreshCloudBackupInfo: () -> Unit = {},
    onRequestUploadCloudBackup: () -> Unit = {},
    onConfirmUploadCloudBackup: () -> Unit = {},
    onRequestRestoreFromCloud: () -> Unit = {},
    onConfirmRestoreFromCloud: () -> Unit = {},
    onRequestDeleteCloudBackup: () -> Unit = {},
    onConfirmDeleteCloudBackup: () -> Unit = {},
    onDismissCloudDialogs: () -> Unit = {},
    onBack: () -> Unit,
    onSaveInitialBalance: (BigDecimal) -> Unit,
    onRefreshRate: () -> Unit,
    onOpenRateDialog: () -> Unit,
    onExportJson: suspend () -> String,
    onPrepareImportJson: (String) -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImport: () -> Unit,
    onPostMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var initialBalanceInput by rememberSaveable(uiState.settings.initialBalanceUsd.toPlainString()) {
        mutableStateOf(MoneyFormatter.toEditableString(uiState.settings.initialBalanceUsd))
    }
    var balanceError by rememberSaveable { mutableStateOf<String?>(null) }

    // Read-only metadata lookup when opening Settings while already signed in (never writes or modifies data)
    LaunchedEffect(signedInUserId) {
        if (signedInUserId != null && !cloudBackupState.hasCheckedCloud && !cloudBackupState.isBusy) {
            onRefreshCloudBackupInfo()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = onExportJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("No se pudo abrir el archivo de destino.")
                }
                onPostMessage("Respaldo local JSON exportado correctamente.")
            } catch (e: Exception) {
                onPostMessage("Error al exportar respaldo: ${e.message ?: "desconocido"}")
            }
        }
    }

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        TopAppBar(
            title = { Text("Ajustes") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Manual Cloud Backup in Firebase Card
            item(key = "cloud_backup") {
                BankingCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Cloud,
                                contentDescription = null,
                                tint = BankingBlue
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Respaldo manual en Firebase",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                        }
                        StatusPill(
                            text = if (signedInUserId != null) "Manual" else "Opcional",
                            textColor = if (signedInUserId != null) IncomeGreen else BankingBlue,
                            backgroundColor = if (signedInUserId != null) IncomeGreenBg else BankingBlueSoft
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tus datos principales se guardan en este dispositivo. El respaldo en Firebase es manual y nunca sube ni descarga datos automáticamente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (signedInUserId == null) {
                        Button(
                            onClick = onSignInWithGoogle,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_google_signin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Iniciar sesión con Google")
                        }
                    } else {
                        Text(
                            text = if (!signedInUserEmail.isNullOrBlank()) {
                                "Cuenta conectada: $signedInUserEmail"
                            } else {
                                "Sesión iniciada con Google"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            color = SurfaceSubtle,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val meta = cloudBackupState.cloudMetadata
                                if (meta != null) {
                                    Text(
                                        text = "Último respaldo confirmado en la nube",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkMuted
                                    )
                                    Text(
                                        text = meta.confirmedAtMillis?.let { DateUtils.formatDateTime(it) }
                                            ?: "Confirmado en el servidor",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkPrimary
                                    )
                                    Text(
                                        text = formatBackupCounts(meta),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary
                                    )
                                } else if (cloudBackupState.hasCheckedCloud) {
                                    Text(
                                        text = "Aún no tienes un respaldo guardado en la nube.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary
                                    )
                                } else {
                                    Text(
                                        text = "Estado en la nube sin consultar.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary
                                    )
                                }

                                if (cloudBackupState.statusNotice != null) {
                                    Text(
                                        text = cloudBackupState.statusNotice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarningAmber
                                    )
                                }

                                if (cloudBackupState.isBusy) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = BankingBlue
                                        )
                                        Text(
                                            text = cloudBackupState.busyLabel ?: "Procesando...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BankingBlue
                                        )
                                    }
                                } else {
                                    TextButton(
                                        onClick = onRefreshCloudBackupInfo,
                                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("settings_cloud_refresh_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Consultar estado en la nube")
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = onRequestUploadCloudBackup,
                            enabled = !cloudBackupState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_cloud_upload_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Guardar respaldo en la nube")
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = onRequestRestoreFromCloud,
                            enabled = !cloudBackupState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_cloud_restore_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restaurar desde la nube")
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = onRequestDeleteCloudBackup,
                            enabled = !cloudBackupState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_cloud_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Eliminar respaldo de la nube")
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        TextButton(
                            onClick = onSignOut,
                            enabled = !cloudBackupState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cerrar sesión de Google")
                        }
                    }
                }
            }

            // Initial Balance Card
            item(key = "initial_balance") {
                BankingCard {
                    Text(
                        text = "Saldo inicial en dólares",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Es el punto de partida de tu saldo total. Puede ser 0,00 y no cuenta como ingreso del mes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = initialBalanceInput,
                        onValueChange = {
                            initialBalanceInput = it
                            balanceError = null
                        },
                        label = { Text("Saldo inicial (USD)") },
                        suffix = { Text("USD") },
                        singleLine = true,
                        isError = balanceError != null,
                        supportingText = balanceError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_initial_balance_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val parsed = MoneyFormatter.parseNonNegativeAmount(initialBalanceInput)
                            if (parsed == null) {
                                balanceError = "Ingresa un monto válido mayor o igual a cero."
                            } else {
                                onSaveInitialBalance(parsed)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_initial_balance_save")
                    ) {
                        Text("Actualizar saldo inicial")
                    }
                }
            }

            // Exchange Rate Card
            item(key = "exchange_rate") {
                val settings = uiState.settings
                val activeRate = settings.activeRate
                BankingCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CurrencyExchange,
                                contentDescription = null,
                                tint = BankingBlue
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Tasa USDT / Bs",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                        }
                        if (activeRate != null) {
                            StatusPill(
                                text = if (settings.isUsingManualRate) "Manual" else "Automática",
                                textColor = if (settings.isUsingManualRate) WarningAmber else BankingBlue,
                                backgroundColor = if (settings.isUsingManualRate) WarningAmberBg else BankingBlueSoft
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = activeRate?.let { "${MoneyFormatter.formatRate(it)} Bs por 1 USD" }
                            ?: "Sin tasa registrada",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    settings.activeRateUpdatedAtMillis?.let { ts ->
                        Text(
                            text = "Última actualización: ${DateUtils.formatDateTime(ts)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRefreshRate,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Actualizar")
                        }
                        Button(
                            onClick = onOpenRateDialog,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Configurar")
                        }
                    }
                }
            }

            // Local JSON Backup & Restore Card
            item(key = "backup_json") {
                BankingCard {
                    Text(
                        text = "Respaldo local en archivo JSON",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tus datos se guardan localmente en este dispositivo. Exporta un archivo JSON como copia sin conexión o importa un respaldo anterior.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val fileName = "saldoclaro_respaldo_${DateUtils.todayKey()}.json"
                            exportLauncher.launch(fileName)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_export_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SaveAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar respaldo JSON")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_import_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Importar respaldo JSON")
                    }
                }
            }
        }
    }

    pendingImportBackup?.let { backup ->
        BackupImportConfirmDialog(
            backup = backup,
            isFreshInstall = false,
            onConfirm = onConfirmImport,
            onDismiss = onCancelImport
        )
    }

    cloudBackupState.pendingOverwriteConfirm?.let { existing ->
        AlertDialog(
            onDismissRequest = onDismissCloudDialogs,
            containerColor = SurfaceWhite,
            title = { Text("Reemplazar respaldo en la nube") },
            text = {
                val dateText = existing.confirmedAtMillis?.let { DateUtils.formatDateTime(it) }
                    ?: "Fecha no disponible"
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ya existe un respaldo guardado en tu cuenta de Firebase:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Fecha confirmada: $dateText\nContenido: ${formatBackupCounts(existing)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    Text(
                        text = "Si la subida falla o pierdes conexión, el respaldo anterior se mantendrá intacto.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmUploadCloudBackup,
                    modifier = Modifier.testTag("confirm_cloud_overwrite_button")
                ) {
                    Text("Reemplazar")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCloudDialogs) {
                    Text("Cancelar")
                }
            }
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Se reemplazará toda la información actual de este dispositivo con el respaldo validado de Firebase:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Fecha confirmada: $dateText\nContenido: ${formatBackupCounts(meta)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    OutlinedButton(
                        onClick = {
                            val fileName = "saldoclaro_antes_de_restaurar_${DateUtils.todayKey()}.json"
                            exportLauncher.launch(fileName)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("export_local_before_cloud_restore_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SaveAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar respaldo local primero")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmRestoreFromCloud,
                    modifier = Modifier.testTag("confirm_cloud_restore_button")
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

    cloudBackupState.pendingDeleteConfirm?.let { existing ->
        val dateText = existing.confirmedAtMillis?.let { DateUtils.formatDateTime(it) }
            ?: "Fecha no disponible"
        AlertDialog(
            onDismissRequest = onDismissCloudDialogs,
            containerColor = SurfaceWhite,
            title = { Text("Eliminar respaldo de la nube") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Se eliminará permanentemente tu respaldo guardado en Firebase:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Fecha confirmada: $dateText\nContenido: ${formatBackupCounts(existing)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    Text(
                        text = "Los datos guardados localmente en este dispositivo no se borrarán.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDeleteCloudBackup,
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                    modifier = Modifier.testTag("confirm_cloud_delete_button")
                ) {
                    Text("Eliminar de la nube")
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

internal fun formatBackupCounts(meta: CloudBackupMetadata): String =
    "${meta.transactionCount} movimientos, ${meta.loanCount} préstamos, ${meta.fixedExpenseCount} gastos fijos"
