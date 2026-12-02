package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CurrencyCode
import com.example.data.local.TransactionType
import com.example.data.repository.FinanceTransaction
import com.example.data.repository.ValidatedBackup
import com.example.domain.ExpenseIconClassifier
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
import com.example.ui.theme.NeutralBadgeBg
import com.example.ui.theme.OutlineStrong
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.ui.theme.WarningAmberBorder
import com.example.util.DateUtils
import com.example.util.MoneyFormatter

@Composable
fun BankingCard(
    modifier: Modifier = Modifier,
    containerColor: Color = SurfaceWhite,
    borderColor: Color = OutlineSubtle,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = backgroundColor
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun WarningBanner(
    message: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    val bg = if (isError) ExpenseRedBg else WarningAmberBg
    val fg = if (isError) ExpenseRed else WarningAmber
    val border = if (isError) ExpenseRed.copy(alpha = 0.35f) else WarningAmberBorder

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = "Aviso",
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = fg,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    BankingCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(BankingBlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = BankingBlue,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        }
    }
}

@Composable
fun MonthSelectorBar(
    monthKey: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier.testTag("month_prev_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Mes anterior",
                    tint = BankingBlue
                )
            }
            Text(
                text = DateUtils.formatMonthLabel(monthKey),
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
            IconButton(
                onClick = onNextMonth,
                modifier = Modifier.testTag("month_next_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Mes siguiente",
                    tint = BankingBlue
                )
            }
        }
    }
}

