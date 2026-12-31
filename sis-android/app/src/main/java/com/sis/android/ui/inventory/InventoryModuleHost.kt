package com.sis.android.ui.inventory

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sis.android.data.remote.ApiService
import com.sis.android.data.repository.InventoryRepository
import com.sis.android.ui.viewmodel.InventoryViewModel
import com.sis.android.ui.transactions.TransactionDetailScreen
import com.sis.android.ui.transactions.TransactionPrintScreen
import com.sis.android.ui.transactions.TransactionListScreen
import com.sis.android.ui.transactions.TransactionFormScreen
import com.sis.android.ui.transactions.ImportTransactionFormScreen
import com.sis.android.ui.transactions.ReceiptsDashboardScreen

/**
 * Điều phối navigation cho Inventory Module
 * Tạo ViewModel manually và quản lý navigation giữa các màn hình
 * 
 * @param initialScreen Màn hình ban đầu (từ navigation drawer)
 * @param onMenuClick Callback để mở navigation drawer
 */
@Composable
fun InventoryModuleHost(
    onGoToProducts: () -> Unit,
    userRole: InventoryUserRole = InventoryUserRole.WAREHOUSE_STAFF,
    apiService: ApiService,
    initialScreen: String? = null,
    refreshKey: Int = 0,
    drawerIsOpen: Boolean,
    onReturnToInventoryList: () -> Unit,
    onMenuClick: () -> Unit
) {
    // Create ViewModel
    val viewModel: InventoryViewModel = viewModel(
        factory = InventoryViewModelFactory(
            repository = InventoryRepository(apiService)
        )
    )
    
    var currentScreen by remember { mutableStateOf(InventoryModuleScreen.LIST) }
    var selectedTransactionId by remember { mutableStateOf<Long?>(null) }
    var selectedPrintTransactionId by remember { mutableStateOf<Long?>(null) }
    var editingTransactionId by remember { mutableStateOf<Long?>(null) }
    var transactionListOrigin by remember { mutableStateOf(InventoryModuleScreen.TRANSACTIONS) }
    var editingExportTransactionId by remember { mutableStateOf<Long?>(null) }
    val returnToInventoryList = {
        currentScreen = InventoryModuleScreen.LIST
        onReturnToInventoryList()
    }
    val returnFromTransactionForm = {
        val returningToDetail = editingTransactionId != null
        editingTransactionId = null
        currentScreen = if (returningToDetail) {
            InventoryModuleScreen.TRANSACTION_DETAIL
        } else {
            transactionListOrigin
        }
    }

    BackHandler(enabled = currentScreen != InventoryModuleScreen.LIST && !drawerIsOpen) {
        when (currentScreen) {
            InventoryModuleScreen.TRANSACTION_PRINT ->
                currentScreen = InventoryModuleScreen.TRANSACTION_DETAIL
            InventoryModuleScreen.TRANSACTION_DETAIL ->
                currentScreen = transactionListOrigin
            InventoryModuleScreen.TRANSACTION_FORM ->
                returnFromTransactionForm()
            InventoryModuleScreen.EXPORT_FORM -> {
                editingExportTransactionId = null
                currentScreen = InventoryModuleScreen.TRANSACTIONS
            }
            InventoryModuleScreen.LIST -> Unit
            InventoryModuleScreen.VALUATION -> {
                viewModel.resetValuationFilters()
                returnToInventoryList()
            }
            else -> returnToInventoryList()
        }
    }
    
    // Listen to initialScreen changes from navigation drawer
    LaunchedEffect(initialScreen) {
        val targetScreen = when (initialScreen) {
            "list" -> InventoryModuleScreen.LIST
            "alerts" -> InventoryModuleScreen.ALERTS
            "expiry-alerts" -> InventoryModuleScreen.ALERTS
            "ledger" -> InventoryModuleScreen.STOCK_LEDGER
            "transactions", "movements" -> InventoryModuleScreen.MOVEMENTS
            "import", "export", "history" -> InventoryModuleScreen.TRANSACTIONS
            "valuation" -> if (InventoryRolePolicy.canViewValuation(userRole)) 
                InventoryModuleScreen.VALUATION 
            else 
                InventoryModuleScreen.LIST
            "thresholds" -> if (InventoryRolePolicy.canViewThresholds(userRole))
                InventoryModuleScreen.THRESHOLDS 
            else 
                InventoryModuleScreen.LIST
            else -> InventoryModuleScreen.LIST
        }
        currentScreen = targetScreen
    }

    LaunchedEffect(refreshKey, currentScreen) {
        if (refreshKey == 0) return@LaunchedEffect
        when (currentScreen) {
            InventoryModuleScreen.LIST -> viewModel.loadInventory()
            InventoryModuleScreen.ALERTS -> {
                viewModel.loadAlerts()
                viewModel.loadExpiryAlerts()
            }
            InventoryModuleScreen.THRESHOLDS -> viewModel.loadThresholds()
            InventoryModuleScreen.VALUATION -> viewModel.loadValuation()
            InventoryModuleScreen.MOVEMENTS -> viewModel.loadTransactionMovements()
            InventoryModuleScreen.TRANSACTIONS -> {
                if (viewModel.transactionFilters.value.type == "IMPORT") {
                    viewModel.loadImportTransactions()
                } else {
                    viewModel.loadTransactionMovements()
                }
            }
            InventoryModuleScreen.TRANSACTION_DETAIL ->
                selectedTransactionId?.let(viewModel::loadTransactionDetail)
            else -> Unit
        }
    }
    
    // Permission checks
    val canManageThresholds = InventoryRolePolicy.canManageThresholds(userRole)
    val canViewThresholds = InventoryRolePolicy.canViewThresholds(userRole)
    val canViewValuation = InventoryRolePolicy.canViewValuation(userRole)
    val receiptTab = when (initialScreen) {
        "import" -> "IMPORT"
        "export" -> "EXPORT"
        else -> "ALL"
    }

    when (currentScreen) {
        InventoryModuleScreen.LIST -> InventoryScreen(
            viewModel = viewModel,
            userRole = userRole,
            onGoToProducts = onGoToProducts,
            onMenuClick = onMenuClick
        )

        InventoryModuleScreen.ALERTS -> InventoryAlertsScreen(
            viewModel = viewModel,
            canManageThresholds = canViewThresholds,
            onMenuClick = onMenuClick,
            initialTab = if (initialScreen == "expiry-alerts") 2 else 0,
            onGoToThresholds = {
                if (canManageThresholds) currentScreen = InventoryModuleScreen.THRESHOLDS
            }
        )

        InventoryModuleScreen.MOVEMENTS -> TransactionListScreen(
            viewModel = viewModel,
            onMenuClick = onMenuClick,
            onOpenDetail = {
                selectedTransactionId = it
                transactionListOrigin = InventoryModuleScreen.MOVEMENTS
                currentScreen = InventoryModuleScreen.TRANSACTION_DETAIL
            },
            onOpenCreate = {
                editingTransactionId = null
                transactionListOrigin = InventoryModuleScreen.MOVEMENTS
                currentScreen = InventoryModuleScreen.TRANSACTION_FORM
            }
        )

        InventoryModuleScreen.THRESHOLDS -> {
            if (canViewThresholds) {
                InventoryThresholdScreen(
                    viewModel = viewModel,
                    canEditThresholds = canManageThresholds,
                    onMenuClick = onMenuClick
                )
            } else {
                // Redirect to main if no permission
                currentScreen = InventoryModuleScreen.LIST
            }
        }

        InventoryModuleScreen.VALUATION -> {
            if (canViewValuation) {
                InventoryValuationScreen(
                    viewModel = viewModel,
                    userRole = userRole,
                    onMenuClick = onMenuClick
                )
            } else {
                // Redirect to main if no permission
                currentScreen = InventoryModuleScreen.LIST
            }
        }
        
        InventoryModuleScreen.STOCK_LEDGER -> StockLedgerScreen(
            viewModel = viewModel,
            refreshKey = refreshKey,
            onMenuClick = onMenuClick
        )

        InventoryModuleScreen.TRANSACTIONS -> ReceiptsDashboardScreen(
            viewModel = viewModel,
            onMenuClick = onMenuClick,
            initialTab = receiptTab,
            onOpenDetail = {
                selectedTransactionId = it
                transactionListOrigin = InventoryModuleScreen.TRANSACTIONS
                currentScreen = InventoryModuleScreen.TRANSACTION_DETAIL
            },
            onOpenCreate = {
                editingTransactionId = null
                transactionListOrigin = InventoryModuleScreen.TRANSACTIONS
                currentScreen = if (receiptTab == "EXPORT") {
                    editingExportTransactionId = null
                    InventoryModuleScreen.EXPORT_FORM
                } else {
                    InventoryModuleScreen.TRANSACTION_FORM
                }
            }
        )

        InventoryModuleScreen.EXPORT_FORM -> TransactionFormScreen(
            viewModel = viewModel,
            transactionIdToEdit = editingExportTransactionId,
            onBack = {
                editingExportTransactionId = null
                currentScreen = InventoryModuleScreen.TRANSACTIONS
            },
            onCreatedSuccess = { transactionId ->
                editingExportTransactionId = null
                selectedTransactionId = transactionId
                transactionListOrigin = InventoryModuleScreen.TRANSACTIONS
                currentScreen = InventoryModuleScreen.TRANSACTION_DETAIL
            }
        )

        InventoryModuleScreen.TRANSACTION_FORM -> ImportTransactionFormScreen(
            viewModel = viewModel,
            draftTransactionId = editingTransactionId,
            onBack = returnFromTransactionForm,
            onSuccess = { newId ->
                editingTransactionId = null
                selectedTransactionId = newId
                currentScreen = InventoryModuleScreen.TRANSACTION_DETAIL
            }
        )

        InventoryModuleScreen.TRANSACTION_DETAIL -> selectedTransactionId?.let { transactionId ->
            TransactionDetailScreen(
                transactionId = transactionId,
                viewModel = viewModel,
                userRole = userRole,
                onEditDraft = {
                    val detail = (viewModel.transactionDetailUiState.value as? com.sis.android.ui.viewmodel.TransactionDetailUiState.Success)?.detail
                    if (detail?.transactionType == "EXPORT") {
                        editingExportTransactionId = transactionId
                        currentScreen = InventoryModuleScreen.EXPORT_FORM
                    } else {
                        editingTransactionId = transactionId
                        currentScreen = InventoryModuleScreen.TRANSACTION_FORM
                    }
                },
                onMenuClick = onMenuClick,
                onPrint = {
                    selectedPrintTransactionId = it
                    currentScreen = InventoryModuleScreen.TRANSACTION_PRINT
                }
            )
        } ?: run {
            currentScreen = InventoryModuleScreen.TRANSACTIONS
        }

        InventoryModuleScreen.TRANSACTION_PRINT -> selectedPrintTransactionId?.let { transactionId ->
            TransactionPrintScreen(
                transactionId = transactionId,
                apiService = apiService,
                onMenuClick = onMenuClick
            )
        } ?: run {
            currentScreen = InventoryModuleScreen.TRANSACTION_DETAIL
        }
    }
}

private enum class InventoryModuleScreen {
    LIST,
    ALERTS,
    THRESHOLDS,
    VALUATION,
    STOCK_LEDGER,
    TRANSACTIONS,
    MOVEMENTS,
    TRANSACTION_DETAIL,
    TRANSACTION_FORM,
    EXPORT_FORM,
    TRANSACTION_PRINT
}

// ViewModel Factory
class InventoryViewModelFactory(
    private val repository: InventoryRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InventoryViewModel::class.java)) {
            return InventoryViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
