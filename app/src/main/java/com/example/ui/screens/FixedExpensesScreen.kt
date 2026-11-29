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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CurrencyCode
import com.example.data.local.FixedExpenseStatus
import com.example.data.repository.FixedExpenseItem
import com.example.data.repository.FixedExpenseMonthView
import com.example.domain.FinanceCalculator
import com.example.ui.MainUiState
import com.example.ui.components.BankingCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SaldoFilterChip
import com.example.ui.components.StatusPill
import com.example.ui.components.WarningBanner
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseRedBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FixedExpensesScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onSaveFixedExpense: (
        id: Long?,
        name: String,
        amount: BigDecimal,
        currency: CurrencyCode,
        dueDay: Int,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteFixedExpense: (Long) -> Unit,
    onMarkPaid: (
        fixedExpenseId: Long,
        monthKey: String,
        confirmedAmount: BigDecimal,
        confirmedDateKey: String,
        confirmedRate: BigDecimal?,
        onDone: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMonthKey by rememberSaveable { mutableStateOf(DateUtils.currentMonthKey()) }
    var showFormDialog by rememberSaveable { mutableStateOf(false) }
    var editingItemId by rememberSaveable { mutableStateOf<Long?>(null) }
    var itemIdToPay by rememberSaveable { mutableStateOf<Long?>(null) }
    var itemIdToDelete by rememberSaveable { mutableStateOf<Long?>(null) }

    val monthViews = remember(uiState.fixedExpenses, uiState.transactions, selectedMonthKey) {
        FinanceCalculator.buildFixedExpensesForMonth(
            uiState.fixedExpenses,
            uiState.transactions,
            selectedMonthKey
        )
    }

    val editingItem = remember(editingItemId, uiState.fixedExpenses) {
        editingItemId?.let { id -> uiState.fixedExpenses.firstOrNull { it.id == id } }
    }
    val itemToPay = remember(itemIdToPay, monthViews) {
        itemIdToPay?.let { id -> monthViews.firstOrNull { it.item.id == id } }
    }
    val itemToDelete = remember(itemIdToDelete, uiState.fixedExpenses) {
        itemIdToDelete?.let { id -> uiState.fixedExpenses.firstOrNull { it.id == id } }
    }

    val overdueCount = monthViews.count { it.status == FixedExpenseStatus.OVERDUE }
    val pendingCount = monthViews.count { it.status == FixedExpenseStatus.PENDING }
    val paidCount = monthViews.count { it.status == FixedExpenseStatus.PAID }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        TopAppBar(
            title = { Text("Gastos fijos") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver"
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        editingItemId = null
                        showFormDialog = true
                    },
                    modifier = Modifier.testTag("fixed_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Nuevo gasto fijo",
                        tint = BankingBlue
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "month_bar") {
                MonthSelectorBar(
                    monthKey = selectedMonthKey,
                    onPreviousMonth = { selectedMonthKey = DateUtils.shiftMonth(selectedMonthKey, -1) },
                    onNextMonth = { selectedMonthKey = DateUtils.shiftMonth(selectedMonthKey, 1) }
                )
            }

            item(key = "status_summary") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = "Vencidos: $overdueCount",
                        textColor = ExpenseRed,
                        backgroundColor = ExpenseRedBg
                    )
                    StatusPill(
                        text = "Pendientes: $pendingCount",
                        textColor = WarningAmber,
                        backgroundColor = WarningAmberBg
                    )
                    StatusPill(
                        text = "Pagados: $paidCount",
                        textColor = IncomeGreen,
                        backgroundColor = IncomeGreenBg
                    )
                }
            }

            if (monthViews.isEmpty()) {
                item(key = "empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.CalendarMonth,
                        title = "Sin gastos fijos registrados",
                        subtitle = "Agrega pagos mensuales como internet, alquiler o telefonía. Nunca se descuentan solos hasta que los marques como pagados."
                    )
                }
            } else {
                items(
                    items = monthViews,
                    key = { it.item.id }
                ) { view ->
                    FixedExpenseCard(
                        view = view,
                        onMarkPaid = { itemIdToPay = view.item.id },
                        onEdit = {
                            editingItemId = view.item.id
                            showFormDialog = true
                        },
                        onDelete = { itemIdToDelete = view.item.id }
                    )
                }
            }
        }
    }

    if (showFormDialog) {
        FixedExpenseFormDialog(
            existing = editingItem,
            onSave = { name, amount, currency, dueDay ->
                onSaveFixedExpense(editingItem?.id, name, amount, currency, dueDay) {
                    showFormDialog = false
                    editingItemId = null
                }
            },
            onDismiss = {
                showFormDialog = false
                editingItemId = null
            }
        )
    }

    itemToPay?.let { view ->
        ConfirmFixedPaymentDialog(
            view = view,
            activeRate = uiState.settings.activeRate,
            onConfirm = { amount, dateKey, rate ->
                onMarkPaid(view.item.id, view.monthKey, amount, dateKey, rate) {
                    itemIdToPay = null
                }
            },
            onDismiss = { itemIdToPay = null }
        )
    }

    itemToDelete?.let { item ->
        ConfirmDeleteDialog(
            title = "Eliminar gasto fijo",
            message = "¿Eliminar \"${item.name}\" de la lista de gastos fijos? Los pagos ya registrados en meses anteriores permanecerán en el historial.",
            onConfirm = {
                onDeleteFixedExpense(item.id)
                itemIdToDelete = null
            },
            onDismiss = { itemIdToDelete = null }
        )
    }
}

