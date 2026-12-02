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
import com.example.domain.FinanceCalculator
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
    initialCurrency: CurrencyCode = CurrencyCode.USD,
    onSave: (amount: BigDecimal, description: String, dateKey: String, currency: CurrencyCode) -> Unit,
    onDismiss: () -> Unit
) {
    var currencyName by rememberSaveable(existing?.id, initialCurrency.name) {
        mutableStateOf((existing?.currency ?: initialCurrency).name)
    }
    val currency = CurrencyCode.fromStringOrNull(currencyName) ?: CurrencyCode.USD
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
                    text = "Moneda del ingreso",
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
                            errorText = null
                        },
                        label = "Bolívares",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("income_currency_ves")
                    )
                    SaldoFilterChip(
                        selected = currency == CurrencyCode.USD,
                        onClick = {
                            currencyName = CurrencyCode.USD.name
                            errorText = null
                        },
                        label = "Dólares",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("income_currency_usd")
                    )
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorText = null
                    },
                    label = { Text(if (currency == CurrencyCode.USD) "Monto en USD" else "Monto en Bs") },
                    suffix = { Text(if (currency == CurrencyCode.USD) "USD" else "Bs") },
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
                        else -> onSave(amount, description.trim(), dateKey, currency)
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
    initialCurrency: CurrencyCode = CurrencyCode.VES,
    onSave: (
        description: String,
        currency: CurrencyCode,
        originalAmount: BigDecimal,
        exchangeRate: BigDecimal?,
        dateKey: String,
        deductFromVesBalance: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val todayKey = remember { DateUtils.todayKey() }
    var description by rememberSaveable(existing?.id) { mutableStateOf(existing?.description ?: "") }
    var currencyName by rememberSaveable(existing?.id, initialCurrency.name) {
        mutableStateOf((existing?.currency ?: initialCurrency).name)
    }
    val currency = CurrencyCode.fromStringOrNull(currencyName) ?: CurrencyCode.VES

    // Preserves legacy USD-converted Bs expenses only when editing an older record that deducted from USD
    val isLegacyUsdConvertedVes = existing != null &&
        existing.currency == CurrencyCode.VES &&
        existing.affectsBalance &&
        currency == CurrencyCode.VES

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
    var isPagoMovil by rememberSaveable(existing?.id) { mutableStateOf(false) }
    var errorText by rememberSaveable(existing?.id) { mutableStateOf<String?>(null) }

    val parsedAmount = MoneyFormatter.parsePositiveAmount(amountInput)
    val parsedRate = MoneyFormatter.parsePositiveAmount(rateInput)
    val isBdvVesExpense = currency == CurrencyCode.VES && !isLegacyUsdConvertedVes
    val pagoMovilCommission = if (isBdvVesExpense && isPagoMovil && parsedAmount != null) {
        FinanceCalculator.calculatePagoMovilCommission(parsedAmount)
    } else {
        null
    }
    val pagoMovilTotalBs = if (parsedAmount != null && pagoMovilCommission != null) {
        parsedAmount.add(pagoMovilCommission)
    } else {
        null
    }
    val liveUsdPreview = if (isLegacyUsdConvertedVes && parsedAmount != null && parsedRate != null) {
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
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_description_input")
                )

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
                            errorText = null
                        },
                        label = "Bolívares",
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
                        label = "Dólares",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expense_currency_usd")
                    )
                }

                if (isBdvVesExpense) {
                    Text(
                        text = "Método de pago",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SaldoFilterChip(
                            selected = !isPagoMovil,
                            onClick = {
                                isPagoMovil = false
                                errorText = null
                            },
                            label = "Débito",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("expense_payment_debito")
                        )
                        SaldoFilterChip(
                            selected = isPagoMovil,
                            onClick = {
                                isPagoMovil = true
                                errorText = null
                            },
                            label = "Pago móvil",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("expense_payment_pago_movil")
                        )
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorText = null
                    },
                    label = { Text(if (currency == CurrencyCode.VES) "Monto en Bs" else "Monto en USD") },
                    suffix = { Text(if (currency == CurrencyCode.VES) "Bs" else "USD") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )

                if (isBdvVesExpense && isPagoMovil && parsedAmount != null && pagoMovilCommission != null && pagoMovilTotalBs != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = BankingBlueSoft
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Comisión Pago móvil (0,30% · mín. 14,00 Bs)",
                                style = MaterialTheme.typography.labelSmall,
                                color = BankingBlue
                            )
                            Text(
                                text = "Monto base: ${MoneyFormatter.formatBs(parsedAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Text(
                                text = "Comisión: +${MoneyFormatter.formatBs(pagoMovilCommission)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Total a descontar: ${MoneyFormatter.formatBs(pagoMovilTotalBs)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary
                            )
                        }
                    }
                }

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

                if (isLegacyUsdConvertedVes) {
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
                    val deductFromVesBalance = currency == CurrencyCode.VES && !isLegacyUsdConvertedVes
                    val rate = if (isLegacyUsdConvertedVes) {
                        MoneyFormatter.parsePositiveAmount(rateInput)
                    } else {
                        null
                    }
                    val finalAmount = if (amount != null && deductFromVesBalance && isPagoMovil) {
                        amount.add(FinanceCalculator.calculatePagoMovilCommission(amount))
                    } else {
                        amount
                    }
                    when {
                        description.trim().isEmpty() ->
                            errorText = "Escribe en qué gastaste el dinero."
                        finalAmount == null ->
                            errorText = "Ingresa un monto válido mayor que cero."
                        DateUtils.isFutureDate(dateKey) ->
                            errorText = "No se permiten fechas futuras."
                        isLegacyUsdConvertedVes && rate == null ->
                            errorText = "Ingresa una tasa válida mayor que cero."
                        else -> onSave(
                            description.trim(),
                            currency,
                            finalAmount,
                            rate,
                            dateKey,
                            deductFromVesBalance
                        )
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
fun P2pTransferDialog(
    activeRate: BigDecimal?,
    initialSellUsdt: Boolean = true,
    onSave: (isSellingUsdt: Boolean, inputAmount: BigDecimal, rate: BigDecimal, dateKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    val todayKey = remember { DateUtils.todayKey() }
    var isSellingUsdt by rememberSaveable(initialSellUsdt) { mutableStateOf(initialSellUsdt) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var rateInput by rememberSaveable(activeRate?.toPlainString()) {
        mutableStateOf(activeRate?.let { MoneyFormatter.toEditableString(it) } ?: "")
    }
    var dateKey by rememberSaveable { mutableStateOf(todayKey) }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }

    val parsedAmount = MoneyFormatter.parsePositiveAmount(amountInput)
    val parsedRate = MoneyFormatter.parsePositiveAmount(rateInput)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text(
                text = "Cambio P2P",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Tipo de operación",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SaldoFilterChip(
                        selected = isSellingUsdt,
                        onClick = {
                            isSellingUsdt = true
                            errorText = null
                        },
                        label = "Vender USDT",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("p2p_mode_sell")
                    )
                    SaldoFilterChip(
                        selected = !isSellingUsdt,
                        onClick = {
                            isSellingUsdt = false
                            errorText = null
                        },
                        label = "Comprar USDT",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("p2p_mode_buy")
                    )
                }

                Text(
                    text = if (isSellingUsdt) {
                        "Pasa USDT de tu Saldo USD a bolívares en tu Cuenta BDV."
                    } else {
                        "Pasa bolívares de tu Cuenta BDV a USDT en tu Saldo USD."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorText = null
                    },
                    label = {
                        Text(if (isSellingUsdt) "Cantidad de USDT vendidos" else "Monto en Bs")
                    },
                    suffix = { Text(if (isSellingUsdt) "USDT" else "Bs") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("p2p_amount_input")
                )

                OutlinedTextField(
                    value = rateInput,
                    onValueChange = {
                        rateInput = it
                        errorText = null
                    },
                    label = { Text("Tasa P2P (Bs/USD)") },
                    suffix = { Text("Bs") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("p2p_rate_input")
                )

                DatePickerField(
                    label = "Fecha",
                    dateKey = dateKey,
                    onDateSelected = {
                        dateKey = it
                        errorText = null
                    },
                    allowFutureDates = false,
                    testTag = "p2p_date_field"
                )

                if (parsedAmount != null && parsedRate != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = BankingBlueSoft
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (isSellingUsdt) {
                                val convertedBs = MoneyFormatter.convertUsdToBs(parsedAmount, parsedRate)
                                Text(
                                    text = "Recibirás en Cuenta BDV",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BankingBlue
                                )
                                Text(
                                    text = "+${MoneyFormatter.formatBs(convertedBs)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "Se descontarán ${MoneyFormatter.formatUsdt(parsedAmount)} de tu Saldo USD",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            } else {
                                val convertedUsd = MoneyFormatter.convertBsToUsd(parsedAmount, parsedRate)
                                Text(
                                    text = "Recibirás en Saldo USD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BankingBlue
                                )
                                Text(
                                    text = "+${MoneyFormatter.formatUsdt(convertedUsd)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "Se descontarán ${MoneyFormatter.formatBs(parsedAmount)} de tu Cuenta BDV",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }
                    }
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
                    val rate = MoneyFormatter.parsePositiveAmount(rateInput)
                    when {
                        amount == null -> errorText = "Ingresa un monto válido mayor que cero."
                        rate == null -> errorText = "Ingresa una tasa válida mayor que cero."
                        DateUtils.isFutureDate(dateKey) -> errorText = "No se permiten fechas futuras."
                        else -> onSave(isSellingUsdt, amount, rate, dateKey)
                    }
                },
                modifier = Modifier.testTag("p2p_save_button")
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
