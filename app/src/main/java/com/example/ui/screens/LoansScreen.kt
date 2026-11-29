package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CurrencyCode
import com.example.data.local.LoanDirection
import com.example.data.local.LoanStatus
import com.example.data.repository.LoanRecord
import com.example.ui.MainUiState
import com.example.ui.components.BankingCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LoansComparisonChart
import com.example.ui.components.SaldoFilterChip
import com.example.ui.components.StatusPill
import com.example.ui.components.WarningBanner
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingBlueSoft
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseRedBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NeutralBadgeBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceSubtle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import java.math.BigDecimal
import java.math.RoundingMode

private enum class LoanFilter(val label: String) {
    ALL("Todos"),
    OWED_TO_ME("Me deben"),
    I_OWE("Yo debo")
}

@Composable
fun LoansScreen(
    uiState: MainUiState,
    onAddLoan: (
        direction: LoanDirection,
        personName: String,
        description: String,
        currency: CurrencyCode,
        principalAmount: BigDecimal,
        dateKey: String,
        dueDateKey: String?,
        affectsInitialBalance: Boolean,
        exchangeRate: BigDecimal?,
        onDone: () -> Unit
    ) -> Unit,
    onAddLoanPayment: (
        loanId: Long,
        amount: BigDecimal,
        rate: BigDecimal?,
        dateKey: String,
        note: String?,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteLoan: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilterName by rememberSaveable { mutableStateOf(LoanFilter.ALL.name) }
    var showNewLoanDialog by rememberSaveable { mutableStateOf(false) }
    var loanIdForPayment by rememberSaveable { mutableStateOf<Long?>(null) }
    var loanIdToDelete by rememberSaveable { mutableStateOf<Long?>(null) }

    val selectedFilter = LoanFilter.entries.firstOrNull { it.name == selectedFilterName } ?: LoanFilter.ALL
    val loanForPayment = remember(loanIdForPayment, uiState.loans) {
        loanIdForPayment?.let { id -> uiState.loans.firstOrNull { it.id == id } }
    }
    val loanToDelete = remember(loanIdToDelete, uiState.loans) {
        loanIdToDelete?.let { id -> uiState.loans.firstOrNull { it.id == id } }
    }

    val filteredLoans = remember(uiState.loans, selectedFilter) {
        uiState.loans.filter { loan ->
            when (selectedFilter) {
                LoanFilter.ALL -> true
                LoanFilter.OWED_TO_ME -> loan.direction == LoanDirection.OWED_TO_ME
                LoanFilter.I_OWE -> loan.direction == LoanDirection.I_OWE
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "loans_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Préstamos",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Button(
                    onClick = { showNewLoanDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("loans_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nuevo")
                }
            }
        }

        // Comparison Chart Card
        item(key = "loans_chart") {
            BankingCard {
                Text(
                    text = "Resumen pendiente (en USD a tasa de hoy)",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                LoansComparisonChart(
                    owedToMeUsd = uiState.loanTotalsUsd.owedToMeUsd,
                    iOweUsd = uiState.loanTotalsUsd.iOweUsd
                )
                if (uiState.loanTotalsUsd.hasUnconvertedVes) {
                    Spacer(modifier = Modifier.height(10.dp))
                    WarningBanner(
                        message = "Hay préstamos pendientes en Bs que no se sumaron al total en USD porque no hay tasa disponible."
                    )
                }
            }
        }

        // Filter chips
        item(key = "loans_filters") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LoanFilter.entries.forEach { filter ->
                    SaldoFilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilterName = filter.name },
                        label = filter.label,
                        modifier = Modifier.testTag("loans_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (filteredLoans.isEmpty()) {
            item(key = "loans_empty") {
                EmptyStateCard(
                    icon = Icons.Filled.Handshake,
                    title = "Sin préstamos registrados",
                    subtitle = "Registra dinero que te deben o que debes, lleva control de abonos parciales y saldos pendientes sin alterar tus ingresos o gastos."
                )
            }
        } else {
            items(
                items = filteredLoans,
                key = { it.id }
            ) { loan ->
                LoanCardItem(
                    loan = loan,
                    activeRate = uiState.settings.activeRate,
                    onRegisterPayment = { loanIdForPayment = loan.id },
                    onDelete = { loanIdToDelete = loan.id }
                )
            }
        }
    }

    if (showNewLoanDialog) {
        NewLoanDialog(
            activeRate = uiState.settings.activeRate,
            onSave = { direction, person, desc, currency, amount, dateKey, dueDateKey, affectsBalance, rate ->
                onAddLoan(
                    direction, person, desc, currency, amount, dateKey, dueDateKey, affectsBalance, rate
                ) { showNewLoanDialog = false }
            },
            onDismiss = { showNewLoanDialog = false }
        )
    }

    loanForPayment?.let { loan ->
        LoanPaymentDialog(
            loan = loan,
            activeRate = uiState.settings.activeRate,
            onSave = { amount, rate, dateKey, note ->
                onAddLoanPayment(loan.id, amount, rate, dateKey, note) {
                    loanIdForPayment = null
                }
            },
            onDismiss = { loanIdForPayment = null }
        )
    }

    loanToDelete?.let { loan ->
        ConfirmDeleteDialog(
            title = "Eliminar préstamo",
            message = "¿Seguro que deseas eliminar el préstamo de ${loan.personName}? Se eliminarán también sus movimientos y abonos del historial y se recalculará el saldo.",
            onConfirm = {
                onDeleteLoan(loan.id)
                loanIdToDelete = null
            },
            onDismiss = { loanIdToDelete = null }
        )
    }
}

@Composable
private fun LoanCardItem(
    loan: LoanRecord,
    activeRate: BigDecimal?,
    onRegisterPayment: () -> Unit,
    onDelete: () -> Unit
) {
    var expandedPayments by rememberSaveable(loan.id) { mutableStateOf(false) }

    val directionLabel = if (loan.direction == LoanDirection.OWED_TO_ME) "Me deben" else "Yo debo"
    val directionColor = if (loan.direction == LoanDirection.OWED_TO_ME) IncomeGreen else ExpenseRed
    val directionBg = if (loan.direction == LoanDirection.OWED_TO_ME) IncomeGreenBg else ExpenseRedBg

    val (statusLabel, statusColor, statusBg) = when {
        loan.status == LoanStatus.PAID -> Triple("Pagado", IncomeGreen, IncomeGreenBg)
        loan.isOverdue -> Triple("Vencido", ExpenseRed, ExpenseRedBg)
        loan.status == LoanStatus.PARTIAL -> Triple("Abonado", BankingBlue, BankingBlueSoft)
        else -> Triple("Pendiente", WarningAmber, WarningAmberBg)
    }

    val formatOrig: (BigDecimal) -> String = { v ->
        if (loan.currency == CurrencyCode.VES) MoneyFormatter.formatBs(v) else MoneyFormatter.formatUsd(v)
    }

    val progress = if (loan.principalAmount > BigDecimal.ZERO) {
        loan.paidAmount.divide(loan.principalAmount, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
    } else 0f

    BankingCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(text = directionLabel, textColor = directionColor, backgroundColor = directionBg)
                    StatusPill(text = statusLabel, textColor = statusColor, backgroundColor = statusBg)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = loan.personName,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Text(
                    text = loan.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append("Fecha: ${DateUtils.formatDisplayDate(loan.dateKey)}")
                        if (loan.dueDateKey != null) {
                            append(" · Límite: ${DateUtils.formatDisplayDate(loan.dueDateKey)}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted
                )
                if (!loan.affectsInitialBalance) {
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusPill(
                        text = "Deuda previa (no afectó saldo inicial)",
                        textColor = InkSecondary,
                        backgroundColor = NeutralBadgeBg
                    )
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("loan_delete_${loan.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Eliminar préstamo",
                    tint = ExpenseRed
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = if (loan.status == LoanStatus.PAID) IncomeGreen else BankingBlue,
            trackColor = SurfaceSubtle
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Monto total", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                Text(
                    formatOrig(loan.principalAmount),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Pagado", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                Text(
                    formatOrig(loan.paidAmount),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = IncomeGreen
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Pendiente", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                Text(
                    formatOrig(loan.pendingAmount),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (loan.pendingAmount > BigDecimal.ZERO) ExpenseRed else IncomeGreen
                )
            }
        }

        if (loan.currency == CurrencyCode.VES && loan.pendingAmount > BigDecimal.ZERO) {
            Spacer(modifier = Modifier.height(8.dp))
            val todayRefUsd = if (activeRate != null && activeRate > BigDecimal.ZERO) {
                MoneyFormatter.convertBsToUsd(loan.pendingAmount, activeRate)
            } else null
            Text(
                text = if (todayRefUsd != null && activeRate != null) {
                    "Pendiente ref. hoy: ${MoneyFormatter.formatUsd(todayRefUsd)} (tasa ${MoneyFormatter.formatRate(activeRate)})"
                } else {
                    "Pendiente en Bs (sin tasa actual para referencia en USD)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = BankingBlue,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loan.pendingAmount > BigDecimal.ZERO) {
                Button(
                    onClick = onRegisterPayment,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("loan_pay_${loan.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Payments,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Registrar abono")
                }
            }
            if (loan.payments.isNotEmpty()) {
                OutlinedButton(
                    onClick = { expandedPayments = !expandedPayments },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Abonos (${loan.payments.size})")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expandedPayments) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (expandedPayments && loan.payments.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = OutlineSubtle)
            Spacer(modifier = Modifier.height(8.dp))
            loan.payments.forEach { pay ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = DateUtils.formatDisplayDate(pay.dateKey),
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary
                        )
                        if (pay.currency == CurrencyCode.VES && pay.exchangeRate != null) {
                            Text(
                                text = "Equiv. ${MoneyFormatter.formatUsd(pay.usdEquivalent)} · Tasa ${MoneyFormatter.formatRate(pay.exchangeRate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted
                            )
                        }
                    }
                    Text(
                        text = formatOrig(pay.originalAmount),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = BankingBlue
                    )
                }
            }
        }
    }
}

@Composable
private fun NewLoanDialog(
    activeRate: BigDecimal?,
    onSave: (
        direction: LoanDirection,
        personName: String,
        description: String,
        currency: CurrencyCode,
        principalAmount: BigDecimal,
        dateKey: String,
        dueDateKey: String?,
        affectsInitialBalance: Boolean,
        exchangeRate: BigDecimal?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val todayKey = remember { DateUtils.todayKey() }
    var directionName by rememberSaveable { mutableStateOf(LoanDirection.OWED_TO_ME.name) }
    val direction = LoanDirection.fromStringOrNull(directionName) ?: LoanDirection.OWED_TO_ME
    var personName by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var currencyName by rememberSaveable { mutableStateOf(CurrencyCode.USD.name) }
    val currency = CurrencyCode.fromStringOrNull(currencyName) ?: CurrencyCode.USD
    var amountInput by rememberSaveable { mutableStateOf("") }
    var dateKey by rememberSaveable { mutableStateOf(todayKey) }
    var dueDateKey by rememberSaveable { mutableStateOf<String?>(null) }
    var isPreviousDebt by rememberSaveable { mutableStateOf(false) }
    var rateInput by rememberSaveable {
        mutableStateOf(activeRate?.let { MoneyFormatter.toEditableString(it) } ?: "")
    }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }

    val affectsBalance = !isPreviousDebt
    val parsedAmount = MoneyFormatter.parsePositiveAmount(amountInput)
    val parsedRate = MoneyFormatter.parsePositiveAmount(rateInput)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { Text("Registrar préstamo", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SaldoFilterChip(
                        selected = direction == LoanDirection.OWED_TO_ME,
                        onClick = { directionName = LoanDirection.OWED_TO_ME.name },
                        label = "Me deben",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("loan_dir_owed_to_me")
                    )
                    SaldoFilterChip(
                        selected = direction == LoanDirection.I_OWE,
                        onClick = { directionName = LoanDirection.I_OWE.name },
                        label = "Yo debo",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("loan_dir_i_owe")
                    )
                }

                OutlinedTextField(
                    value = personName,
                    onValueChange = {
                        personName = it
                        errorText = null
                    },
                    label = { Text("Persona") },
                    placeholder = { Text("Ej. Carlos Pérez") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loan_person_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        errorText = null
                    },
                    label = { Text("Descripción") },
                    placeholder = { Text("Ej. Préstamo para reparación") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loan_desc_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SaldoFilterChip(
                        selected = currency == CurrencyCode.USD,
                        onClick = { currencyName = CurrencyCode.USD.name },
                        label = "Dólares (USD)",
                        modifier = Modifier.weight(1f)
                    )
                    SaldoFilterChip(
                        selected = currency == CurrencyCode.VES,
                        onClick = {
                            currencyName = CurrencyCode.VES.name
                            if (rateInput.isBlank() && activeRate != null) {
                                rateInput = MoneyFormatter.toEditableString(activeRate)
                            }
                        },
                        label = "Bolívares (Bs)",
                        modifier = Modifier.weight(1f)
                    )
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
                        .testTag("loan_amount_input")
                )

                DatePickerField(
                    label = "Fecha del préstamo",
                    dateKey = dateKey,
                    onDateSelected = { dateKey = it },
                    allowFutureDates = true,
                    testTag = "loan_date_field"
                )

                DatePickerField(
                    label = "Fecha límite (opcional)",
                    dateKey = dueDateKey,
                    onDateSelected = { dueDateKey = it },
                    allowClear = true,
                    onClear = { dueDateKey = null },
                    allowFutureDates = true,
                    testTag = "loan_due_date_field"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isPreviousDebt,
                        onCheckedChange = { isPreviousDebt = it },
                        modifier = Modifier.testTag("loan_previous_debt_checkbox")
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Deuda anterior (no afecta el saldo actual)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = InkPrimary
                        )
                        Text(
                            text = "Marca esta opción si ya está reflejada en tu saldo inicial. Los abonos posteriores sí afectarán el saldo.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted
                        )
                    }
                }

                if (currency == CurrencyCode.VES && affectsBalance) {
                    if (activeRate == null && rateInput.isBlank()) {
                        WarningBanner("Aún no hay tasa guardada. Escribe la tasa para registrar este movimiento en bolívares.")
                    }
                    if (dateKey != todayKey) {
                        WarningBanner("La fecha no es hoy. Revisa que la tasa corresponda a esa fecha.")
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
                            text = "Equivalente en saldo: ${MoneyFormatter.formatUsd(usd)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BankingBlue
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
                    val rate = if (currency == CurrencyCode.VES && affectsBalance) {
                        MoneyFormatter.parsePositiveAmount(rateInput)
                    } else null
                    when {
                        personName.trim().isEmpty() -> errorText = "Indica el nombre de la persona."
                        description.trim().isEmpty() -> errorText = "Indica una descripción."
                        amount == null -> errorText = "Ingresa un monto válido mayor que cero."
                        currency == CurrencyCode.VES && affectsBalance && rate == null ->
                            errorText = "Ingresa una tasa válida mayor que cero."
                        else -> onSave(
                            direction,
                            personName.trim(),
                            description.trim(),
                            currency,
                            amount,
                            dateKey,
                            dueDateKey,
                            affectsBalance,
                            rate
                        )
                    }
                },
                modifier = Modifier.testTag("loan_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun LoanPaymentDialog(
    loan: LoanRecord,
    activeRate: BigDecimal?,
    onSave: (amount: BigDecimal, rate: BigDecimal?, dateKey: String, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val todayKey = remember { DateUtils.todayKey() }
    var amountInput by rememberSaveable(loan.id) {
        mutableStateOf(MoneyFormatter.toEditableString(loan.pendingAmount))
    }
    var dateKey by rememberSaveable(loan.id) { mutableStateOf(todayKey) }
    var rateInput by rememberSaveable(loan.id) {
        mutableStateOf(activeRate?.let { MoneyFormatter.toEditableString(it) } ?: "")
    }
    var note by rememberSaveable(loan.id) { mutableStateOf("") }
    var errorText by rememberSaveable(loan.id) { mutableStateOf<String?>(null) }

    val parsedAmount = MoneyFormatter.parsePositiveAmount(amountInput)
    val parsedRate = MoneyFormatter.parsePositiveAmount(rateInput)
    val unit = if (loan.currency == CurrencyCode.VES) "Bs" else "USD"
    val pendingLabel = if (loan.currency == CurrencyCode.VES) {
        MoneyFormatter.formatBs(loan.pendingAmount)
    } else {
        MoneyFormatter.formatUsd(loan.pendingAmount)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text(
                text = if (loan.direction == LoanDirection.OWED_TO_ME) "Registrar abono recibido" else "Registrar abono pagado",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${loan.personName} · Pendiente: $pendingLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorText = null
                    },
                    label = { Text("Monto del abono ($unit)") },
                    suffix = { Text(unit) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loan_payment_amount_input")
                )
                DatePickerField(
                    label = "Fecha del abono",
                    dateKey = dateKey,
                    onDateSelected = {
                        dateKey = it
                        errorText = null
                    },
                    allowFutureDates = false,
                    testTag = "loan_payment_date_field"
                )
                if (loan.currency == CurrencyCode.VES) {
                    if (activeRate == null && rateInput.isBlank()) {
                        WarningBanner("Aún no hay tasa guardada. Escribe la tasa para guardar este abono en bolívares.")
                    }
                    if (dateKey != todayKey) {
                        WarningBanner("La fecha no es hoy. Verifica la tasa aplicada.")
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
                            text = "Equivalente en saldo: ${MoneyFormatter.formatUsd(usd)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BankingBlue
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Nota (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    WarningBanner(errorText!!, isError = true)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = MoneyFormatter.parsePositiveAmount(amountInput)
                    val rate = if (loan.currency == CurrencyCode.VES) {
                        MoneyFormatter.parsePositiveAmount(rateInput)
                    } else null
                    when {
                        amount == null -> errorText = "Ingresa un monto válido mayor que cero."
                        amount > loan.pendingAmount ->
                            errorText = "El abono no puede superar el monto pendiente ($pendingLabel)."
                        DateUtils.isFutureDate(dateKey) ->
                            errorText = "No se permiten fechas futuras."
                        loan.currency == CurrencyCode.VES && rate == null ->
                            errorText = "Ingresa una tasa válida mayor que cero."
                        else -> onSave(amount, rate, dateKey, note.trim().ifEmpty { null })
                    }
                },
                modifier = Modifier.testTag("loan_payment_save_button")
            ) {
                Text("Guardar abono")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