@Composable
private fun FixedExpenseCard(
    view: FixedExpenseMonthView,
    onMarkPaid: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val item = view.item
    val (statusLabel, statusColor, statusBg) = when (view.status) {
        FixedExpenseStatus.OVERDUE -> Triple("Vencido", ExpenseRed, ExpenseRedBg)
        FixedExpenseStatus.PENDING -> Triple("Pendiente", WarningAmber, WarningAmberBg)
        FixedExpenseStatus.PAID -> Triple("Pagado", IncomeGreen, IncomeGreenBg)
    }
    val amountText = if (item.currency == CurrencyCode.VES) {
        MoneyFormatter.formatBs(item.amount)
    } else {
        MoneyFormatter.formatUsd(item.amount)
    }

    BankingCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusPill(text = statusLabel, textColor = statusColor, backgroundColor = statusBg)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Text(
                    text = "$amountText · Día de pago: ${item.dueDayOfMonth} (este mes: ${DateUtils.formatDisplayDate(view.resolvedDueDateKey)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Editar gasto fijo",
                        tint = BankingBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Eliminar gasto fijo",
                        tint = ExpenseRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (view.status == FixedExpenseStatus.PAID && view.paidTransaction != null) {
            val paid = view.paidTransaction
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = IncomeGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Pagado el ${DateUtils.formatDisplayDate(paid.dateKey)} (${MoneyFormatter.formatUsd(paid.usdEquivalent)})",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = IncomeGreen
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Si eliminas este gasto en el Historial, volverá a quedar pendiente.",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted
            )
        } else {
            Button(
                onClick = onMarkPaid,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fixed_mark_paid_${item.id}")
            ) {
                Text("Marcar como pagado")
            }
        }
    }
}

