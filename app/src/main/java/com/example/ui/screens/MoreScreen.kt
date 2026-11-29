package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.FixedExpenseStatus
import com.example.domain.FinanceCalculator
import com.example.ui.MainUiState
import com.example.ui.components.BankingCard
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingBlueSoft
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.util.DateUtils
import com.example.util.MoneyFormatter

@Composable
fun MoreScreen(
    uiState: MainUiState,
    onOpenFixedExpenses: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentMonthKey = remember { DateUtils.currentMonthKey() }
    val fixedViews = remember(uiState.fixedExpenses, uiState.transactions, currentMonthKey) {
        FinanceCalculator.buildFixedExpensesForMonth(
            uiState.fixedExpenses,
            uiState.transactions,
            currentMonthKey
        )
    }
    val overdueCount = fixedViews.count { it.status == FixedExpenseStatus.OVERDUE }
    val pendingCount = fixedViews.count { it.status == FixedExpenseStatus.PENDING }

    val fixedSubtitle = when {
        uiState.fixedExpenses.isEmpty() -> "Administra pagos mensuales recurrentes"
        overdueCount > 0 -> "$overdueCount vencido(s), $pendingCount pendiente(s) este mes"
        pendingCount > 0 -> "$pendingCount pendiente(s) este mes"
        else -> "Todos pagados este mes"
    }

    val budgetSubtitle = uiState.currentMonthBudget?.let { b ->
        "Límite ${MoneyFormatter.formatUsd(b.budgetUsd)} · ${MoneyFormatter.formatNumber(b.percentUsed, 0)}% usado"
    } ?: "Define un tope mensual en dólares"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "title") {
            Text(
                text = "Más opciones",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )
        }
        item(key = "fixed_expenses") {
            MoreMenuCard(
                icon = Icons.Filled.CalendarMonth,
                title = "Gastos fijos",
                subtitle = fixedSubtitle,
                onClick = onOpenFixedExpenses,
                testTag = "more_fixed_expenses"
            )
        }
        item(key = "budget") {
            MoreMenuCard(
                icon = Icons.Filled.PieChart,
                title = "Presupuesto mensual",
                subtitle = budgetSubtitle,
                onClick = onOpenBudget,
                testTag = "more_budget"
            )
        }
        item(key = "settings") {
            MoreMenuCard(
                icon = Icons.Filled.Settings,
                title = "Ajustes y respaldo JSON",
                subtitle = "Saldo inicial, tasa de cambio y exportar o importar respaldo",
                onClick = onOpenSettings,
                testTag = "more_settings"
            )
        }
    }
}

@Composable
private fun MoreMenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    BankingCard(
        modifier = Modifier
            .testTag(testTag)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(BankingBlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = BankingBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = InkMuted
            )
        }
    }
}
