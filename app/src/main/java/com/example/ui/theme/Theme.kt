package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SaldoClaroLightColorScheme = lightColorScheme(
    primary = BankingBlue,
    onPrimary = Color.White,
    primaryContainer = BankingBlueSoft,
    onPrimaryContainer = BankingNavy,
    secondary = BankingSky,
    onSecondary = Color.White,
    secondaryContainer = SurfaceSubtle,
    onSecondaryContainer = InkPrimary,
    tertiary = IncomeGreen,
    onTertiary = Color.White,
    tertiaryContainer = IncomeGreenBg,
    onTertiaryContainer = InkPrimary,
    error = ExpenseRed,
    onError = Color.White,
    errorContainer = ExpenseRedBg,
    onErrorContainer = ExpenseRed,
    background = AppBackground,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = InkSecondary,
    outline = OutlineStrong,
    outlineVariant = OutlineSubtle,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = Color(0xFFFAFBFC),
    surfaceContainer = SurfaceWhite,
    surfaceContainerHigh = SurfaceSubtle,
    surfaceContainerHighest = Color(0xFFE5EAF0)
)

private val SaldoClaroShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SaldoClaroTheme(
    content: @Composable () -> Unit
) {
    // Strictly light theme per requirements
    MaterialTheme(
        colorScheme = SaldoClaroLightColorScheme,
        typography = SaldoClaroTypography,
        shapes = SaldoClaroShapes,
        content = content
    )
}
