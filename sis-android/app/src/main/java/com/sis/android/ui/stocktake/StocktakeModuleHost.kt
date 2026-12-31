package com.sis.android.ui.stocktake

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sis.android.data.remote.ApiService
import com.sis.android.data.repository.StocktakeRepository
import com.sis.android.ui.products.BarcodeScannerScreen
import com.sis.android.ui.transactions.TransactionPrintScreen
import com.sis.android.ui.viewmodel.StocktakeEvent
import com.sis.android.ui.viewmodel.StocktakeViewModel

@Composable
fun StocktakeModuleHost(
    apiService: ApiService,
    currentUserId: Long,
    userRole: String,
    refreshKey: Int = 0,
    drawerIsOpen: Boolean,
    onMenuClick: () -> Unit
) {
    val stocktakeViewModel: StocktakeViewModel = viewModel(
        factory = StocktakeViewModelFactory(StocktakeRepository(apiService))
    )
    var currentScreen by remember { mutableStateOf(StocktakeScreen.LIST) }
    var selectedStocktakeId by remember { mutableStateOf<Long?>(null) }
    var selectedPrintTransactionId by remember { mutableStateOf<Long?>(null) }
    val listState by stocktakeViewModel.listState.collectAsStateWithLifecycle()

    BackHandler(enabled = currentScreen != StocktakeScreen.LIST && !drawerIsOpen) {
        currentScreen = when (currentScreen) {
            StocktakeScreen.DETAIL -> StocktakeScreen.LIST
            StocktakeScreen.SCANNER, StocktakeScreen.PRINT -> StocktakeScreen.DETAIL
            StocktakeScreen.LIST -> StocktakeScreen.LIST
        }
    }

    LaunchedEffect(Unit) {
        stocktakeViewModel.events.collect { event ->
            when (event) {
                is StocktakeEvent.OpenStocktake -> {
                    selectedStocktakeId = event.stocktakeId
                    currentScreen = StocktakeScreen.DETAIL
                }
            }
        }
    }

    LaunchedEffect(refreshKey, currentScreen, selectedStocktakeId) {
        if (refreshKey == 0) return@LaunchedEffect
        when (currentScreen) {
            StocktakeScreen.LIST -> stocktakeViewModel.loadStocktakes()
            StocktakeScreen.DETAIL ->
                selectedStocktakeId?.let(stocktakeViewModel::loadStocktake)
            else -> Unit
        }
    }

    when (currentScreen) {
        StocktakeScreen.LIST -> StocktakeListScreen(
            state = listState,
            onMenuClick = onMenuClick,
            onCreate = stocktakeViewModel::createStocktake,
            onReload = { warehouseId, status, page ->
                stocktakeViewModel.loadStocktakes(warehouseId, status, page)
            },
            onLoadWarehouses = { stocktakeViewModel.loadWarehouses() },
            onOpenStocktake = {
                selectedStocktakeId = it
                currentScreen = StocktakeScreen.DETAIL
            }
        )

        StocktakeScreen.DETAIL -> {
            val stocktakeId = selectedStocktakeId
            if (stocktakeId == null) {
                currentScreen = StocktakeScreen.LIST
            } else {
                StocktakeDetailScreen(
                    stocktakeId = stocktakeId,
                    currentUserId = currentUserId,
                    userRole = userRole,
                    viewModel = stocktakeViewModel,
                    onMenuClick = onMenuClick,
                    onScan = { currentScreen = StocktakeScreen.SCANNER },
                    onPrint = {
                        selectedPrintTransactionId = it
                        currentScreen = StocktakeScreen.PRINT
                    }
                )
            }
        }

        StocktakeScreen.SCANNER -> {
            val stocktakeId = selectedStocktakeId
            if (stocktakeId == null) {
                currentScreen = StocktakeScreen.LIST
            } else {
                BarcodeScannerScreen(
                    onBarcodeScanned = { code ->
                        stocktakeViewModel.scanCode(stocktakeId, code)
                        currentScreen = StocktakeScreen.DETAIL
                    },
                    onBackClick = { currentScreen = StocktakeScreen.DETAIL },
                    onMenuClick = onMenuClick,
                    drawerIsOpen = drawerIsOpen
                )
            }
        }

        StocktakeScreen.PRINT -> {
            val transactionId = selectedPrintTransactionId
            if (transactionId == null) {
                currentScreen = StocktakeScreen.DETAIL
            } else {
                TransactionPrintScreen(
                    transactionId = transactionId,
                    apiService = apiService,
                    onMenuClick = onMenuClick
                )
            }
        }
    }
}

private enum class StocktakeScreen {
    LIST,
    DETAIL,
    SCANNER,
    PRINT
}

private class StocktakeViewModelFactory(
    private val repository: StocktakeRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StocktakeViewModel::class.java)) {
            return StocktakeViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
