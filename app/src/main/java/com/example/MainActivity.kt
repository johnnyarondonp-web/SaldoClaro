package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.CurrencyCode
import com.example.data.local.TransactionType
import com.example.di.AppContainer
import com.example.ui.MainViewModel
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.components.EditLoanPaymentDialog
import com.example.ui.components.ExpenseFormDialog
import com.example.ui.components.IncomeFormDialog
import com.example.ui.components.P2pTransferDialog
import com.example.ui.screens.BudgetScreen
import com.example.ui.screens.FixedExpensesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InitialBalanceScreen
import com.example.ui.screens.LoansScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.RateDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BankingBlue
import com.example.ui.theme.BankingBlueSoft
import com.example.ui.theme.InkMuted
import com.example.ui.theme.SaldoClaroTheme
import com.example.ui.theme.SurfaceWhite
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

object AppRoutes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val SUMMARY = "summary"
    const val LOANS = "loans"
    const val MORE = "more"
    const val FIXED_EXPENSES = "fixed_expenses"
    const val BUDGET = "budget"
    const val SETTINGS = "settings"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomTabs = listOf(
    BottomNavTab(AppRoutes.HOME, "Inicio", Icons.Filled.Home, Icons.Outlined.Home),
    BottomNavTab(AppRoutes.HISTORY, "Historial", Icons.Filled.History, Icons.Outlined.History),
    BottomNavTab(AppRoutes.SUMMARY, "Resumen", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    BottomNavTab(AppRoutes.LOANS, "Préstamos", Icons.Filled.Handshake, Icons.Outlined.Handshake),
    BottomNavTab(AppRoutes.MORE, "Más", Icons.Filled.Menu, Icons.Outlined.Menu)
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContainer = (application as SaldoClaroApplication).appContainer
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            SaldoClaroTheme {
                OfflineFirstRoot(appContainer = appContainer)
            }
        }
    }
}

@Composable
private fun OfflineFirstRoot(appContainer: AppContainer) {
    val viewModel: MainViewModel = viewModel(
        factory = MainViewModel.Factory(
            financeRepository = appContainer.financeRepository,
            exchangeRateRepository = appContainer.exchangeRateRepository,
            backupRepository = appContainer.backupRepository,
            cloudBackupManager = appContainer.cloudBackupManager
        )
    )

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    SaldoClaroApp(
        viewModel = viewModel,
        signedInUserId = currentUser?.uid,
        signedInUserEmail = currentUser?.email,
        onSignInWithGoogle = { onSignedIn ->
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    val uid = Firebase.auth.currentUser?.uid
                    if (uid != null) {
                        onSignedIn(uid)
                    }
                },
                onAuthError = { msg -> viewModel.postMessage(msg) },
                onAuthCancelled = { /* user dismissed account picker */ },
                scope = scope
            )
        },
        onSignOut = {
            signOutFromGoogle(
                credentialManager = credentialManager,
                scope = scope,
                onSignOutComplete = {
                    viewModel.clearCloudBackupStateOnSignOut()
                    viewModel.postMessage("Sesión de Google cerrada.")
                }
            )
        }
    )
}

