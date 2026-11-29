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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CurrencyCode
import com.example.domain.FinanceCalculator
import com.example.ui.MainUiState
import com.example.ui.components.BankingCard
import com.example.ui.components.CurrencySplitChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SixMonthIncomeExpenseChart
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BankingNavy
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OutlineSubtle
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import java.math.BigDecimal

@Composable
fun SummaryScreen(
    uiState: MainUiState,
    modifier: Modifier = Modifier
) {
    var selectedMonthKey by rememberSaveable { mutableStateOf(DateUtils.currentMonthKey()) }

    val summary = remember(selectedMonthKey, uiState.transactions) {
        FinanceCalculator.calculateMonthlySummary(selectedMonthKey, uiState.transactions)
    }
    val sixMonthSeries = remember(selectedMonthKey, uiState.transactions) {
        FinanceCalculator.calculateSixMonthSeries(selectedMonthKey, uiState.transactions)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "title") {
            Text(
                text = "Resumen mensual",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )
        }

        item(key = "month_selector") {
            MonthSelectorBar(
                monthKey = selectedMonthKey,
                onPreviousMonth = { selectedMonthKey = DateUtils.shiftMonth(selectedMonthKey, -1) },
                onNextMonth = { selectedMonthKey = DateUtils.shiftMonth(selectedMonthKey, 1) }
            )
        }

        // Totals card
        item(key = "monthly_totals") {
            BankingCard {
                Text(
                    text = "Balance del mes (en USD)",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                SummaryAmountRow(
                    label = "Total ingresos",
                    value = MoneyFormatter.formatUsd(summary.totalIncomeUsd),
                    valueColor = IncomeGreen
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = OutlineSubtle)
                SummaryAmountRow(
                    label = "Total gastos",
                    value = MoneyFormatter.formatUsd(summary.totalExpenseUsd),
                    valueColor = ExpenseRed
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = OutlineSubtle)
                SummaryAmountRow(
                    label = "Diferencia neta",
                    value = MoneyFormatter.formatUsd(summary.differenceUsd, signed = true),
                    valueColor = if (summary.differenceUsd >= BigDecimal.ZERO) BankingNavy else ExpenseRed,
                    isBold = true
                )
            }
        }

        // Bs vs USD breakdown card
        item(key = "currency_breakdown") {
            BankingCard {
                Text(
                    text = "Desglose de gastos por moneda",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Operaciones en bolívares",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary
                            )
                            Text(
                                text = MoneyFormatter.formatBs(summary.expenseVesOriginalTotal),
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        Text(
                            text = MoneyFormatter.formatUsd(summary.expenseVesUsdEquivalent),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary
                        )
                    }
                    HorizontalDivider(color = OutlineSubtle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Operaciones en dólares",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary
                            )
                            Text(
                                text = "Pagado directamente en USD",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        Text(
                            text = MoneyFormatter.formatUsd(summary.expenseUsdDirectTotal),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary
                        )
                    }
                }
            }
        }

        // 6-month chart
        item(key = "six_month_chart") {
            BankingCard {
                Text(
                    text = "Ingresos vs. gastos (últimos 6 meses)",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                SixMonthIncomeExpenseChart(points = sixMonthSeries)
            }
        }

        // Bs vs USD chart
        item(key = "currency_chart") {
            BankingCard {
                Text(
                    text = "Gastos en Bs vs. gastos en USD (comparados en USD)",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(14.dp))
                CurrencySplitChart(
                    vesExpensesUsd = summary.expenseVesUsdEquivalent,
                    usdExpensesDirect = summary.expenseUsdDirectTotal
                )
            }
        }

        // Top expenses
        item(key = "top_expenses") {
            if (summary.topExpenses.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.BarChart,
                    title = "Sin gastos en este mes",
                    subtitle = "Los gastos más grandes de ${DateUtils.formatMonthLabel(selectedMonthKey)} aparecerán aquí."
                )
            } else {
                BankingCard {
                    Text(
                        text = "Gastos más grandes del mes",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    summary.topExpenses.forEachIndexed { index, tx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${index + 1}. ${tx.description}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = InkPrimary
                                )
                                Text(
                                    text = if (tx.currency == CurrencyCode.VES && tx.exchangeRate != null) {
                                        "${DateUtils.formatDisplayDate(tx.dateKey)} · ${MoneyFormatter.formatBs(tx.originalAmount)} (tasa ${MoneyFormatter.formatRate(tx.exchangeRate)})"
                                    } else {
                                        "${DateUtils.formatDisplayDate(tx.dateKey)} · Pagado en dólares"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkMuted
                                )
                            }
                            Text(
                                text = MoneyFormatter.formatUsd(tx.usdEquivalent),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ExpenseRed
                            )
                        }
                        if (index < summary.topExpenses.lastIndex) {
                            HorizontalDivider(color = OutlineSubtle)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryAmountRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (isBold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = InkPrimary
        )
        Text(
            text = value,
            style = if (isBold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}
