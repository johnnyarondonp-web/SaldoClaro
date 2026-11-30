package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CurrencyCode
import com.example.data.repository.FinanceTransaction
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingBlueSoft
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceWhite
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import java.math.BigDecimal

@Composable
fun IncomeFormDialog(
    existing: FinanceTransaction? = null,
    onSave: (amountUsdt: BigDecimal, description: String, dateKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    var amountInput by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.let { MoneyFormatter.toEditableString(it.originalAmount) } ?: "")
    }
    var description by rememberSaveable(existing?.id) { mutableStateOf(existing?.description ?: "") }
    var dateKey by rememberSaveable(existing?.id) { mutableStateOf(existing?.dateKey ?: DateUtils.todayKey()) }
    var errorText by rememberSaveable(existing?.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text(
                text = if (existing == null) "Agregar ingreso" else "Editar ingreso",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Regla fija: 1 USDT = 1 USD. Se suma directamente a tu saldo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorText = null
                    },
                    label = { Text("Monto en USDT") },
                    placeholder = { Text("Ej. 150,00") },
                    suffix = { Text("USDT") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("income_amount_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        errorText = null
                    },
                    label = { Text("Descripción (de quién o por qué)") },
                    placeholder = { Text("Ej. Pago de diseño web") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("income_description_input")
                )
                DatePickerField(
                    label = "Fecha",
                    dateKey = dateKey,
                    onDateSelected = {
                        dateKey = it
                        errorText = null
                    },
                    allowFutureDates = false,
                    testTag = "income_date_field"
                )
                if (errorText != null) {
                    WarningBanner(message = errorText!!, isError = true)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = MoneyFormatter.parsePositiveAmount(amountInput)
                    when {
                        amount == null -> errorText = "Ingresa un monto válido mayor que cero."
                        description.trim().isEmpty() -> errorText = "Indica de quién o por qué recibiste el pago."
                        DateUtils.isFutureDate(dateKey) -> errorText = "No se permiten fechas futuras."
                        else -> onSave(amount, description.trim(), dateKey)
                    }
                },
                modifier = Modifier.testTag("income_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun ExpenseFormDialog(
    activeRate: BigDecimal?,
    existing: FinanceTransaction? = null,
    onSave: (
        description: String,
        currency: CurrencyCode,
        originalAmount: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val todayKey = remember { DateUtils.todayKey() }
    var description by rememberSaveable(existing?.id) { mutableStateOf(existing?.description ?: "") }
    var currencyName by rememberSaveable(existing?.id) {
        mutableStateOf((existing?.currency ?: CurrencyCode.VES).name)
    }
    val currency = CurrencyCode.fromStringOrNull(currencyName) ?: CurrencyCode.VES
    var amountInput by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.let { MoneyFormatter.toEditableString(it.originalAmount) } ?: "")
    }
    var dateKey by rememberSaveable(existing?.id) { mutableStateOf(existing?.dateKey ?: todayKey) }
    var rateInput by rememberSaveable(existing?.id) {
        mutableStateOf(
            when {
                existing?.exchangeRate != null -> MoneyFormatter.toEditableString(existing.exchangeRate)
                activeRate != null -> MoneyFormatter.toEditableString(activeRate)
                else -> ""
            }
        )
    }
    var errorText by rememberSaveable(existing?.id) { mutableStateOf<String?>(null) }

    val parsedAmount = MoneyFormatter.parsePositiveAmount(amountInput)
    val parsedRate = MoneyFormatter.parsePositiveAmount(rateInput)
    val liveUsdPreview = if (currency == CurrencyCode.VES && parsedAmount != null && parsedRate != null) {
        MoneyFormatter.convertBsToUsd(parsedAmount, parsedRate)
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text(
                text = if (existing == null) "Agregar gasto" else "Editar gasto",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        errorText = null
                    },
                    label = { Text("En qué gastaste el dinero") },
                    placeholder = { Text("Ej. Mercado, transporte, farmacia") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_description_input")
                )

                ExpenseIconPreviewRow(description = description)

                Text(
                    text = "Moneda del gasto",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SaldoFilterChip(
                        selected = currency == CurrencyCode.VES,
                        onClick = {
                            currencyName = CurrencyCode.VES.name
                            if (rateInput.isBlank() && activeRate != null) {
                                rateInput = MoneyFormatter.toEditableString(activeRate)
                            }
                            errorText = null
                        },
                        label = "Bolívares (Bs)",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expense_currency_ves")
                    )
                    SaldoFilterChip(
                        selected = currency == CurrencyCode.USD,
                        onClick = {
                            currencyName = CurrencyCode.USD.name
                            errorText = null
                        },
                        label = "Dólares (USD)",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expense_currency_usd")
                    )
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorText = null
                    },
                    label = { Text(if (currency == CurrencyCode.VES) "Monto en Bs" else "Monto en USD") },
                    placeholder = { Text(if (currency == CurrencyCode.VES) "Ej. 600,00" else "Ej. 15,00") },
                    suffix = { Text(if (currency == CurrencyCode.VES) "Bs" else "USD") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )

                DatePickerField(
                    label = "Fecha",
                    dateKey = dateKey,
                    onDateSelected = {
                        dateKey = it
                        errorText = null
                    },
                    allowFutureDates = false,
                    testTag = "expense_date_field"
                )

                if (currency == CurrencyCode.VES) {
                    if (activeRate == null && rateInput.isBlank()) {
                        WarningBanner(
                            message = "Aún no hay tasa guardada. Escribe la tasa para poder guardar este gasto en bolívares."
                        )
                    }
                    if (dateKey != todayKey) {
                        WarningBanner(
                            message = "La fecha seleccionada no es hoy. Revisa y ajusta la tasa correspondiente a esa fecha."
                        )
                    }
                    OutlinedTextField(
                        value = rateInput,
                        onValueChange = {
                            rateInput = it
                            errorText = null
                        },
                        label = { Text("Tasa aplicada (Bs/USD)") },
                        placeholder = { Text("Ej. 1.087,00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_rate_input")
                    )
                    if (liveUsdPreview != null && parsedRate != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = BankingBlueSoft
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Equivalente a descontar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BankingBlue
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = MoneyFormatter.formatUsd(liveUsdPreview),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "Tasa utilizada: ${MoneyFormatter.formatRate(parsedRate)} Bs/USD",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Se descontará directamente en dólares, sin conversión a bolívares.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }

                if (errorText != null) {
                    WarningBanner(message = errorText!!, isError = true)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = MoneyFormatter.parsePositiveAmount(amountInput)
                    val rate = if (currency == CurrencyCode.VES) {
                        MoneyFormatter.parsePositiveAmount(rateInput)
                    } else {
                        null
                    }
                    when {
                        description.trim().isEmpty() ->
                            errorText = "Escribe en qué gastaste el dinero."
                        amount == null ->
                            errorText = "Ingresa un monto válido mayor que cero."
                        DateUtils.isFutureDate(dateKey) ->
                            errorText = "No se permiten fechas futuras."
                        currency == CurrencyCode.VES && rate == null ->
                            errorText = "Ingresa una tasa válida mayor que cero antes de guardar un gasto en bolívares."
                        else -> onSave(description.trim(), currency, amount, rate, dateKey)
                    }
                },
                modifier = Modifier.testTag("expense_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun EditLoanPaymentDialog(
    existing: FinanceTransaction,
    onSave: (amount: BigDecimal, rate: BigDecimal?, dateKey: String, description: String) -> Unit,
    onDismiss: () -> Unit
) {
    val todayKey = remember { DateUtils.todayKey() }
    var description by rememberSaveable(existing.id) { mutableStateOf(existing.description) }
    var amountInput by rememberSaveable(existing.id) {
        mutableStateOf(MoneyFormatter.toEditableString(existing.originalAmount))
    }
    var rateInput by rememberSaveable(existing.id) {
        mutableStateOf(existing.exchangeRate?.let { MoneyFormatter.toEditableString(it) } ?: "")
    }
    var dateKey by rememberSaveable(existing.id) { mutableStateOf(existing.dateKey) }
    var errorText by rememberSaveable(existing.id) { mutableStateOf<String?>(null) }

    val parsedAmount = MoneyFormatter.parsePositiveAmount(amountInput)
    val parsedRate = MoneyFormatter.parsePositiveAmount(rateInput)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { Text("Editar abono", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        errorText = null
                    },
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorText = null
                    },
                    label = {
                        Text(if (existing.currency == CurrencyCode.VES) "Monto en Bs" else "Monto en USD")
                    },
                    suffix = { Text(if (existing.currency == CurrencyCode.VES) "Bs" else "USD") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(
                    label = "Fecha",
                    dateKey = dateKey,
                    onDateSelected = {
                        dateKey = it
                        errorText = null
                    },
                    allowFutureDates = false,
                    testTag = "edit_loan_payment_date_field"
                )
                if (existing.currency == CurrencyCode.VES) {
                    if (dateKey != todayKey) {
                        WarningBanner("La fecha no es hoy. Verifica que la tasa corresponda a ese día.")
                    }
                    OutlinedTextField(
                        value = rateInput,
                        onValueChange = {
                            rateInput = it
                            errorText = null
                        },
                        label = { Text("Tasa aplicada (Bs/USD)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (parsedAmount != null && parsedRate != null) {
                        val usd = MoneyFormatter.convertBsToUsd(parsedAmount, parsedRate)
                        Text(
                            text = "Equivalente: ${MoneyFormatter.formatUsd(usd)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = BankingBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (errorText != null) {
                    WarningBanner(errorText!!, isError = true)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = MoneyFormatter.parsePositiveAmount(amountInput)
                    val rate = if (existing.currency == CurrencyCode.VES) {
                        MoneyFormatter.parsePositiveAmount(rateInput)
                    } else null
                    when {
                        description.trim().isEmpty() -> errorText = "La descripción es obligatoria."
                        amount == null -> errorText = "Ingresa un monto válido mayor que cero."
                        DateUtils.isFutureDate(dateKey) -> errorText = "No se permiten fechas futuras."
                        existing.currency == CurrencyCode.VES && rate == null ->
                            errorText = "Ingresa una tasa válida mayor que cero."
                        else -> onSave(amount, rate, dateKey, description.trim())
                    }
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
