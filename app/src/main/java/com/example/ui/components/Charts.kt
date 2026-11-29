package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.repository.SixMonthPoint
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingSky
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceSubtle
import com.example.util.MoneyFormatter
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun SixMonthIncomeExpenseChart(
    points: List<SixMonthPoint>,
    modifier: Modifier = Modifier
) {
    val maxVal = points.fold(BigDecimal.ZERO) { acc, p ->
        acc.max(p.incomeUsd).max(p.expenseUsd)
    }
    val hasData = maxVal > BigDecimal.ZERO

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendItem(color = IncomeGreen, label = "Ingresos (USD)")
            ChartLegendItem(color = ExpenseRed, label = "Gastos (USD)")
        }
        Spacer(modifier = Modifier.height(14.dp))

        if (!hasData) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceSubtle),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Sin ingresos ni gastos en los últimos 6 meses",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted
                )
            }
            return
        }

        // Compute normalized ratios strictly using BigDecimal before drawing
        val ratios = points.map { p ->
            val incRatio = p.incomeUsd.divide(maxVal, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
            val expRatio = p.expenseUsd.divide(maxVal, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
            incRatio to expRatio
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Máx: ${MoneyFormatter.formatUsd(maxVal)}",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted
            )
            Text(
                text = "Últimos 6 meses",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted
            )
        }
        Spacer(modifier = Modifier.height(6.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
        ) {
            val gridColor = OutlineSubtle
            val chartHeight = size.height - 8.dp.toPx()
            val topPad = 8.dp.toPx()

            // Horizontal reference lines
            for (i in 0..3) {
                val y = topPad + (chartHeight / 3f) * i
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val groupCount = ratios.size.coerceAtLeast(1)
            val groupWidth = size.width / groupCount
            val barWidth = (groupWidth * 0.28f).coerceAtMost(22.dp.toPx())
            val barGap = 4.dp.toPx()
            val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            ratios.forEachIndexed { index, (incRatio, expRatio) ->
                val centerX = groupWidth * index + groupWidth / 2f
                val incHeight = (chartHeight * incRatio).coerceAtLeast(if (incRatio > 0f) 4.dp.toPx() else 0f)
                val expHeight = (chartHeight * expRatio).coerceAtLeast(if (expRatio > 0f) 4.dp.toPx() else 0f)

                if (incHeight > 0f) {
                    drawRoundRect(
                        color = IncomeGreen,
                        topLeft = Offset(centerX - barWidth - barGap / 2f, topPad + chartHeight - incHeight),
                        size = Size(barWidth, incHeight),
                        cornerRadius = radius
                    )
                }
                if (expHeight > 0f) {
                    drawRoundRect(
                        color = ExpenseRed,
                        topLeft = Offset(centerX + barGap / 2f, topPad + chartHeight - expHeight),
                        size = Size(barWidth, expHeight),
                        cornerRadius = radius
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { point ->
                Text(
                    text = point.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun CurrencySplitChart(
    vesExpensesUsd: BigDecimal,
    usdExpensesDirect: BigDecimal,
    modifier: Modifier = Modifier
) {
    val total = vesExpensesUsd.add(usdExpensesDirect)
    if (total <= BigDecimal.ZERO) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceSubtle),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Sin gastos registrados en este mes",
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted
            )
        }
        return
    }

    val vesPercent = vesExpensesUsd
        .multiply(BigDecimal(100))
        .divide(total, 1, RoundingMode.HALF_UP)
    val usdPercent = BigDecimal(100).subtract(vesPercent)
    val vesSweep = vesExpensesUsd
        .divide(total, 6, RoundingMode.HALF_UP)
        .multiply(BigDecimal(360))
        .toFloat()
        .coerceIn(0f, 360f)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier.size(116.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(116.dp)) {
                val strokeWidth = 18.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(inset, inset)

                // Base ring (USD direct)
                drawArc(
                    color = BankingBlue,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
                // VES slice
                if (vesSweep > 0f) {
                    drawArc(
                        color = BankingSky,
                        startAngle = -90f,
                        sweepAngle = vesSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted
                )
                Text(
                    text = MoneyFormatter.formatNumber(total),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary
                )
                Text(
                    text = "USD",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CurrencyBreakdownLegendRow(
                color = BankingSky,
                label = "Pagados en Bs",
                amountText = MoneyFormatter.formatUsd(vesExpensesUsd),
                percentText = "${MoneyFormatter.formatNumber(vesPercent, 1)}%"
            )
            CurrencyBreakdownLegendRow(
                color = BankingBlue,
                label = "Pagados en USD",
                amountText = MoneyFormatter.formatUsd(usdExpensesDirect),
                percentText = "${MoneyFormatter.formatNumber(usdPercent, 1)}%"
            )
        }
    }
}

@Composable
private fun CurrencyBreakdownLegendRow(
    color: Color,
    label: String,
    amountText: String,
    percentText: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = InkPrimary
            )
        }
        Text(
            text = percentText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = InkPrimary
        )
    }
}

@Composable
fun LoansComparisonChart(
    owedToMeUsd: BigDecimal,
    iOweUsd: BigDecimal,
    modifier: Modifier = Modifier
) {
    val maxVal = owedToMeUsd.max(iOweUsd)
    if (maxVal <= BigDecimal.ZERO) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceSubtle),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Sin saldos pendientes en préstamos",
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted
            )
        }
        return
    }

    val owedRatio = owedToMeUsd.divide(maxVal, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
    val oweRatio = iOweUsd.divide(maxVal, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LoanBarRow(
            label = "Me deben",
            valueText = MoneyFormatter.formatUsd(owedToMeUsd),
            ratio = owedRatio,
            barColor = IncomeGreen
        )
        LoanBarRow(
            label = "Yo debo",
            valueText = MoneyFormatter.formatUsd(iOweUsd),
            ratio = oweRatio,
            barColor = ExpenseRed
        )
    }
}

@Composable
private fun LoanBarRow(
    label: String,
    valueText: String,
    ratio: Float,
    barColor: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = InkPrimary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val radius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
            drawRoundRect(
                color = SurfaceSubtle,
                size = size,
                cornerRadius = radius
            )
            if (ratio > 0f) {
                val fillW = (size.width * ratio).coerceAtLeast(10.dp.toPx())
                drawRoundRect(
                    color = barColor,
                    size = Size(fillW, size.height),
                    cornerRadius = radius
                )
            }
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )
    }
}
