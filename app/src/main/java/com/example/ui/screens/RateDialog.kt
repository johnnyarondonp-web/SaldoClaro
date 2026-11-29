package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.repository.AppSettings
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceWhite
import com.example.util.MoneyFormatter
import java.math.BigDecimal

@Composable
fun RateDialog(
    settings: AppSettings,
    onSaveManualRate: (BigDecimal) -> Unit,
    onSwitchToAuto: () -> Unit,
    onDismiss: () -> Unit
) {
    var rateInput by rememberSaveable {
        mutableStateOf(settings.activeRate?.let { MoneyFormatter.toEditableString(it) } ?: "")
    }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text("Configurar tasa USDT / Bs", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (settings.isUsingManualRate) {
                        "Actualmente estás usando una tasa manual. Puedes actualizar el valor o volver a la tasa automática de Binance P2P."
                    } else {
                        "Actualmente estás usando la tasa automática de Binance P2P (mediana). Puedes escribir una tasa manual si lo necesitas."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                OutlinedTextField(
                    value = rateInput,
                    onValueChange = {
                        rateInput = it
                        errorText = null
                    },
                    label = { Text("Tasa manual (Bs por 1 USD)") },
                    placeholder = { Text("Ej. 1.087,00") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_rate_input")
                )
                if (settings.isUsingManualRate) {
                    OutlinedButton(
                        onClick = {
                            onSwitchToAuto()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("switch_auto_rate_button")
                    ) {
                        Text("Volver a tasa automática (Binance P2P)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = MoneyFormatter.parsePositiveAmount(rateInput)
                    if (parsed == null) {
                        errorText = "Ingresa una tasa válida mayor que cero."
                    } else {
                        onSaveManualRate(parsed)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("save_manual_rate_button")
            ) {
                Text("Usar tasa manual")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