@Composable
fun SaldoFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Seleccionado",
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = SurfaceWhite,
            labelColor = InkPrimary,
            iconColor = InkSecondary,
            selectedContainerColor = BankingBlue,
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = OutlineStrong,
            selectedBorderColor = BankingBlue,
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp
        ),
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    dateKey: String?,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowClear: Boolean = false,
    onClear: (() -> Unit)? = null,
    allowFutureDates: Boolean = true,
    testTag: String = "date_picker_field"
) {
    var showPicker by rememberSaveable(testTag) { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = dateKey?.let { DateUtils.formatDisplayDate(it) } ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text("dd/MM/yyyy") },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (allowClear && dateKey != null && onClear != null) {
                        TextButton(onClick = onClear) {
                            Text("Quitar", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(onClick = { showPicker = true }) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = "Seleccionar fecha",
                            tint = BankingBlue
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .clickable { showPicker = true },
            singleLine = true
        )
    }

    if (showPicker) {
        val todayKey = DateUtils.todayKey()
        val todayYear = todayKey.substring(0, 4).toIntOrNull() ?: 2100
        val effectiveInitialKey = when {
            dateKey == null -> todayKey
            !allowFutureDates && DateUtils.isFutureDate(dateKey, todayKey) -> todayKey
            else -> dateKey
        }
        val initialMillis = DateUtils.dateKeyToUtcMillis(effectiveInitialKey)
        val selectableDates = if (allowFutureDates) {
            object : SelectableDates {}
        } else {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return DateUtils.utcMillisToDateKey(utcTimeMillis) <= todayKey
                }

                override fun isSelectableYear(year: Int): Boolean {
                    return year <= todayYear
                }
            }
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = selectableDates
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val pickedKey = DateUtils.utcMillisToDateKey(millis)
                            if (allowFutureDates || !DateUtils.isFutureDate(pickedKey, todayKey)) {
                                onDateSelected(pickedKey)
                            }
                        }
                        showPicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionRowItem(
    transaction: FinanceTransaction,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    showActions: Boolean = false
) {
    val icon: ImageVector
    val iconTint: Color
    val iconBg: Color
    val typeLabel: String
    val isPositiveFlow: Boolean

    when (transaction.type) {
        TransactionType.INCOME -> {
            icon = Icons.Filled.ArrowDownward
            iconTint = IncomeGreen
            iconBg = IncomeGreenBg
            typeLabel = "Ingreso"
            isPositiveFlow = true
        }
        TransactionType.EXPENSE -> {
            icon = Icons.Filled.ArrowUpward
            iconTint = ExpenseRed
            iconBg = ExpenseRedBg
            typeLabel = "Gasto"
            isPositiveFlow = false
        }
        TransactionType.LOAN_GIVEN -> {
            icon = Icons.Filled.Handshake
            iconTint = LoanPurple
            iconBg = LoanPurpleBg
            typeLabel = "Préstamo otorgado"
            isPositiveFlow = false
        }
        TransactionType.LOAN_RECEIVED -> {
            icon = Icons.Filled.Handshake
            iconTint = LoanPurple
            iconBg = LoanPurpleBg
            typeLabel = "Préstamo recibido"
            isPositiveFlow = true
        }
        TransactionType.LOAN_PAYMENT_RECEIVED -> {
            icon = Icons.Filled.AccountBalanceWallet
            iconTint = IncomeGreen
            iconBg = IncomeGreenBg
            typeLabel = "Abono recibido"
            isPositiveFlow = true
        }
        TransactionType.LOAN_PAYMENT_MADE -> {
            icon = Icons.Filled.AccountBalanceWallet
            iconTint = BankingBlue
            iconBg = BankingBlueSoft
            typeLabel = "Abono pagado"
            isPositiveFlow = false
        }
    }

    val isP2p = transaction.isP2pTransfer
    val isBdvMovement = (transaction.type == TransactionType.INCOME && transaction.currency == CurrencyCode.VES) ||
        (transaction.type == TransactionType.EXPENSE && transaction.currency == CurrencyCode.VES && !transaction.affectsBalance)

    val displayTypeLabel = if (isP2p) "P2P" else typeLabel
    val displayPillTint = if (isP2p) BankingBlue else iconTint
    val displayPillBg = if (isP2p) BankingBlueSoft else iconBg

    val amountColor = when {
        isBdvMovement -> if (isPositiveFlow) IncomeGreen else InkPrimary
        !transaction.affectsBalance -> InkMuted
        isPositiveFlow -> IncomeGreen
        else -> InkPrimary
    }

    val signPrefix = when {
        isBdvMovement -> if (isPositiveFlow) "+" else "-"
        !transaction.affectsBalance -> ""
        isPositiveFlow -> "+"
        else -> "-"
    }

    val primaryAmountText = when {
        isP2p && transaction.currency == CurrencyCode.USD ->
            "$signPrefix${MoneyFormatter.formatUsdt(transaction.originalAmount)}"
        transaction.type == TransactionType.INCOME -> if (transaction.currency == CurrencyCode.VES) {
            "$signPrefix${MoneyFormatter.formatBs(transaction.originalAmount)}"
        } else {
            "$signPrefix${MoneyFormatter.formatUsdt(transaction.originalAmount)}"
        }
        else -> when (transaction.currency) {
            CurrencyCode.USD -> "$signPrefix${MoneyFormatter.formatUsd(transaction.originalAmount)}"
            CurrencyCode.VES -> "$signPrefix${MoneyFormatter.formatBs(transaction.originalAmount)}"
        }
    }

    val secondaryDetail = when {
        isP2p && transaction.exchangeRate != null ->
            "Cambio P2P · Tasa ${MoneyFormatter.formatRate(transaction.exchangeRate)} Bs/USD"
        transaction.type == TransactionType.INCOME && transaction.currency == CurrencyCode.VES ->
            "Cuenta BDV · No se agrega al total en USD"
        transaction.type == TransactionType.EXPENSE && transaction.currency == CurrencyCode.VES && !transaction.affectsBalance ->
            "Descontado de Cuenta BDV · No afecta el total en USD"
        transaction.type == TransactionType.EXPENSE && transaction.currency == CurrencyCode.USD ->
            "Pagado en dólares"
        transaction.currency == CurrencyCode.VES && transaction.exchangeRate != null ->
            "Equivale a ${MoneyFormatter.formatUsd(transaction.usdEquivalent)}, con tasa ${MoneyFormatter.formatRate(transaction.exchangeRate)}"
        transaction.type == TransactionType.INCOME ->
            "Equivale a ${MoneyFormatter.formatUsd(transaction.usdEquivalent)}"
        transaction.currency == CurrencyCode.USD && transaction.type.isLoanMovement() ->
            "Operación en dólares"
        else -> null
    }

    val matchedBrand = remember(transaction.description) {
        ExpenseIconClassifier.classifyBrandOnly(transaction.description)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onEdit != null && !showActions) Modifier.clickable { onEdit() } else Modifier
            )
            .padding(vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            when {
                matchedBrand != null -> {
                    OfficialBrandLogoBadge(
                        brand = matchedBrand,
                        size = 40.dp
                    )
                }
                transaction.type == TransactionType.EXPENSE -> {
                    ExpenseIconBadge(
                        description = transaction.description,
                        size = 40.dp
                    )
                }
                transaction.type == TransactionType.INCOME -> {
                    val isVesIncome = transaction.currency == CurrencyCode.VES
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(SurfaceWhite)
                            .border(1.dp, OutlineSubtle, CircleShape)
                            .padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(
                                id = if (isVesIncome) R.drawable.logo_bdv else R.drawable.logo_usdt
                            ),
                            contentDescription = if (isVesIncome) "Ingreso en bolívares BDV" else "Ingreso en USDT",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = typeLabel,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.description,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = DateUtils.formatDisplayDate(transaction.dateKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    StatusPill(
                        text = displayTypeLabel,
                        textColor = displayPillTint,
                        backgroundColor = displayPillBg,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    if (isBdvMovement) {
                        StatusPill(
                            text = "Cuenta BDV",
                            textColor = BankingBlue,
                            backgroundColor = BankingBlueSoft,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    } else if (!transaction.affectsBalance) {
                        StatusPill(
                            text = "No afecta saldo",
                            textColor = InkSecondary,
                            backgroundColor = NeutralBadgeBg,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
                if (secondaryDetail != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = secondaryDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = primaryAmountText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                if (showActions) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onEdit != null) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("tx_edit_${transaction.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Editar movimiento",
                                    tint = BankingBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("tx_delete_${transaction.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Eliminar movimiento",
                                    tint = ExpenseRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmText: String = "Eliminar",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium, color = InkSecondary) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = ExpenseRed),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(confirmText, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
        containerColor = SurfaceWhite
    )
}

@Composable
fun BackupImportConfirmDialog(
    backup: ValidatedBackup,
    isFreshInstall: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text(
                text = if (isFreshInstall) "Importar respaldo" else "Confirmar restauración",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            val suffix = if (isFreshInstall) {
                "Se cargarán estos datos en tu dispositivo y entrarás directamente a tu saldo."
            } else {
                "Al continuar se reemplazarán todos los datos actuales en este dispositivo."
            }
            Text(
                text = "El respaldo es válido y contiene:\n" +
                    "- ${backup.transactionCount} movimiento(s)\n" +
                    "- ${backup.loanCount} préstamo(s)\n" +
                    "- ${backup.fixedExpenseCount} gasto(s) fijo(s)\n\n" +
                    suffix,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (isFreshInstall) BankingBlue else ExpenseRed
                ),
                modifier = Modifier.testTag("confirm_import_backup_button")
            ) {
                Text(
                    text = if (isFreshInstall) "Importar datos" else "Reemplazar datos",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
