package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CurrencyCode
import com.example.data.local.TransactionType
import com.example.data.repository.FinanceTransaction
import com.example.ui.MainUiState
import com.example.ui.components.BankingCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SaldoFilterChip
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.AppBackground
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceWhite
import com.example.util.DateUtils

private enum class HistoryTypeFilter(val label: String) {
    ALL("Todos"),
    INCOME("Ingresos"),
    EXPENSE("Gastos"),
    LOANS("Préstamos")
}

private enum class HistoryCurrencyFilter(val label: String) {
    ALL("Todas"),
    USD("USD"),
    VES("Bs")
}

@Composable
fun HistoryScreen(
    uiState: MainUiState,
    onEditTransaction: (FinanceTransaction) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterByMonth by rememberSaveable { mutableStateOf(false) }
    var selectedMonthKey by rememberSaveable { mutableStateOf(DateUtils.currentMonthKey()) }
    var typeFilterName by rememberSaveable { mutableStateOf(HistoryTypeFilter.ALL.name) }
    var currencyFilterName by rememberSaveable { mutableStateOf(HistoryCurrencyFilter.ALL.name) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }

    val typeFilter = HistoryTypeFilter.entries.firstOrNull { it.name == typeFilterName } ?: HistoryTypeFilter.ALL
    val currencyFilter = HistoryCurrencyFilter.entries.firstOrNull { it.name == currencyFilterName }
        ?: HistoryCurrencyFilter.ALL
    val pendingDelete = remember(pendingDeleteId, uiState.transactions) {
        pendingDeleteId?.let { id -> uiState.transactions.firstOrNull { it.id == id } }
    }

    val filteredTransactions = remember(
        uiState.transactions,
        searchQuery,
        filterByMonth,
        selectedMonthKey,
        typeFilter,
        currencyFilter
    ) {
        val query = searchQuery.trim().lowercase()
        uiState.transactions.filter { tx ->
            val matchesQuery = query.isEmpty() ||
                tx.description.lowercase().contains(query) ||
                DateUtils.formatDisplayDate(tx.dateKey).contains(query)
            val matchesMonth = !filterByMonth || DateUtils.monthKeyOf(tx.dateKey) == selectedMonthKey
            val matchesType = when (typeFilter) {
                HistoryTypeFilter.ALL -> true
                HistoryTypeFilter.INCOME -> tx.type == TransactionType.INCOME
                HistoryTypeFilter.EXPENSE -> tx.type == TransactionType.EXPENSE
                HistoryTypeFilter.LOANS -> tx.type.isLoanMovement()
            }
            val matchesCurrency = when (currencyFilter) {
                HistoryCurrencyFilter.ALL -> true
                HistoryCurrencyFilter.USD -> tx.currency == CurrencyCode.USD
                HistoryCurrencyFilter.VES -> tx.currency == CurrencyCode.VES
            }
            matchesQuery && matchesMonth && matchesType && matchesCurrency
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Historial de movimientos",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar por descripción o fecha...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Buscar"
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Limpiar búsqueda"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceWhite,
                    unfocusedContainerColor = SurfaceWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            // Type & month toggle chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SaldoFilterChip(
                    selected = filterByMonth,
                    onClick = { filterByMonth = !filterByMonth },
                    label = if (filterByMonth) "Mes: ${DateUtils.formatMonthLabel(selectedMonthKey)}" else "Todos los meses",
                    modifier = Modifier.testTag("history_month_toggle")
                )
                HistoryTypeFilter.entries.forEach { option ->
                    SaldoFilterChip(
                        selected = typeFilter == option,
                        onClick = { typeFilterName = option.name },
                        label = option.label,
                        modifier = Modifier.testTag("history_type_${option.name.lowercase()}")
                    )
                }
            }

            if (filterByMonth) {
                MonthSelectorBar(
                    monthKey = selectedMonthKey,
                    onPreviousMonth = { selectedMonthKey = DateUtils.shiftMonth(selectedMonthKey, -1) },
                    onNextMonth = { selectedMonthKey = DateUtils.shiftMonth(selectedMonthKey, 1) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryCurrencyFilter.entries.forEach { option ->
                    SaldoFilterChip(
                        selected = currencyFilter == option,
                        onClick = { currencyFilterName = option.name },
                        label = option.label,
                        modifier = Modifier.testTag("history_currency_${option.name.lowercase()}")
                    )
                }
            }
        }

        if (filteredTransactions.isEmpty()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = if (uiState.transactions.isEmpty()) {
                        "Aún no hay movimientos"
                    } else {
                        "Sin resultados"
                    },
                    subtitle = if (uiState.transactions.isEmpty()) {
                        "Cuando registres ingresos, gastos o préstamos aparecerán aquí ordenados del más reciente al más antiguo."
                    } else {
                        "Prueba cambiando los filtros o el texto de búsqueda."
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "count_label") {
                    Text(
                        text = "${filteredTransactions.size} movimiento(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                items(
                    items = filteredTransactions,
                    key = { it.id }
                ) { tx ->
                    val canEdit = tx.type == TransactionType.INCOME ||
                        tx.type == TransactionType.EXPENSE ||
                        tx.type == TransactionType.LOAN_PAYMENT_RECEIVED ||
                        tx.type == TransactionType.LOAN_PAYMENT_MADE
                    BankingCard {
                        TransactionRowItem(
                            transaction = tx,
                            onEdit = if (canEdit) ({ onEditTransaction(tx) }) else null,
                            onDelete = { pendingDeleteId = tx.id },
                            showActions = true
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { tx ->
        val extraWarning = when {
            tx.fixedExpenseId != null ->
                "\n\nEste pago corresponde a un gasto fijo. Al eliminarlo, el gasto fijo volverá a quedar pendiente en ese mes."
            tx.type == TransactionType.LOAN_GIVEN || tx.type == TransactionType.LOAN_RECEIVED ->
                "\n\nAl eliminar el movimiento inicial del préstamo, también se eliminará el préstamo y sus abonos registrados."
            tx.type == TransactionType.LOAN_PAYMENT_RECEIVED || tx.type == TransactionType.LOAN_PAYMENT_MADE ->
                "\n\nAl eliminar este abono, aumentará el saldo pendiente del préstamo."
            else -> ""
        }
        ConfirmDeleteDialog(
            title = "Eliminar movimiento",
            message = "¿Seguro que deseas eliminar \"${tx.description}\"? Tu saldo se recalculará automáticamente.$extraWarning",
            onConfirm = {
                onDeleteTransaction(tx.id)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
}
