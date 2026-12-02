package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.MainUiState
import com.example.ui.components.BankingCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TransactionRowItem
import com.example.ui.components.WarningBanner
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingBlueSoft
import com.example.ui.theme.BankingNavy
import com.example.ui.theme.BankingSky
import com.example.ui.theme.BdvCrimson
import com.example.ui.theme.BdvCrimsonBright
import com.example.ui.theme.BdvCrimsonDark
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseRedBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceSubtle
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import kotlinx.coroutines.launch
import java.math.BigDecimal

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onAddIncome: (defaultToBdv: Boolean) -> Unit,
    onAddExpense: (defaultToBdv: Boolean) -> Unit,
    onOpenP2p: (defaultSellUsdt: Boolean) -> Unit,
    onRefreshRate: () -> Unit,
    onOpenRateDialog: () -> Unit,
    onViewAllHistory: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenSummary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val recentTransactions = uiState.transactions.take(5)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Balance Card (swipeable: USD total <-> BDV Bolívares)
        item(key = "hero_balance") {
            HeroBalanceCard(
                totalBalanceUsd = uiState.totalBalanceUsd,
                balanceReferenceBs = uiState.balanceReferenceBs,
                totalBalanceBs = uiState.totalBalanceBs,
                balanceBsReferenceUsd = uiState.balanceBsReferenceUsd,
                onAddIncome = onAddIncome,
                onAddExpense = onAddExpense,
                onOpenP2p = onOpenP2p
            )
        }

        // Exchange Rate Card
        item(key = "rate_card") {
            ExchangeRateCard(
                uiState = uiState,
                onRefreshRate = onRefreshRate,
                onEditRate = onOpenRateDialog
            )
        }

        // Current Month Snapshot
        item(key = "month_snapshot") {
            MonthlySnapshotCard(
                uiState = uiState,
                onOpenSummary = onOpenSummary
            )
        }

        // Budget Card
        item(key = "budget_card") {
            BudgetSnapshotCard(
                uiState = uiState,
                onOpenBudget = onOpenBudget
            )
        }

        // Recent Transactions
        item(key = "recent_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Últimos movimientos",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                if (uiState.transactions.isNotEmpty()) {
                    TextButton(
                        onClick = onViewAllHistory,
                        modifier = Modifier.testTag("home_view_all_history")
                    ) {
                        Text("Ver todo")
                    }
                }
            }
        }

        if (recentTransactions.isEmpty()) {
            item(key = "recent_empty") {
                EmptyStateCard(
                    icon = Icons.Filled.ReceiptLong,
                    title = "Sin movimientos registrados",
                    subtitle = "Agrega tu primer ingreso en USDT o gasto en bolívares o dólares."
                )
            }
        } else {
            item(key = "recent_list") {
                BankingCard {
                    recentTransactions.forEachIndexed { index, tx ->
                        TransactionRowItem(
                            transaction = tx,
                            onEdit = onViewAllHistory,
                            showActions = false
                        )
                        if (index < recentTransactions.lastIndex) {
                            HorizontalDivider(color = OutlineSubtle)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBalanceCard(
    totalBalanceUsd: BigDecimal,
    balanceReferenceBs: BigDecimal?,
    totalBalanceBs: BigDecimal,
    balanceBsReferenceUsd: BigDecimal?,
    onAddIncome: (defaultToBdv: Boolean) -> Unit,
    onAddExpense: (defaultToBdv: Boolean) -> Unit,
    onOpenP2p: (defaultSellUsdt: Boolean) -> Unit
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()
    val isBdvPage = pagerState.currentPage == 1

    val cardStartColor by animateColorAsState(
        targetValue = if (isBdvPage) BdvCrimsonDark else BankingNavy,
        animationSpec = tween(durationMillis = 260),
        label = "hero_card_start"
    )
    val cardMidColor by animateColorAsState(
        targetValue = if (isBdvPage) BdvCrimson else BankingBlue,
        animationSpec = tween(durationMillis = 260),
        label = "hero_card_mid"
    )
    val cardEndColor by animateColorAsState(
        targetValue = if (isBdvPage) BdvCrimsonBright else BankingSky,
        animationSpec = tween(durationMillis = 260),
        label = "hero_card_end"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(cardStartColor, cardMidColor, cardEndColor)
                    )
                )
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_balance_pager")
                ) { page ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (page == 0) {
                            Text(
                                text = "Saldo total disponible",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = MoneyFormatter.formatUsd(totalBalanceUsd),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                modifier = Modifier.testTag("home_total_balance")
                            )
                            if (balanceReferenceBs != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Referencia hoy: ${MoneyFormatter.formatBs(balanceReferenceBs)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        } else {
                            Text(
                                text = "Saldo en bolívares (Cuenta BDV)",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = MoneyFormatter.formatBs(totalBalanceBs),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                modifier = Modifier.testTag("home_total_balance_bs")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (balanceBsReferenceUsd != null) {
                                    "Referencia hoy: ${MoneyFormatter.formatUsd(balanceBsReferenceUsd)} · Aparte de tu saldo USD"
                                } else {
                                    "Saldo exclusivo en bolívares (aparte de USD)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val targetPage = if (pagerState.currentPage == 0) 1 else 0
                            coroutineScope.launch { pagerState.animateScrollToPage(targetPage) }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(2) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(if (selected) 20.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) Color.White else Color.White.copy(alpha = 0.4f)
                                    )
                            )
                        }
                    }
                    Text(
                        text = if (isBdvPage) "Desliza para ver Saldo USD" else "Desliza para ver Cuenta BDV",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroIncomeButton(
                        onClick = { onAddIncome(isBdvPage) },
                        contentColor = cardStartColor,
                        modifier = Modifier.weight(1f)
                    )
                    HeroExpenseButton(
                        onClick = { onAddExpense(isBdvPage) },
                        modifier = Modifier.weight(1f)
                    )
                    HeroP2pButton(
                        onClick = { onOpenP2p(!isBdvPage) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroIncomeButton(
    onClick: () -> Unit,
    contentColor: Color = BankingNavy,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("home_add_income_button")
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Ingreso",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeroExpenseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White.copy(alpha = 0.14f),
            contentColor = Color.White
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Color.White.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("home_add_expense_button")
    ) {
        Icon(
            imageVector = Icons.Filled.Remove,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Gasto",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeroP2pButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White.copy(alpha = 0.14f),
            contentColor = Color.White
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Color.White.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("home_p2p_button")
    ) {
        Icon(
            imageVector = Icons.Filled.SwapHoriz,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "P2P",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExchangeRateCard(
    uiState: MainUiState,
    onRefreshRate: () -> Unit,
    onEditRate: () -> Unit
) {
    val settings = uiState.settings
    val sync = uiState.rateSync
    val activeRate = settings.activeRate
    val updatedAt = settings.activeRateUpdatedAtMillis

    BankingCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(BankingBlueSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CurrencyExchange,
                        contentDescription = "Tasa USDT",
                        tint = BankingBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Tasa USDT / Bs",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkSecondary
                        )
                        if (activeRate != null) {
                            StatusPill(
                                text = if (settings.isUsingManualRate) "Manual" else "Automática",
                                textColor = if (settings.isUsingManualRate) WarningAmber else BankingBlue,
                                backgroundColor = if (settings.isUsingManualRate) WarningAmberBg else BankingBlueSoft
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (activeRate != null) {
                            "${MoneyFormatter.formatRate(activeRate)} Bs"
                        } else {
                            "Sin tasa disponible"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary,
                        modifier = Modifier.testTag("home_rate_value")
                    )
                    Text(
                        text = if (updatedAt != null) {
                            "Actualizada: ${DateUtils.formatDateTime(updatedAt)}"
                        } else {
                            "Toca actualizar o escribe una tasa manual"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEditRate,
                    modifier = Modifier.testTag("home_edit_rate_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Editar tasa manual",
                        tint = BankingBlue
                    )
                }
                IconButton(
                    onClick = onRefreshRate,
                    enabled = !sync.isLoading,
                    modifier = Modifier.testTag("home_refresh_rate_button")
                ) {
                    if (sync.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = BankingBlue
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Actualizar tasa Binance P2P",
                            tint = BankingBlue
                        )
                    }
                }
            }
        }

        if (sync.isStale && !settings.isUsingManualRate) {
            Spacer(modifier = Modifier.height(10.dp))
            WarningBanner(
                message = if (activeRate != null) {
                    "No se pudo actualizar la tasa. Se está usando la última tasa guardada y puede no estar actualizada."
                } else {
                    "No se pudo obtener la tasa de Binance P2P. Escribe una tasa manual para registrar gastos en bolívares."
                }
            )
        }
    }
}

@Composable
private fun MonthlySnapshotCard(
    uiState: MainUiState,
    onOpenSummary: () -> Unit
) {
    val summary = uiState.currentMonthSummary
    BankingCard(
        modifier = Modifier.clickable { onOpenSummary() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.TrendingUp,
                    contentDescription = null,
                    tint = BankingBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Resumen de ${DateUtils.formatMonthLabel(summary.monthKey)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
            }
            Text(
                text = "Detalles",
                style = MaterialTheme.typography.labelMedium,
                color = BankingBlue
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricMiniTile(
                label = "Ingresos",
                value = MoneyFormatter.formatUsd(summary.totalIncomeUsd),
                valueColor = IncomeGreen,
                modifier = Modifier.weight(1f)
            )
            MetricMiniTile(
                label = "Gastos",
                value = MoneyFormatter.formatUsd(summary.totalExpenseUsd),
                valueColor = ExpenseRed,
                modifier = Modifier.weight(1f)
            )
            MetricMiniTile(
                label = "Diferencia",
                value = MoneyFormatter.formatUsd(summary.differenceUsd, signed = true),
                valueColor = if (summary.differenceUsd >= BigDecimal.ZERO) BankingNavy else ExpenseRed,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricMiniTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = SurfaceSubtle
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BudgetSnapshotCard(
    uiState: MainUiState,
    onOpenBudget: () -> Unit
) {
    val budget = uiState.currentMonthBudget
    BankingCard(
        modifier = Modifier.clickable { onOpenBudget() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Presupuesto del mes",
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary
            )
            Text(
                text = if (budget == null) "Configurar" else "Ajustar",
                style = MaterialTheme.typography.labelMedium,
                color = BankingBlue
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (budget == null) {
            Text(
                text = "Aún no has definido un presupuesto mensual en dólares.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        } else {
            val progressFraction = budget.percentUsed
                .divide(BigDecimal(100), 4, java.math.RoundingMode.HALF_UP)
                .toFloat()
                .coerceIn(0f, 1f)
            val barColor = when {
                budget.isExceeded -> ExpenseRed
                budget.isWarning80 -> WarningAmber
                else -> BankingBlue
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Gastado: ${MoneyFormatter.formatUsd(budget.spentUsd)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Text(
                    text = "Límite: ${MoneyFormatter.formatUsd(budget.budgetUsd)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = barColor,
                trackColor = SurfaceSubtle
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (budget.availableUsd >= BigDecimal.ZERO) {
                        "Disponible: ${MoneyFormatter.formatUsd(budget.availableUsd)}"
                    } else {
                        "Excedido en: ${MoneyFormatter.formatUsd(budget.availableUsd.abs())}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (budget.isExceeded) ExpenseRed else InkPrimary
                )
                StatusPill(
                    text = "${MoneyFormatter.formatNumber(budget.percentUsed, 0)}%",
                    textColor = barColor,
                    backgroundColor = when {
                        budget.isExceeded -> ExpenseRedBg
                        budget.isWarning80 -> WarningAmberBg
                        else -> BankingBlueSoft
                    }
                )
            }
            if (budget.isExceeded) {
                Spacer(modifier = Modifier.height(10.dp))
                WarningBanner(
                    message = "Superaste tu presupuesto mensual. Puedes seguir registrando gastos sin restricciones.",
                    isError = true
                )
            } else if (budget.isWarning80) {
                Spacer(modifier = Modifier.height(10.dp))
                WarningBanner(
                    message = "Alcanzaste el 80% de tu presupuesto mensual."
                )
            }
        }
    }
}
