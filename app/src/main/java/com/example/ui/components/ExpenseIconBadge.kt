package com.example.ui.components

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Icecream
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.ExpenseCategory
import com.example.domain.ExpenseIconClassifier
import com.example.domain.ExpenseIconMatch
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingBlueSoft
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseRedBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LoanPurple
import com.example.ui.theme.LoanPurpleBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceSubtle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

private data class CategoryVisual(
    val icon: ImageVector,
    val tint: Color,
    val background: Color
)

private fun ExpenseCategory.toVisual(): CategoryVisual = when (this) {
    ExpenseCategory.HAMBURGUESA -> CategoryVisual(Icons.Filled.LunchDining, WarningAmber, WarningAmberBg)
    ExpenseCategory.PIZZA -> CategoryVisual(Icons.Filled.LocalPizza, ExpenseRed, ExpenseRedBg)
    ExpenseCategory.COMIDA -> CategoryVisual(Icons.Filled.Restaurant, WarningAmber, WarningAmberBg)
    ExpenseCategory.HELADO -> CategoryVisual(Icons.Filled.Icecream, LoanPurple, LoanPurpleBg)
    ExpenseCategory.CAFE -> CategoryVisual(Icons.Filled.LocalCafe, WarningAmber, WarningAmberBg)
    ExpenseCategory.PANADERIA -> CategoryVisual(Icons.Filled.BakeryDining, WarningAmber, WarningAmberBg)
    ExpenseCategory.MERCADO -> CategoryVisual(Icons.Filled.ShoppingCart, IncomeGreen, IncomeGreenBg)
    ExpenseCategory.FARMACIA -> CategoryVisual(Icons.Filled.LocalPharmacy, ExpenseRed, ExpenseRedBg)
    ExpenseCategory.ROPA -> CategoryVisual(Icons.Filled.Checkroom, LoanPurple, LoanPurpleBg)
    ExpenseCategory.GASOLINA -> CategoryVisual(Icons.Filled.LocalGasStation, WarningAmber, WarningAmberBg)
    ExpenseCategory.TAXI -> CategoryVisual(Icons.Filled.LocalTaxi, BankingBlue, BankingBlueSoft)
    ExpenseCategory.AUTOBUS -> CategoryVisual(Icons.Filled.DirectionsBus, BankingBlue, BankingBlueSoft)
    ExpenseCategory.TELEFONO -> CategoryVisual(Icons.Filled.PhoneAndroid, BankingBlue, BankingBlueSoft)
    ExpenseCategory.INTERNET -> CategoryVisual(Icons.Filled.Wifi, BankingBlue, BankingBlueSoft)
    ExpenseCategory.ELECTRICIDAD -> CategoryVisual(Icons.Filled.Bolt, WarningAmber, WarningAmberBg)
    ExpenseCategory.AGUA -> CategoryVisual(Icons.Filled.WaterDrop, BankingBlue, BankingBlueSoft)
    ExpenseCategory.VIVIENDA -> CategoryVisual(Icons.Filled.Home, LoanPurple, LoanPurpleBg)
    ExpenseCategory.SALUD -> CategoryVisual(Icons.Filled.MedicalServices, ExpenseRed, ExpenseRedBg)
    ExpenseCategory.ESTUDIOS -> CategoryVisual(Icons.Filled.School, BankingBlue, BankingBlueSoft)
    ExpenseCategory.GIMNASIO -> CategoryVisual(Icons.Filled.FitnessCenter, IncomeGreen, IncomeGreenBg)
}

@SuppressLint("DiscouragedApi")
@Composable
fun ExpenseIconBadge(
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val match = remember(description) { ExpenseIconClassifier.classify(description) }
    val context = LocalContext.current

    when (match) {
        is ExpenseIconMatch.Brand -> {
            val logoResId = remember(match.entry.logoResName) {
                context.resources.getIdentifier(
                    match.entry.logoResName,
                    "drawable",
                    context.packageName
                )
            }
            if (logoResId != 0) {
                Box(
                    modifier = modifier
                        .size(size)
                        .clip(CircleShape)
                        .background(SurfaceWhite)
                        .border(1.dp, OutlineSubtle, CircleShape)
                        .padding(5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = logoResId),
                        contentDescription = match.entry.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                val visual = match.entry.fallbackCategory.toVisual()
                CategoryIconCircle(
                    visual = visual,
                    contentDescription = "${match.entry.displayName} (${match.entry.fallbackCategory.label})",
                    size = size,
                    modifier = modifier
                )
            }
        }
        is ExpenseIconMatch.Category -> {
            val visual = match.category.toVisual()
            CategoryIconCircle(
                visual = visual,
                contentDescription = match.category.label,
                size = size,
                modifier = modifier
            )
        }
        ExpenseIconMatch.Generic -> {
            CategoryIconCircle(
                visual = CategoryVisual(
                    icon = Icons.Filled.ReceiptLong,
                    tint = ExpenseRed,
                    background = ExpenseRedBg
                ),
                contentDescription = "Gasto",
                size = size,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun CategoryIconCircle(
    visual: CategoryVisual,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(visual.background),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = visual.icon,
            contentDescription = contentDescription,
            tint = visual.tint,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

@Composable
fun ExpenseIconPreviewRow(
    description: String,
    modifier: Modifier = Modifier
) {
    val match = remember(description) { ExpenseIconClassifier.classify(description) }
    val label = when (match) {
        is ExpenseIconMatch.Brand -> "${match.entry.displayName} (${match.entry.fallbackCategory.label})"
        is ExpenseIconMatch.Category -> match.category.label
        ExpenseIconMatch.Generic -> "Gasto general"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("expense_icon_preview"),
        shape = RoundedCornerShape(12.dp),
        color = SurfaceSubtle
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpenseIconBadge(description = description, size = 38.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Vista previa del icono",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkPrimary
                )
                if (description.isBlank()) {
                    Text(
                        text = "Cambia automáticamente según lo que escribas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }
        }
    }
}
