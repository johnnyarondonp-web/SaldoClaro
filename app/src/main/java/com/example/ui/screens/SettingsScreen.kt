package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.repository.ValidatedBackup
import com.example.ui.MainUiState
import com.example.ui.components.BankingCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingBlueSoft
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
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

    var initialBalanceInput by remember(uiState.settings.initialBalanceUsd) {
        mutableStateOf(MoneyFormatter.toEditableString(uiState.settings.initialBalanceUsd))
    }
    var balanceError by remember { mutableStateOf<String?>(null) }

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
                onPostMessage("Respaldo exportado correctamente.")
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

            // Backup & Restore JSON Card
            item(key = "backup_json") {
                BankingCard {
                    Text(
                        text = "Respaldo completo en JSON",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Todos tus datos se guardan localmente en este dispositivo. Exporta un archivo JSON para respaldarlos o importa uno existente.",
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
                            imageVector = Icons.Filled.CloudUpload,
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
        AlertDialog(
            onDismissRequest = onCancelImport,
            containerColor = SurfaceWhite,
            title = { Text("Confirmar restauración", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "El respaldo es válido y contiene:\n" +
                        "- ${backup.transactionCount} movimiento(s)\n" +
                        "- ${backup.loanCount} préstamo(s)\n" +
                        "- ${backup.fixedExpenseCount} gasto(s) fijo(s)\n\n" +
                        "Al continuar se reemplazarán todos los datos actuales en este dispositivo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmImport,
                    colors = ButtonDefaults.textButtonColors(contentColor = ExpenseRed),
                    modifier = Modifier.testTag("confirm_import_backup_button")
                ) {
                    Text("Reemplazar datos", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelImport) { Text("Cancelar") }
            }
        )
    }
}