@Composable
private fun FixedExpenseFormDialog(
    existing: FixedExpenseItem?,
    onSave: (name: String, amount: BigDecimal, currency: CurrencyCode, dueDay: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var amountInput by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.let { MoneyFormatter.toEditableString(it.amount) } ?: "")
    }
    var currencyName by rememberSaveable(existing?.id) {
        mutableStateOf((existing?.currency ?: CurrencyCode.USD).name)
    }
    val currency = CurrencyCode.fromStringOrNull(currencyName) ?: CurrencyCode.USD
    var dueDayInput by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.dueDayOfMonth?.toString() ?: "1")
    }
    var errorText by rememberSaveable(existing?.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text(
                text = if (existing == null) "Nuevo gasto fijo" else "Editar gasto fijo",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = null
                    },
                    label = { Text("Nombre") },
                    placeholder = { Text("Ej. Internet fibra, Alquiler") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fixed_name_input")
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
                        onClick = { currencyName = CurrencyCode.VES.name },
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
                        .testTag("fixed_amount_input")
                )
                OutlinedTextField(
                    value = dueDayInput,
                    onValueChange = {
                        dueDayInput = it.filter { ch -> ch.isDigit() }.take(2)
                        errorText = null
                    },
                    label = { Text("Día de pago mensual (1 al 31)") },
                    supportingText = { Text("Si un mes tiene menos días, se usará el último día de ese mes.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fixed_day_input")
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
                    val dueDay = dueDayInput.toIntOrNull()
                    when {
                        name.trim().isEmpty() -> errorText = "Indica el nombre del gasto fijo."
                        amount == null -> errorText = "Ingresa un monto válido mayor que cero."
                        dueDay == null || dueDay !in 1..31 -> errorText = "Ingresa un día entre 1 y 31."
                        else -> onSave(name.trim(), amount, currency, dueDay)
                    }
                },
                modifier = Modifier.testTag("fixed_save_button")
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
private fun ConfirmFixedPaymentDialog(
    view: FixedExpenseMonthView,
    activeRate: BigDecimal?,
    onConfirm: (amount: BigDecimal, dateKey: String, rate: BigDecimal?) -> Unit,
    onDismiss: () -> Unit
) {
    val item = view.item
    val todayKey = remember { DateUtils.todayKey() }
    var amountInput by rememberSaveable(item.id, view.monthKey) {
        mutableStateOf(MoneyFormatter.toEditableString(item.amount))
    }
    var dateKey by rememberSaveable(item.id, view.monthKey) { mutableStateOf(todayKey) }
    var rateInput by rememberSaveable(item.id, view.monthKey) {
        mutableStateOf(activeRate?.let { MoneyFormatter.toEditableString(it) } ?: "")
    }
    var errorText by rememberSaveable(item.id, view.monthKey) { mutableStateOf<String?>(null) }

    val parsedAmount = MoneyFormatter.parsePositiveAmount(amountInput)
    val parsedRate = MoneyFormatter.parsePositiveAmount(rateInput)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { Text("Confirmar pago de ${item.name}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Corresponde a ${DateUtils.formatMonthLabel(view.monthKey)}. Al confirmar se creará el gasto en tu historial y se descontará del saldo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorText = null
                    },
                    label = { Text(if (item.currency == CurrencyCode.VES) "Monto en Bs" else "Monto en USD") },
                    suffix = { Text(if (item.currency == CurrencyCode.VES) "Bs" else "USD") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(
                    label = "Fecha de pago",
                    dateKey = dateKey,
                    onDateSelected = {
                        dateKey = it
                        errorText = null
                    },
                    allowFutureDates = false,
                    testTag = "fixed_payment_date_field"
                )
                if (item.currency == CurrencyCode.VES) {
                    if (activeRate == null && rateInput.isBlank()) {
                        WarningBanner("Aún no hay tasa guardada. Escribe la tasa para registrar este pago en bolívares.")
                    }
                    if (dateKey != todayKey) {
                        WarningBanner("La fecha no es hoy. Verifica la tasa correspondiente a esa fecha.")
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
                            text = "Equivalente a descontar: ${MoneyFormatter.formatUsd(usd)}",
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
                    val rate = if (item.currency == CurrencyCode.VES) {
                        MoneyFormatter.parsePositiveAmount(rateInput)
                    } else null
                    when {
                        amount == null -> errorText = "Ingresa un monto válido mayor que cero."
                        DateUtils.isFutureDate(dateKey) -> errorText = "No se permiten fechas futuras."
                        item.currency == CurrencyCode.VES && rate == null ->
                            errorText = "Ingresa una tasa válida mayor que cero."
                        else -> onConfirm(amount, dateKey, rate)
                    }
                },
                modifier = Modifier.testTag("fixed_confirm_pay_button")
            ) {
                Text("Confirmar pago")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
