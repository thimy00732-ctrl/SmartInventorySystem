package com.sis.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sis.android.data.model.*
import com.sis.android.data.repository.InventoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.math.BigDecimal

// ==================== UI States ====================

sealed interface InventoryUiState {
    object Loading : InventoryUiState
    data class Success(
        val items: List<InventoryItem>,
        val totalStock: Int,
        val totalReserved: Int,
        val totalAvailable: Int
    ) : InventoryUiState
    data class Error(val message: String) : InventoryUiState
}

sealed interface InventoryDetailUiState {
    object Idle : InventoryDetailUiState
    object Loading : InventoryDetailUiState
    data class Success(
        val item: InventoryItem,
        val relatedItems: List<InventoryItem>,
        val productDetails: InventoryProductDetails
    ) : InventoryDetailUiState
    data class Error(val message: String) : InventoryDetailUiState
}

sealed interface AlertUiState {
    object Loading : AlertUiState
    data class Success(
        val lowStockAlerts: List<LowStockAlert>,
        val overStockAlerts: List<OverStockAlert>,
        val summary: AlertSummary?
    ) : AlertUiState
    data class Error(val message: String) : AlertUiState
}

data class AlertFilters(
    val categoryId: Long? = null,
    val supplierId: Long? = null,
    val keyword: String? = null
)

sealed interface ThresholdUiState {
    object Loading : ThresholdUiState
    data class Success(
        val products: List<ThresholdProduct>,
        val page: Int,
        val totalPages: Int,
        val totalItems: Long
    ) : ThresholdUiState
    data class Error(val message: String) : ThresholdUiState
}

data class ThresholdFilters(
    val warehouseId: Long? = null,
    val categoryId: Long? = null,
    val keyword: String? = null
)

sealed interface StockLedgerUiState {
    object Loading : StockLedgerUiState
    data class Success(
        val entries: List<StockLedgerEntry>,
        val total: StockLedgerTotal,
        val note: String?,
        val page: Int,
        val totalPages: Int,
        val totalItems: Long
    ) : StockLedgerUiState
    data class Error(val message: String) : StockLedgerUiState
}

sealed interface ValuationUiState {
    object Loading : ValuationUiState
    data class Success(
        val items: List<ValuationDetail>,
        val total: BigDecimal,
        val summary: ValuationSummary?,
        val page: Int,
        val totalPages: Int
    ) : ValuationUiState
    data class Error(val message: String) : ValuationUiState
}

data class TransactionFilters(
    val productId: Long? = null,
    val warehouseId: Long? = null,
    val type: String? = null,
    val status: String? = null,
    val userId: Long? = null,
    val fromDate: String? = null,
    val toDate: String? = null,
    val sortBy: String = "txTime",
    val sortDir: String = "DESC"
)

data class ValuationFilters(
    val warehouseId: Long? = null,
    val categoryId: Long? = null,
    val keyword: String? = null
)

sealed interface TransactionMovementsUiState {
    object Loading : TransactionMovementsUiState
    data class Success(
        val items: List<TransactionMovement>,
        val page: Int,
        val totalPages: Int,
        val totalItems: Long
    ) : TransactionMovementsUiState
    data class Error(val message: String) : TransactionMovementsUiState
}

sealed interface TransactionImportsUiState {
    object Loading : TransactionImportsUiState
    data class Success(
        val items: List<TransactionImportItem>,
        val page: Int,
        val totalPages: Int,
        val totalItems: Long
    ) : TransactionImportsUiState
    data class Error(val message: String) : TransactionImportsUiState
}

sealed interface TransactionDetailUiState {
    object Loading : TransactionDetailUiState
    data class Success(val detail: TransactionDetail) : TransactionDetailUiState
    data class Error(val message: String) : TransactionDetailUiState
}

sealed interface CreateExportUiState {
    object Idle : CreateExportUiState
    object Loading : CreateExportUiState
    data class Success(val response: CreateExportTransactionResponse) : CreateExportUiState
    data class Error(val message: String) : CreateExportUiState
}

sealed interface WarehouseUiState {
    object Loading : WarehouseUiState
    data class Success(val warehouses: List<WarehouseOption>) : WarehouseUiState
    data class Error(val message: String) : WarehouseUiState
}

sealed interface ExpiryAlertsUiState {
    object Loading : ExpiryAlertsUiState
    data class Success(val response: InventoryExpiryAlertPageResponse) : ExpiryAlertsUiState
    data class Error(val message: String) : ExpiryAlertsUiState
}

// ==================== ViewModel ====================

