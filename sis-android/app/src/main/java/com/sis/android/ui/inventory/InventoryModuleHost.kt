package com.sis.android.ui.inventory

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
import com.sis.android.ui.transactions.TransactionFormScreen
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
    var editingTransactionId by remember { mutableStateOf<Long?>(null) }
    val returnToInventoryList = {
        currentScreen = InventoryModuleScreen.LIST
        onReturnToInventoryList()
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
            userRole = userRole,
            onGoToProducts = onGoToProducts,
            onMenuClick = onMenuClick
        )

        InventoryModuleScreen.ALERTS -> InventoryAlertsScreen(
            viewModel = viewModel,
            canManageThresholds = canViewThresholds,
            onBack = returnToInventoryList,
            onGoToThresholds = {
                if (canManageThresholds) currentScreen = InventoryModuleScreen.THRESHOLDS
            }
        )

        InventoryModuleScreen.THRESHOLDS -> {
            if (canViewThresholds) {
                InventoryThresholdScreen(
                    viewModel = viewModel,
                    canEditThresholds = canManageThresholds,
                    onBack = returnToInventoryList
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
                    onBack = {
                        viewModel.resetValuationFilters()
                        returnToInventoryList()
                    }
                )
            } else {
                // Redirect to main if no permission
                currentScreen = InventoryModuleScreen.LIST
            }
        }
        
        InventoryModuleScreen.STOCK_LEDGER -> StockLedgerScreen(
            viewModel = viewModel,
            onBack = returnToInventoryList
        )

        InventoryModuleScreen.TRANSACTIONS -> ReceiptsDashboardScreen(
            viewModel = viewModel,
            onMenuClick = onMenuClick,
            onOpenDetail = {
                selectedTransactionId = it
                currentScreen = InventoryModuleScreen.TRANSACTION_DETAIL
            },
            onOpenCreate = {
                editingTransactionId = null
                currentScreen = InventoryModuleScreen.TRANSACTION_FORM
            }
        )

        InventoryModuleScreen.TRANSACTION_FORM -> TransactionFormScreen(
            viewModel = viewModel,
            draftTransactionId = editingTransactionId,
            onBack = {
                val returningToDetail = editingTransactionId != null
                editingTransactionId = null
                currentScreen = if (returningToDetail) InventoryModuleScreen.TRANSACTION_DETAIL else InventoryModuleScreen.TRANSACTIONS
            },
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
                onBack = { currentScreen = InventoryModuleScreen.TRANSACTIONS },
                onEditDraft = {
                    editingTransactionId = transactionId
                    currentScreen = InventoryModuleScreen.TRANSACTION_FORM
                }
            )
        } ?: run {
            currentScreen = InventoryModuleScreen.TRANSACTIONS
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
    TRANSACTION_FORM,
    TRANSACTION_DETAIL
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
