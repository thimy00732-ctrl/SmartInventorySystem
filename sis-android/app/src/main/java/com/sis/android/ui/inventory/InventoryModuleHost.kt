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
    val returnToInventoryList = {
        currentScreen = InventoryModuleScreen.LIST
        onReturnToInventoryList()
    }

    BackHandler(enabled = currentScreen != InventoryModuleScreen.LIST && !drawerIsOpen) {
        when (currentScreen) {
            InventoryModuleScreen.TRANSACTION_PRINT ->
                currentScreen = InventoryModuleScreen.TRANSACTION_DETAIL
            InventoryModuleScreen.TRANSACTION_DETAIL ->
                currentScreen = InventoryModuleScreen.TRANSACTIONS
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
            "ledger" -> InventoryModuleScreen.STOCK_LEDGER
            "transactions" -> InventoryModuleScreen.TRANSACTIONS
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
    
    // Permission checks
    val canManageThresholds = InventoryRolePolicy.canManageThresholds(userRole)
    val canViewThresholds = InventoryRolePolicy.canViewThresholds(userRole)
    val canViewValuation = InventoryRolePolicy.canViewValuation(userRole)

    when (currentScreen) {
        InventoryModuleScreen.LIST -> InventoryScreen(
            viewModel = viewModel,
            onGoToProducts = onGoToProducts,
            onMenuClick = onMenuClick
        )

        InventoryModuleScreen.ALERTS -> InventoryAlertsScreen(
            viewModel = viewModel,
            canManageThresholds = canViewThresholds,
            onMenuClick = onMenuClick,
            onGoToThresholds = {
                if (canManageThresholds) currentScreen = InventoryModuleScreen.THRESHOLDS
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
            onMenuClick = onMenuClick
        )

        InventoryModuleScreen.TRANSACTIONS -> TransactionListScreen(
            viewModel = viewModel,
            onMenuClick = onMenuClick,
            onOpenDetail = {
                selectedTransactionId = it
                currentScreen = InventoryModuleScreen.TRANSACTION_DETAIL
            }
        )

        InventoryModuleScreen.TRANSACTION_DETAIL -> selectedTransactionId?.let { transactionId ->
            TransactionDetailScreen(
                transactionId = transactionId,
                viewModel = viewModel,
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
    TRANSACTION_DETAIL,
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