class InventoryViewModel(
    private val repository: InventoryRepository
) : ViewModel() {

    private val _createExportUiState = MutableStateFlow<CreateExportUiState>(CreateExportUiState.Idle)
    val createExportUiState: StateFlow<CreateExportUiState> = _createExportUiState.asStateFlow()

    private val _warehouseUiState = MutableStateFlow<WarehouseUiState>(WarehouseUiState.Loading)
    val warehouseUiState: StateFlow<WarehouseUiState> = _warehouseUiState.asStateFlow()

    private val _expiryAlertsUiState = MutableStateFlow<ExpiryAlertsUiState>(ExpiryAlertsUiState.Loading)
    val expiryAlertsUiState: StateFlow<ExpiryAlertsUiState> = _expiryAlertsUiState.asStateFlow()

    fun loadWarehouses() {
        viewModelScope.launch {
            _warehouseUiState.value = WarehouseUiState.Loading
            try {
                _warehouseUiState.value = WarehouseUiState.Success(repository.getWarehouses())
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "Error loading warehouses", e)
                _warehouseUiState.value =
                    WarehouseUiState.Error(e.localizedMessage ?: "Không thể tải danh sách kho")
            }
        }
    }

    fun loadExpiryAlerts(
        warehouseId: Long? = null,
        daysThreshold: Int = 30,
        categoryId: Long? = null,
        supplierId: Long? = null,
        keyword: String? = null,
        page: Int = 1,
        size: Int = 10
    ) {
        viewModelScope.launch {
            _expiryAlertsUiState.value = ExpiryAlertsUiState.Loading
            try {
                val response = repository.getExpiryAlerts(
                    warehouseId, daysThreshold, categoryId, supplierId, keyword, page, size
                )
                _expiryAlertsUiState.value = ExpiryAlertsUiState.Success(response)
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "Error loading expiry alerts", e)
                _expiryAlertsUiState.value = ExpiryAlertsUiState.Error(
                    e.localizedMessage ?: "Không thể tải danh sách cảnh báo cận hạn"
                )
            }
        }
    }

    suspend fun getFefoRecommendation(
        warehouseId: Long,
        productId: Long,
        requestedQuantity: BigDecimal
    ): FefoRecommendationResponse =
        repository.getFefoRecommendation(warehouseId, productId, requestedQuantity)

    fun createExportDraft(request: CreateExportTransactionRequest, onSuccess: (Long) -> Unit) {
        viewModelScope.launch {
            _createExportUiState.value = CreateExportUiState.Loading
            try {
                val response = repository.createExportTransaction(request)
                _createExportUiState.value = CreateExportUiState.Success(response)
                loadTransactionMovements()
                onSuccess(response.transactionId)
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "Error creating export draft", e)
                _createExportUiState.value = CreateExportUiState.Error(
                    e.localizedMessage ?: "Không thể tạo phiếu xuất"
                )
            }
        }
    }

    fun updateExportDraft(
        transactionId: Long,
        request: CreateExportTransactionRequest,
        onSuccess: (Long) -> Unit
    ) {
        viewModelScope.launch {
            _createExportUiState.value = CreateExportUiState.Loading
            try {
                val response = repository.updateExportTransaction(transactionId, request)
                _createExportUiState.value = CreateExportUiState.Success(response)
                loadTransactionMovements()
                onSuccess(response.transactionId)
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "Error updating export draft", e)
                _createExportUiState.value = CreateExportUiState.Error(
                    e.localizedMessage ?: "Không thể cập nhật phiếu xuất"
                )
            }
        }
    }

    fun resetCreateExportState() {
        _createExportUiState.value = CreateExportUiState.Idle
    }

    fun submitExportTransaction(transactionId: Long, onSuccess: () -> Unit, onError: (String) -> Unit) {
        runExportAction(
            action = { repository.submitExportTransaction(transactionId) },
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun approveExportTransaction(transactionId: Long, onSuccess: () -> Unit, onError: (String) -> Unit) {
        runExportAction(
            action = { repository.approveExportTransaction(transactionId) },
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun rejectExportTransaction(
        transactionId: Long,
        reason: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        runExportAction(
            action = { repository.rejectExportTransaction(transactionId, reason) },
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun completeExportTransaction(transactionId: Long, onSuccess: () -> Unit, onError: (String) -> Unit) {
        runExportAction(
            action = { repository.completeExportTransaction(transactionId) },
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun cancelExportTransaction(
        transactionId: Long,
        reason: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        runExportAction(
            action = { repository.cancelExportTransaction(transactionId, reason) },
            onSuccess = onSuccess,
            onError = onError
        )
    }

    private fun runExportAction(
        action: suspend () -> Any,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                action()
                loadTransactionMovements()
                onSuccess()
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "Export transaction action failed", e)
                onError(e.localizedMessage ?: "Không thể cập nhật phiếu xuất")
            }
        }
    }

    // ==================== Inventory State ====================
    
    private val _inventoryUiState = MutableStateFlow<InventoryUiState>(InventoryUiState.Loading)
    val inventoryUiState: StateFlow<InventoryUiState> = _inventoryUiState.asStateFlow()

    private val _inventorySearchQuery = MutableStateFlow("")
    val inventorySearchQuery: StateFlow<String> = _inventorySearchQuery.asStateFlow()

    data class InventoryFilters(
        val keyword: String? = null,
        val warehouseId: Long? = null,
        val categoryId: Long? = null,
        val supplierId: Long? = null,
        val batchCode: String? = null,
        val manufactureDateFrom: String? = null,
        val manufactureDateTo: String? = null,
        val expiryDateFrom: String? = null,
        val expiryDateTo: String? = null,
        val stockStatus: String = "ALL",
        val sortBy: String = "product_name",
        val sortDirection: String = "ASC"
    )

    private val _inventoryFilters = MutableStateFlow(InventoryFilters())
    val inventoryFilters: StateFlow<InventoryFilters> = _inventoryFilters.asStateFlow()

    private var currentInventoryPage = 1
    private var hasMoreInventoryPages = true
    private var totalInventoryPages = 1
    
    // Exposed pagination state for UI
    private val _currentInventoryPageState = MutableStateFlow(1)
    val currentInventoryPageState: StateFlow<Int> = _currentInventoryPageState.asStateFlow()
    
    private val _totalInventoryPagesState = MutableStateFlow(1)
    val totalInventoryPagesState: StateFlow<Int> = _totalInventoryPagesState.asStateFlow()

    private val _inventoryDetailUiState =
        MutableStateFlow<InventoryDetailUiState>(InventoryDetailUiState.Idle)
    val inventoryDetailUiState: StateFlow<InventoryDetailUiState> =
        _inventoryDetailUiState.asStateFlow()

    // ==================== Alert State ====================
    
    private val _alertUiState = MutableStateFlow<AlertUiState>(AlertUiState.Loading)
    val alertUiState: StateFlow<AlertUiState> = _alertUiState.asStateFlow()
    private val _alertFilters = MutableStateFlow(AlertFilters())
    val alertFilters: StateFlow<AlertFilters> = _alertFilters.asStateFlow()

    // ==================== Threshold State ====================
    
    private val _thresholdUiState = MutableStateFlow<ThresholdUiState>(ThresholdUiState.Loading)
    val thresholdUiState: StateFlow<ThresholdUiState> = _thresholdUiState.asStateFlow()
    private val _thresholdFilters = MutableStateFlow(ThresholdFilters())
    val thresholdFilters: StateFlow<ThresholdFilters> = _thresholdFilters.asStateFlow()
    private var currentThresholdPage = 1
    private var totalThresholdPages = 0

    // ==================== Stock Ledger State ====================
    
    private val _stockLedgerUiState = MutableStateFlow<StockLedgerUiState>(StockLedgerUiState.Loading)
    val stockLedgerUiState: StateFlow<StockLedgerUiState> = _stockLedgerUiState.asStateFlow()
    
    private var currentStockLedgerPage = 1
    private var totalStockLedgerPages = 1
    
    // Exposed pagination state for UI
    private val _currentStockLedgerPageState = MutableStateFlow(1)
    val currentStockLedgerPageState: StateFlow<Int> = _currentStockLedgerPageState.asStateFlow()
    
    private val _totalStockLedgerPagesState = MutableStateFlow(1)
    val totalStockLedgerPagesState: StateFlow<Int> = _totalStockLedgerPagesState.asStateFlow()

    // ==================== Valuation State ====================
    
    private val _valuationUiState = MutableStateFlow<ValuationUiState>(ValuationUiState.Loading)
    val valuationUiState: StateFlow<ValuationUiState> = _valuationUiState.asStateFlow()
    
    private var currentValuationPage = 1
    private var totalValuationPages = 1
    
    // Exposed pagination state for UI
    private val _currentValuationPageState = MutableStateFlow(1)
    val currentValuationPageState: StateFlow<Int> = _currentValuationPageState.asStateFlow()
    
    private val _totalValuationPagesState = MutableStateFlow(1)
    val totalValuationPagesState: StateFlow<Int> = _totalValuationPagesState.asStateFlow()
    private val _valuationFilters = MutableStateFlow(ValuationFilters())
    val valuationFilters: StateFlow<ValuationFilters> = _valuationFilters.asStateFlow()

    // ==================== Transaction State (UC37-UC38) ====================

    private val _transactionMovementsUiState =
        MutableStateFlow<TransactionMovementsUiState>(TransactionMovementsUiState.Loading)
    val transactionMovementsUiState: StateFlow<TransactionMovementsUiState> =
        _transactionMovementsUiState.asStateFlow()

    private val _transactionImportsUiState =
        MutableStateFlow<TransactionImportsUiState>(TransactionImportsUiState.Loading)
    val transactionImportsUiState: StateFlow<TransactionImportsUiState> =
        _transactionImportsUiState.asStateFlow()

    private val _transactionFilters = MutableStateFlow(TransactionFilters())
    val transactionFilters: StateFlow<TransactionFilters> = _transactionFilters.asStateFlow()

    private val _transactionDetailUiState =
        MutableStateFlow<TransactionDetailUiState>(TransactionDetailUiState.Loading)
    val transactionDetailUiState: StateFlow<TransactionDetailUiState> =
        _transactionDetailUiState.asStateFlow()

    private var currentTransactionPage = 1
    private var totalTransactionPages = 1

    // ==================== Filter Options ====================
    
    private val _filterOptions = MutableStateFlow<ProductFilterOptions?>(null)
    val filterOptions: StateFlow<ProductFilterOptions?> = _filterOptions.asStateFlow()

    init {
        loadFilterOptions()
        loadInventory()
    }

    // ==================== Inventory Methods (UC29-UC32) ====================

    fun loadFilterOptions() {
        viewModelScope.launch {
            try {
                val options = repository.getInventoryFilterOptions()
                _filterOptions.value = options
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "❌ Error loadFilterOptions: ${e.message}")
            }
        }
    }

    fun loadInventory(page: Int = 1) {
        viewModelScope.launch {
            _inventoryUiState.value = InventoryUiState.Loading

            try {
                val filters = _inventoryFilters.value
                val response = repository.getInventory(
                    keyword = filters.keyword,
                    warehouseId = filters.warehouseId,
                    categoryId = filters.categoryId,
                    supplierId = filters.supplierId,
                    batchCode = filters.batchCode,
                    manufactureDateFrom = filters.manufactureDateFrom,
                    manufactureDateTo = filters.manufactureDateTo,
                    expiryDateFrom = filters.expiryDateFrom,
                    expiryDateTo = filters.expiryDateTo,
                    stockStatus = filters.stockStatus,
                    sortBy = filters.sortBy,
                    sortDirection = filters.sortDirection,
                    page = page,
                    size = 10
                )

                currentInventoryPage = page
                totalInventoryPages = response.totalPages
                hasMoreInventoryPages = page < totalInventoryPages
                
                // Update exposed state for UI
                _currentInventoryPageState.value = page
                _totalInventoryPagesState.value = totalInventoryPages

                val totalStock = response.items.sumOf { it.stockQuantity }
                val totalReserved = response.items.sumOf { it.reservedQuantity }
                val totalAvailable = response.items.sumOf { it.availableQuantity }

                _inventoryUiState.value = InventoryUiState.Success(
                    items = response.items,
                    totalStock = totalStock,
                    totalReserved = totalReserved,
                    totalAvailable = totalAvailable
                )

                android.util.Log.d("InventoryVM", "✅ Loaded ${response.items.size} inventory items, page $page/$totalInventoryPages")
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "❌ Error loadInventory: ${e.message}", e)
                _inventoryUiState.value = InventoryUiState.Error(e.localizedMessage ?: "Lỗi kết nối server")
            }
        }
    }

    fun setInventorySearchQuery(query: String) {
        _inventorySearchQuery.value = query
        _inventoryFilters.value = _inventoryFilters.value.copy(
            keyword = query.trim().takeIf { it.isNotEmpty() }
        )
        loadInventory()
    }

    fun setInventoryStockStatus(status: String) {
        _inventoryFilters.value = _inventoryFilters.value.copy(stockStatus = status)
        loadInventory()
    }

    fun applyInventoryFilter(
        warehouseId: Long?,
        categoryId: Long?,
        supplierId: Long?,
        sortBy: String,
        sortDirection: String,
        batchCode: String?,
        manufactureDateFrom: String?,
        manufactureDateTo: String?,
        expiryDateFrom: String?,
        expiryDateTo: String?
    ) {
        _inventoryFilters.value = _inventoryFilters.value.copy(
            warehouseId = warehouseId,
            categoryId = categoryId,
            supplierId = supplierId,
            batchCode = batchCode?.trim()?.takeIf(String::isNotEmpty),
            manufactureDateFrom = manufactureDateFrom?.trim()?.takeIf(String::isNotEmpty),
            manufactureDateTo = manufactureDateTo?.trim()?.takeIf(String::isNotEmpty),
            expiryDateFrom = expiryDateFrom?.trim()?.takeIf(String::isNotEmpty),
            expiryDateTo = expiryDateTo?.trim()?.takeIf(String::isNotEmpty),
            sortBy = sortBy,
            sortDirection = sortDirection
        )
        loadInventory()
    }

    fun nextInventoryPage() {
        if (hasMoreInventoryPages) {
            loadInventory(page = currentInventoryPage + 1)
        }
    }

    fun previousInventoryPage() {
        if (currentInventoryPage > 1) {
            loadInventory(page = currentInventoryPage - 1)
        }
    }
    
    fun goToInventoryPage(page: Int) {
        if (page in 1..totalInventoryPages) {
            loadInventory(page = page)
        }
    }

    fun updateReservedQuantity(
        inventoryId: Long,
        reservedQuantity: Int,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val result = repository.updateReservedQuantity(inventoryId, reservedQuantity)
                val detailState = _inventoryDetailUiState.value
                if (detailState is InventoryDetailUiState.Success) {
                    _inventoryDetailUiState.value = detailState.copy(
                        item = detailState.item.copy(
                            reservedQuantity = result.reservedQuantity,
                            availableQuantity = result.availableQuantity,
                            updatedAt = result.updatedAt
                        ),
                        relatedItems = detailState.relatedItems.map { related ->
                            if (related.inventoryId == result.inventoryId) {
                                related.copy(
                                    reservedQuantity = result.reservedQuantity,
                                    availableQuantity = result.availableQuantity,
                                    updatedAt = result.updatedAt
                                )
                            } else {
                                related
                            }
                        }
                    )
                }
                loadInventory(currentInventoryPage)
                onSuccess()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Lỗi kết nối server")
            }
        }
    }

    fun loadInventoryDetail(item: InventoryItem) {
        loadInventoryDetail(item, item.inventoryId, item.productId)
    }

    private fun loadInventoryDetail(
        inventoryItem: InventoryItem?,
        inventoryId: Long,
        productId: Long?
    ) {
        _inventoryDetailUiState.value = InventoryDetailUiState.Loading
        viewModelScope.launch {
            try {
                val detail = repository.getInventoryDetail(inventoryId)
                val related = repository.getInventoryByProduct(productId ?: detail.productId)
                val currentItem = inventoryItem?.copy(
                    productId = detail.productId,
                    imageUrl = detail.imageUrl,
                    sku = detail.sku,
                    productName = detail.productName,
                    barcode = detail.barcode,
                    categoryName = detail.categoryName,
                    unit = detail.unit,
                    warehouseId = detail.warehouseId,
                    warehouseName = detail.warehouseName,
                    batchCode = detail.batchCode,
                    noBatch = detail.noBatch,
                    expiryDate = detail.expiryDate,
                    manufactureDate = detail.manufactureDate,
                    updatedAt = detail.updatedAt,
                    expiryStatus = runCatching { ExpiryStatus.valueOf(detail.expiryStatus) }
                        .getOrDefault(ExpiryStatus.NONE),
                    stockQuantity = detail.stockQuantity,
                    reservedQuantity = detail.reservedQuantity,
                    availableQuantity = detail.availableQuantity
                ) ?: InventoryItem(
                    inventoryId = detail.inventoryId,
                    productId = detail.productId,
                    imageUrl = detail.imageUrl,
                    sku = detail.sku,
                    productName = detail.productName,
                    barcode = detail.barcode,
                    categoryName = detail.categoryName,
                    unit = detail.unit,
                    warehouseId = detail.warehouseId,
                    warehouseName = detail.warehouseName,
                    batchCode = detail.batchCode,
                    noBatch = detail.noBatch,
                    expiryDate = detail.expiryDate,
                    manufactureDate = detail.manufactureDate,
                    updatedAt = detail.updatedAt,
                    expiryStatus = runCatching { ExpiryStatus.valueOf(detail.expiryStatus) }
                        .getOrDefault(ExpiryStatus.NONE),
                    stockQuantity = detail.stockQuantity,
                    reservedQuantity = detail.reservedQuantity,
                    availableQuantity = detail.availableQuantity
                )
                _inventoryDetailUiState.value = InventoryDetailUiState.Success(
                    item = currentItem,
                    relatedItems = related.items,
                    productDetails = InventoryProductDetails(
                        barcode = detail.barcode,
                        categoryName = detail.categoryName,
                        supplierName = detail.supplierName,
                        isActive = detail.isActive,
                        minStock = detail.minStock,
                        maxStock = detail.maxStock
                    )
                )
            } catch (e: Exception) {
                _inventoryDetailUiState.value =
                    InventoryDetailUiState.Error(e.localizedMessage ?: "Không thể tải chi tiết tồn kho")
            }
        }
    }

    fun clearInventoryDetail() {
        _inventoryDetailUiState.value = InventoryDetailUiState.Idle
    }

    // ==================== Alert Methods (UC34-UC35) ====================

    fun loadAlerts() {
        viewModelScope.launch {
            _alertUiState.value = AlertUiState.Loading

            try {
                val filters = _alertFilters.value
                val lowStockAlerts = repository.getLowStockAlerts(
                    categoryId = filters.categoryId,
                    supplierId = filters.supplierId,
                    keyword = filters.keyword
                )
                val overStockAlerts = repository.getOverStockAlerts(
                    categoryId = filters.categoryId,
                    keyword = filters.keyword
                )
                val summary = repository.getAlertSummary(
                    categoryId = filters.categoryId,
                    supplierId = filters.supplierId,
                    keyword = filters.keyword
                )

                _alertUiState.value = AlertUiState.Success(
                    lowStockAlerts = lowStockAlerts,
                    overStockAlerts = overStockAlerts,
                    summary = summary
                )

                android.util.Log.d("InventoryVM", "✅ Loaded alerts: ${lowStockAlerts.size} low, ${overStockAlerts.size} over")
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "❌ Error loadAlerts: ${e.message}", e)
                _alertUiState.value = AlertUiState.Error(e.localizedMessage ?: "Lỗi kết nối server")
            }
        }
    }

    fun applyAlertFilters(categoryId: Long?, supplierId: Long?, keyword: String?) {
        _alertFilters.value = AlertFilters(
            categoryId = categoryId,
            supplierId = supplierId,
            keyword = keyword?.trim()?.takeIf { it.isNotEmpty() }
        )
        loadAlerts()
    }

    // ==================== Threshold Methods (UC33) ====================

    fun loadThresholds(
        filters: ThresholdFilters = _thresholdFilters.value,
        page: Int = currentThresholdPage
    ) {
        _thresholdFilters.value = filters
        viewModelScope.launch {
            _thresholdUiState.value = ThresholdUiState.Loading

            try {
                val response = repository.getProductThresholds(
                    filters.warehouseId,
                    filters.categoryId,
                    filters.keyword,
                    page = page
                )

                currentThresholdPage = response.page
                totalThresholdPages = response.totalPages
                _thresholdUiState.value = ThresholdUiState.Success(
                    products = response.items,
                    page = response.page,
                    totalPages = response.totalPages,
                    totalItems = response.totalItems
                )

                android.util.Log.d("InventoryVM", "✅ Loaded ${response.items.size} threshold products")
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "❌ Error loadThresholds: ${e.message}", e)
                _thresholdUiState.value = ThresholdUiState.Error(e.localizedMessage ?: "Lỗi kết nối server")
            }
        }
    }

    fun updateThreshold(
        productId: Long,
        minStock: Int,
        maxStock: Int,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.updateProductThresholds(productId, minStock, maxStock)
                loadThresholds()
                onSuccess()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Lỗi kết nối server")
            }
        }
    }

    // ==================== Stock Ledger Methods (UC36) ====================

    fun loadStockLedger(
        fromDate: String,
        toDate: String,
        warehouseId: Long? = null,
        categoryId: Long? = null,
        keyword: String? = null,
        page: Int = 1
    ) {
        viewModelScope.launch {
            _stockLedgerUiState.value = StockLedgerUiState.Loading

            try {
                val response = repository.getStockLedger(
                    fromDate = fromDate,
                    toDate = toDate,
                    warehouseId = warehouseId,
                    categoryId = categoryId,
                    keyword = keyword,
                    page = page,
                    size = 10
                )

                if (response != null) {
                    currentStockLedgerPage = page
                    totalStockLedgerPages = response.totalPages
                    
                    // Update exposed state for UI
                    _currentStockLedgerPageState.value = page
                    _totalStockLedgerPagesState.value = response.totalPages
                    
                    _stockLedgerUiState.value = StockLedgerUiState.Success(
                        entries = response.items,
                        total = response.total,
                        note = response.note,
                        page = response.page,
                        totalPages = response.totalPages,
                        totalItems = response.totalItems
                    )
                    android.util.Log.d("InventoryVM", "✅ Loaded ${response.items.size} stock ledger entries")
                } else {
                    _stockLedgerUiState.value = StockLedgerUiState.Error("Không thể tải sổ kho")
                }
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "❌ Error loadStockLedger: ${e.message}", e)
                _stockLedgerUiState.value = StockLedgerUiState.Error(e.localizedMessage ?: "Lỗi kết nối server")
            }
        }
    }
    
    fun nextStockLedgerPage(
        fromDate: String,
        toDate: String,
        warehouseId: Long? = null,
        categoryId: Long? = null,
        keyword: String? = null
    ) {
        if (currentStockLedgerPage < totalStockLedgerPages) {
            loadStockLedger(
                fromDate = fromDate,
                toDate = toDate,
                warehouseId = warehouseId,
                categoryId = categoryId,
                keyword = keyword,
                page = currentStockLedgerPage + 1
            )
        }
    }
    
    fun previousStockLedgerPage(
        fromDate: String,
        toDate: String,
        warehouseId: Long? = null,
        categoryId: Long? = null,
        keyword: String? = null
    ) {
        if (currentStockLedgerPage > 1) {
            loadStockLedger(
                fromDate = fromDate,
                toDate = toDate,
                warehouseId = warehouseId,
                categoryId = categoryId,
                keyword = keyword,
                page = currentStockLedgerPage - 1
            )
        }
    }
    
    fun goToStockLedgerPage(
        page: Int,
        fromDate: String,
        toDate: String,
        warehouseId: Long? = null,
        categoryId: Long? = null,
        keyword: String? = null
    ) {
        if (page in 1..totalStockLedgerPages) {
            loadStockLedger(
                fromDate = fromDate,
                toDate = toDate,
                warehouseId = warehouseId,
                categoryId = categoryId,
                keyword = keyword,
                page = page
            )
        }
    }

    // ==================== Valuation Methods (UC39) ====================

    fun loadValuation(
        page: Int = 1
    ) {
        viewModelScope.launch {
            _valuationUiState.value = ValuationUiState.Loading

            try {
                val response = repository.getValuation(
                    warehouseId = _valuationFilters.value.warehouseId,
                    categoryId = _valuationFilters.value.categoryId,
                    keyword = _valuationFilters.value.keyword,
                    page = page,
                    size = 10
                )
                val summary = repository.getValuationSummary(_valuationFilters.value.categoryId)

                currentValuationPage = page
                totalValuationPages = response.totalPages
                _currentValuationPageState.value = page
                _totalValuationPagesState.value = response.totalPages
                _valuationUiState.value = ValuationUiState.Success(
                    items = response.items,
                    total = summary.totalValue,
                    summary = summary,
                    page = response.page,
                    totalPages = response.totalPages
                )
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "❌ Error loadValuation: ${e.message}", e)
                _valuationUiState.value = ValuationUiState.Error(e.localizedMessage ?: "Lỗi kết nối server")
            }
        }
    }

    fun applyValuationFilters(filters: ValuationFilters) {
        _valuationFilters.value = filters.copy(keyword = filters.keyword?.trim()?.takeIf(String::isNotEmpty))
        loadValuation(page = 1)
    }

    fun resetValuationFilters() {
        _valuationFilters.value = ValuationFilters()
        currentValuationPage = 1
        totalValuationPages = 1
        _currentValuationPageState.value = 1
        _totalValuationPagesState.value = 1
        _valuationUiState.value = ValuationUiState.Loading
    }
    
    fun nextValuationPage() {
        if (currentValuationPage < totalValuationPages) {
            loadValuation(page = currentValuationPage + 1)
        }
    }
    
    fun previousValuationPage() {
        if (currentValuationPage > 1) {
            loadValuation(page = currentValuationPage - 1)
        }
    }
    
    fun goToValuationPage(page: Int) {
        if (page in 1..totalValuationPages) {
            loadValuation(page = page)
        }
    }

    // ==================== Transaction Methods (UC37-UC38) ====================

    fun applyTransactionFilters(filters: TransactionFilters) {
        _transactionFilters.value = filters
        currentTransactionPage = 1
        loadTransactionMovements()
    }

    fun loadImportTransactions(page: Int = 1) {
        viewModelScope.launch {
            _transactionImportsUiState.value = TransactionImportsUiState.Loading
            try {
                val response = repository.getImportTransactions(page = page)
                _transactionImportsUiState.value = TransactionImportsUiState.Success(
                    items = response.items,
                    page = response.page,
                    totalPages = response.totalPages,
                    totalItems = response.totalElements
                )
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "Error loading import transactions: ${e.message}", e)
                _transactionImportsUiState.value =
                    TransactionImportsUiState.Error(e.localizedMessage ?: "Không thể tải danh sách phiếu nhập")
            }
        }
    }

    fun loadTransactionMovements(page: Int = currentTransactionPage) {
        viewModelScope.launch {
            _transactionMovementsUiState.value = TransactionMovementsUiState.Loading
            try {
                val filters = _transactionFilters.value
                val response = repository.getTransactionMovements(
                    productId = filters.productId,
                    warehouseId = filters.warehouseId,
                    type = filters.type,
                    status = filters.status,
                    userId = filters.userId,
                    fromDate = filters.fromDate,
                    toDate = filters.toDate,
                    sortBy = filters.sortBy,
                    sortDir = filters.sortDir,
                    page = page
                )
                currentTransactionPage = response.page
                totalTransactionPages = response.totalPages
                _transactionMovementsUiState.value = TransactionMovementsUiState.Success(
                    items = response.items,
                    page = response.page,
                    totalPages = response.totalPages,
                    totalItems = response.totalItems
                )
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "Error loading transaction movements: ${e.message}", e)
                _transactionMovementsUiState.value =
                    TransactionMovementsUiState.Error(e.localizedMessage ?: "Không thể tải lịch sử biến động")
            }
        }
    }

    fun loadTransactionDetail(transactionId: Long) {
        viewModelScope.launch {
            _transactionDetailUiState.value = TransactionDetailUiState.Loading
            try {
                _transactionDetailUiState.value = TransactionDetailUiState.Success(
                    repository.getTransactionDetail(transactionId)
                )
            } catch (e: Exception) {
                android.util.Log.e("InventoryVM", "Error loading transaction detail: ${e.message}", e)
                _transactionDetailUiState.value =
                    TransactionDetailUiState.Error(e.localizedMessage ?: "Không thể tải chi tiết phiếu")
            }
        }
    }

    suspend fun fetchTransactionDetail(transactionId: Long): TransactionDetail =
        repository.getTransactionDetail(transactionId)

    fun createTransaction(
        request: CreateTransactionRequest,
        onSuccess: (TransactionDetail) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val detail = repository.createTransaction(request)
                onSuccess(detail)
                loadTransactionMovements()
                loadImportTransactions()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Không thể tạo phiếu")
            }
        }
    }

    fun updateTransaction(
        transactionId: Long,
        request: UpdateTransactionRequest,
        onSuccess: (TransactionDetail) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val detail = repository.updateTransaction(transactionId, request)
                _transactionDetailUiState.value = TransactionDetailUiState.Success(detail)
                onSuccess(detail)
                loadTransactionMovements()
                loadImportTransactions()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Không thể cập nhật phiếu")
            }
        }
    }

    fun submitTransaction(
        transactionId: Long,
        onSuccess: (TransactionDetail) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val detail = repository.submitTransaction(transactionId)
                _transactionDetailUiState.value = TransactionDetailUiState.Success(detail)
                onSuccess(detail)
                loadTransactionMovements()
                loadImportTransactions()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Không thể gửi duyệt phiếu")
            }
        }
    }

    fun approveTransaction(
        transactionId: Long,
        onSuccess: (TransactionDetail) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val detail = repository.approveTransaction(transactionId)
                _transactionDetailUiState.value = TransactionDetailUiState.Success(detail)
                onSuccess(detail)
                loadTransactionMovements()
                loadImportTransactions()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Không thể phê duyệt phiếu")
            }
        }
    }

    fun rejectTransaction(
        transactionId: Long,
        reason: String,
        onSuccess: (TransactionDetail) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val detail = repository.rejectTransaction(transactionId, reason)
                _transactionDetailUiState.value = TransactionDetailUiState.Success(detail)
                onSuccess(detail)
                loadTransactionMovements()
                loadImportTransactions()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Không thể từ chối phiếu")
            }
        }
    }

    fun confirmTransaction(
        transactionId: Long,
        onSuccess: (TransactionDetail) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val detail = repository.confirmTransaction(transactionId)
                _transactionDetailUiState.value = TransactionDetailUiState.Success(detail)
                onSuccess(detail)
                loadTransactionMovements()
                loadImportTransactions()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Không thể xác nhận nhập kho")
            }
        }
    }

    fun cancelTransaction(
        transactionId: Long,
        onSuccess: (TransactionDetail) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val detail = repository.cancelTransaction(transactionId)
                _transactionDetailUiState.value = TransactionDetailUiState.Success(detail)
                onSuccess(detail)
                loadTransactionMovements()
                loadImportTransactions()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Không thể hủy phiếu")
            }
        }
    }

    suspend fun fetchInventoryFilterOptions() = repository.getInventoryFilterOptions()

    suspend fun fetchProducts(): List<InventoryItem> {
        return try {
            repository.getInventory(size = 100).items
        } catch (e: Exception) {
            emptyList()
        }
    }
}
