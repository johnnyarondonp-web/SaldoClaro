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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.MainUiState
import com.example.ui.components.BankingCard
import com.example.ui.components.StatusPill
import com.example.ui.components.WarningBanner
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingBlueSoft
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseRedBg
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceSubtle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.DateUtils
import com.example.util.MoneyFormatter
import java.math.BigDecimal
import java.math.RoundingMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onSaveBudget: (BigDecimal?) -> Unit,
    modifier: Modifier = Modifier
) {
    var budgetInput by rememberSaveable(uiState.settings.monthlyBudgetUsd?.toPlainString()) {
        mutableStateOf(
            uiState.settings.monthlyBudgetUsd?.let { MoneyFormatter.toEditableString(it) } ?: ""
        )
    }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }

    val budget = uiState.currentMonthBudget

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        TopAppBar(
            title = { Text("Presupuesto mensual") },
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
            item(key = "progress_card") {
                BankingCard {
                    Text(
                        text = "Estado de ${DateUtils.formatMonthLabel(uiState.currentMonthSummary.monthKey)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (budget == null) {
                        Text(
                            text = "No tienes un presupuesto mensual activo. Configura un límite en dólares abajo para llevar seguimiento visual.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                    } else {
                        val progress = budget.percentUsed
                            .divide(BigDecimal(100), 4, RoundingMode.HALF_UP)
                            .toFloat()
                            .coerceIn(0f, 1f)
                        val barColor = when {
                            budget.isExceeded -> ExpenseRed
                            budget.isWarning80 -> WarningAmber
                            else -> BankingBlue
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Gastado este mes", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                Text(
                                    MoneyFormatter.formatUsd(budget.spentUsd),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = InkPrimary
                                )
                            }
                            StatusPill(
                                text = "${MoneyFormatter.formatNumber(budget.percentUsed, 1)}%",
                                textColor = barColor,
                                backgroundColor = when {
                                    budget.isExceeded -> ExpenseRedBg
                                    budget.isWarning80 -> WarningAmberBg
                                    else -> BankingBlueSoft
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = barColor,
                            trackColor = SurfaceSubtle
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Presupuesto: ${MoneyFormatter.formatUsd(budget.budgetUsd)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Text(
                                text = if (budget.availableUsd >= BigDecimal.ZERO) {
                                    "Disponible: ${MoneyFormatter.formatUsd(budget.availableUsd)}"
                                } else {
                                    "Excedido: ${MoneyFormatter.formatUsd(budget.availableUsd.abs())}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (budget.isExceeded) ExpenseRed else InkPrimary
                            )
                        }
                        if (budget.isExceeded) {
                            Spacer(modifier = Modifier.height(12.dp))
                            WarningBanner(
                                message = "Has superado tu presupuesto mensual. Esto es solo informativo y no bloquea el registro de nuevos gastos.",
                                isError = true
                            )
                        } else if (budget.isWarning80) {
                            Spacer(modifier = Modifier.height(12.dp))
                            WarningBanner(
                                message = "Aviso: ya alcanzaste al menos el 80% de tu presupuesto mensual."
                            )
                        }
                    }
                }
            }

            item(key = "config_card") {
                BankingCard {
                    Text(
                        text = "Definir presupuesto total mensual (USD)",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Recibirás un aviso visual al llegar al 80% y otro al superarlo. Nunca impedirá registrar gastos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = budgetInput,
                        onValueChange = {
                            budgetInput = it
                            errorText = null
                        },
                        label = { Text("Presupuesto mensual en USD") },
                        placeholder = { Text("Ej. 400,00") },
                        suffix = { Text("USD") },
                        singleLine = true,
                        isError = errorText != null,
                        supportingText = errorText?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("budget_amount_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val parsed = MoneyFormatter.parsePositiveAmount(budgetInput)
                            if (parsed == null) {
                                errorText = "Ingresa un presupuesto válido mayor que cero."
                            } else {
                                onSaveBudget(parsed)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("budget_save_button")
                    ) {
                        Text("Guardar presupuesto")
                    }
                    if (uiState.settings.monthlyBudgetUsd != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onSaveBudget(null) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Desactivar presupuesto")
                        }
                    }
                }
            }
        }
    }
}