@Composable
fun SaldoClaroApp(
    viewModel: MainViewModel,
    signedInUserId: String? = null,
    signedInUserEmail: String? = null,
    onSignInWithGoogle: (onSignedIn: (String) -> Unit) -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingImportBackup by viewModel.pendingImportBackup.collectAsStateWithLifecycle()
    val cloudBackupState by viewModel.cloudBackupState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh Binance P2P rate on open and every 5 minutes while app is visible (RESUMED)
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.refreshExchangeRate(showSuccessFeedback = false)
                delay(5 * 60 * 1000L)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (uiState.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppBackground),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = BankingBlue)
        }
        return
    }

    if (!uiState.settings.isInitialBalanceConfigured) {
        InitialBalanceScreen(
            snackbarHostState = snackbarHostState,
            pendingImportBackup = pendingImportBackup,
            signedInUserEmail = signedInUserEmail,
            cloudBackupState = cloudBackupState,
            onRestoreFromCloudClick = {
                val uid = signedInUserId
                if (uid != null) {
                    viewModel.requestRestoreFromCloud(uid)
                } else {
                    onSignInWithGoogle { newUid ->
                        viewModel.requestRestoreFromCloud(newUid)
                    }
                }
            },
            onConfirmCloudRestore = { viewModel.confirmRestoreFromCloud() },
            onDismissCloudDialogs = { viewModel.dismissCloudBackupDialogs() },
            onSignOut = onSignOut,
            onSaveInitialBalance = { amount -> viewModel.saveInitialBalance(amount) },
            onPrepareImportJson = { json -> viewModel.prepareBackupImport(json) },
            onConfirmImport = { viewModel.confirmBackupImport() },
            onCancelImport = { viewModel.cancelBackupImport() },
            onPostMessage = { msg -> viewModel.postMessage(msg) }
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppRoutes.HOME

    var showIncomeDialog by rememberSaveable { mutableStateOf(false) }
    var incomeDialogDefaultVes by rememberSaveable { mutableStateOf(false) }
    var showExpenseDialog by rememberSaveable { mutableStateOf(false) }
    var expenseDialogDefaultBdv by rememberSaveable { mutableStateOf(false) }
    var showP2pDialog by rememberSaveable { mutableStateOf(false) }
    var p2pDefaultSellUsdt by rememberSaveable { mutableStateOf(true) }
    var showRateDialog by rememberSaveable { mutableStateOf(false) }
    var editingTransactionId by rememberSaveable { mutableStateOf<Long?>(null) }

    val editingTransaction = remember(editingTransactionId, uiState.transactions) {
        editingTransactionId?.let { id -> uiState.transactions.firstOrNull { it.id == id } }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = AppBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceWhite
            ) {
                bottomTabs.forEach { tab ->
                    val isSelected = currentRoute == tab.route ||
                        (tab.route == AppRoutes.MORE && currentRoute in listOf(
                            AppRoutes.FIXED_EXPENSES,
                            AppRoutes.BUDGET,
                            AppRoutes.SETTINGS
                        ))
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { navigateToTab(tab.route) },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BankingBlue,
                            selectedTextColor = BankingBlue,
                            indicatorColor = BankingBlueSoft,
                            unselectedIconColor = InkMuted,
                            unselectedTextColor = InkMuted
                        ),
                        modifier = Modifier.testTag("nav_${tab.route}")
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoutes.HOME,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AppRoutes.HOME) {
                HomeScreen(
                    uiState = uiState,
                    onAddIncome = { defaultToBdv ->
                        incomeDialogDefaultVes = defaultToBdv
                        showIncomeDialog = true
                    },
                    onAddExpense = { defaultToBdv ->
                        expenseDialogDefaultBdv = defaultToBdv
                        showExpenseDialog = true
                    },
                    onOpenP2p = { defaultSellUsdt ->
                        p2pDefaultSellUsdt = defaultSellUsdt
                        showP2pDialog = true
                    },
                    onRefreshRate = { viewModel.refreshExchangeRate(showSuccessFeedback = true) },
                    onOpenRateDialog = { showRateDialog = true },
                    onViewAllHistory = { navigateToTab(AppRoutes.HISTORY) },
                    onOpenBudget = { navController.navigate(AppRoutes.BUDGET) },
                    onOpenSummary = { navigateToTab(AppRoutes.SUMMARY) }
                )
            }
            composable(AppRoutes.HISTORY) {
                HistoryScreen(
                    uiState = uiState,
                    onEditTransaction = { tx -> editingTransactionId = tx.id },
                    onDeleteTransaction = { id -> viewModel.deleteTransaction(id) }
                )
            }
            composable(AppRoutes.SUMMARY) {
                SummaryScreen(uiState = uiState)
            }
            composable(AppRoutes.LOANS) {
                LoansScreen(
                    uiState = uiState,
                    onAddLoan = { direction, person, desc, currency, amount, dateKey, dueDateKey, affectsBalance, rate, onDone ->
                        viewModel.addLoan(
                            direction = direction,
                            personName = person,
                            description = desc,
                            currency = currency,
                            principalAmount = amount,
                            dateKey = dateKey,
                            dueDateKey = dueDateKey,
                            affectsInitialBalance = affectsBalance,
                            exchangeRate = rate,
                            onDone = onDone
                        )
                    },
                    onAddLoanPayment = { loanId, amount, rate, dateKey, note, onDone ->
                        viewModel.addLoanPayment(
                            loanId = loanId,
                            amountInLoanCurrency = amount,
                            exchangeRate = rate,
                            dateKey = dateKey,
                            note = note,
                            onDone = onDone
                        )
                    },
                    onDeleteLoan = { loanId -> viewModel.deleteLoan(loanId) }
                )
            }
            composable(AppRoutes.MORE) {
                MoreScreen(
                    uiState = uiState,
                    onOpenFixedExpenses = { navController.navigate(AppRoutes.FIXED_EXPENSES) },
                    onOpenBudget = { navController.navigate(AppRoutes.BUDGET) },
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) }
                )
            }
            composable(AppRoutes.FIXED_EXPENSES) {
                FixedExpensesScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onSaveFixedExpense = { id, name, amount, currency, dueDay, onDone ->
                        viewModel.saveFixedExpense(id, name, amount, currency, dueDay, onDone)
                    },
                    onDeleteFixedExpense = { id -> viewModel.deleteFixedExpense(id) },
                    onMarkPaid = { fixedId, monthKey, amount, dateKey, rate, onDone ->
                        viewModel.markFixedExpensePaid(fixedId, monthKey, amount, dateKey, rate, onDone)
                    }
                )
            }
            composable(AppRoutes.BUDGET) {
                BudgetScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onSaveBudget = { budget -> viewModel.saveMonthlyBudget(budget) }
                )
            }
            composable(AppRoutes.SETTINGS) {
                SettingsScreen(
                    uiState = uiState,
                    pendingImportBackup = pendingImportBackup,
                    signedInUserId = signedInUserId,
                    signedInUserEmail = signedInUserEmail,
                    cloudBackupState = cloudBackupState,
                    onSignInWithGoogle = {
                        onSignInWithGoogle { newUid ->
                            viewModel.postMessage("Sesión iniciada. No se modificó ningún dato.")
                            viewModel.refreshCloudBackupInfo(newUid, showErrorSnackbar = false)
                        }
                    },
                    onSignOut = onSignOut,
                    onRefreshCloudBackupInfo = {
                        signedInUserId?.let { uid ->
                            viewModel.refreshCloudBackupInfo(uid, showErrorSnackbar = true)
                        }
                    },
                    onRequestUploadCloudBackup = {
                        signedInUserId?.let { uid -> viewModel.requestUploadCloudBackup(uid) }
                    },
                    onConfirmUploadCloudBackup = {
                        signedInUserId?.let { uid -> viewModel.confirmUploadCloudBackup(uid) }
                    },
                    onRequestRestoreFromCloud = {
                        signedInUserId?.let { uid -> viewModel.requestRestoreFromCloud(uid) }
                    },
                    onConfirmRestoreFromCloud = { viewModel.confirmRestoreFromCloud() },
                    onRequestDeleteCloudBackup = {
                        signedInUserId?.let { uid -> viewModel.requestDeleteCloudBackup(uid) }
                    },
                    onConfirmDeleteCloudBackup = {
                        signedInUserId?.let { uid -> viewModel.confirmDeleteCloudBackup(uid) }
                    },
                    onDismissCloudDialogs = { viewModel.dismissCloudBackupDialogs() },
                    onBack = { navController.popBackStack() },
                    onSaveInitialBalance = { amount -> viewModel.saveInitialBalance(amount) },
                    onRefreshRate = { viewModel.refreshExchangeRate(showSuccessFeedback = true) },
                    onOpenRateDialog = { showRateDialog = true },
                    onExportJson = { viewModel.exportBackupJson() },
                    onPrepareImportJson = { json -> viewModel.prepareBackupImport(json) },
                    onConfirmImport = { viewModel.confirmBackupImport() },
                    onCancelImport = { viewModel.cancelBackupImport() },
                    onPostMessage = { msg -> viewModel.postMessage(msg) }
                )
            }
        }
    }

    if (showIncomeDialog) {
        IncomeFormDialog(
            initialCurrency = if (incomeDialogDefaultVes) CurrencyCode.VES else CurrencyCode.USD,
            onSave = { amount, desc, dateKey, currency ->
                viewModel.addIncome(amount, desc, dateKey, currency) { showIncomeDialog = false }
            },
            onDismiss = { showIncomeDialog = false }
        )
    }

    if (showExpenseDialog) {
        ExpenseFormDialog(
            activeRate = uiState.settings.activeRate,
            initialCurrency = if (expenseDialogDefaultBdv) CurrencyCode.VES else CurrencyCode.USD,
            onSave = { desc, currency, amount, rate, dateKey, deductFromVesBalance ->
                viewModel.addExpense(
                    description = desc,
                    currency = currency,
                    originalAmount = amount,
                    exchangeRate = rate,
                    dateKey = dateKey,
                    deductFromVesBalance = deductFromVesBalance
                ) { showExpenseDialog = false }
            },
            onDismiss = { showExpenseDialog = false }
        )
    }

    if (showP2pDialog) {
        P2pTransferDialog(
            activeRate = uiState.settings.activeRate,
            initialSellUsdt = p2pDefaultSellUsdt,
            onSave = { isSellingUsdt, amount, rate, dateKey ->
                viewModel.addP2pTransfer(
                    isSellingUsdt = isSellingUsdt,
                    inputAmount = amount,
                    exchangeRate = rate,
                    dateKey = dateKey
                ) { showP2pDialog = false }
            },
            onDismiss = { showP2pDialog = false }
        )
    }

    if (showRateDialog) {
        RateDialog(
            settings = uiState.settings,
            onSaveManualRate = { rate -> viewModel.setManualRate(rate) },
            onSwitchToAuto = { viewModel.switchToAutomaticRate() },
            onDismiss = { showRateDialog = false }
        )
    }

    editingTransaction?.let { tx ->
        when (tx.type) {
            TransactionType.INCOME -> {
                IncomeFormDialog(
                    existing = tx,
                    onSave = { amount, desc, dateKey, currency ->
                        viewModel.updateIncome(tx.id, amount, desc, dateKey, currency) {
                            editingTransactionId = null
                        }
                    },
                    onDismiss = { editingTransactionId = null }
                )
            }
            TransactionType.EXPENSE -> {
                ExpenseFormDialog(
                    activeRate = uiState.settings.activeRate,
                    existing = tx,
                    onSave = { desc, currency, amount, rate, dateKey, deductFromVesBalance ->
                        viewModel.updateExpense(
                            id = tx.id,
                            description = desc,
                            currency = currency,
                            originalAmount = amount,
                            exchangeRate = rate,
                            dateKey = dateKey,
                            deductFromVesBalance = deductFromVesBalance
                        ) {
                            editingTransactionId = null
                        }
                    },
                    onDismiss = { editingTransactionId = null }
                )
            }
            TransactionType.LOAN_PAYMENT_RECEIVED, TransactionType.LOAN_PAYMENT_MADE -> {
                EditLoanPaymentDialog(
                    existing = tx,
                    onSave = { amount, rate, dateKey, desc ->
                        viewModel.updateLoanPayment(tx.id, amount, rate, dateKey, desc) {
                            editingTransactionId = null
                        }
                    },
                    onDismiss = { editingTransactionId = null }
                )
            }
            else -> {
                editingTransactionId = null
            }
        }
    }
}
