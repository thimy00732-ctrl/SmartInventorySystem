package com.sis.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sis.android.data.model.Stocktake
import com.sis.android.data.model.StocktakeCandidate
import com.sis.android.data.model.StocktakeScanResponse
import com.sis.android.data.model.WarehouseOption
import com.sis.android.data.repository.StocktakeRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import retrofit2.HttpException

data class StocktakeListUiState(
    val isLoading: Boolean = true,
    val items: List<Stocktake> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val totalItems: Long = 0,
    val errorMessage: String? = null,
    val warehouses: List<WarehouseOption> = emptyList(),
    val isLoadingWarehouses: Boolean = false,
    val warehouseErrorMessage: String? = null,
    val isCreating: Boolean = false,
    val createErrorMessage: String? = null
)

data class StocktakeDetailUiState(
    val isLoading: Boolean = true,
    val stocktake: Stocktake? = null,
    val errorMessage: String? = null,
    val candidates: List<StocktakeCandidate> = emptyList(),
    val isLoadingCandidates: Boolean = false,
    val candidateErrorMessage: String? = null,
    val pendingCandidates: List<StocktakeCandidate> = emptyList(),
    val isRunningAction: Boolean = false,
    val actionErrorMessage: String? = null,
    val successMessage: String? = null
)

sealed interface StocktakeEvent {
    data class OpenStocktake(val stocktakeId: Long) : StocktakeEvent
}

class StocktakeViewModel(
    private val repository: StocktakeRepository
) : ViewModel() {
    private val _listState = MutableStateFlow(StocktakeListUiState())
    val listState: StateFlow<StocktakeListUiState> = _listState.asStateFlow()

    private val _detailState = MutableStateFlow(StocktakeDetailUiState())
    val detailState: StateFlow<StocktakeDetailUiState> = _detailState.asStateFlow()

    private val _events = MutableSharedFlow<StocktakeEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<StocktakeEvent> = _events.asSharedFlow()

    private var selectedWarehouseId: Long? = null
    private var selectedStatus: String? = null

    fun loadWarehouses() {
        viewModelScope.launch {
            _listState.update {
                it.copy(isLoadingWarehouses = true, warehouseErrorMessage = null)
            }
            try {
                val warehouses = repository.getWarehouses()
                _listState.update {
                    it.copy(
                        warehouses = warehouses,
                        isLoadingWarehouses = false,
                        warehouseErrorMessage = null
                    )
                }
            } catch (error: Exception) {
                _listState.update {
                    it.copy(
                        isLoadingWarehouses = false,
                        warehouseErrorMessage = error.toDisplayMessage("Không tải được danh sách kho.")
                    )
                }
            }
        }
    }

    fun loadStocktakes(
        warehouseId: Long? = selectedWarehouseId,
        status: String? = selectedStatus,
        page: Int = 1
    ) {
        selectedWarehouseId = warehouseId
        selectedStatus = status
        viewModelScope.launch {
            _listState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val response = repository.getStocktakes(warehouseId, status, page)
                _listState.update {
                    it.copy(
                        isLoading = false,
                        items = response.items,
                        page = response.page,
                        totalPages = response.totalPages.coerceAtLeast(1),
                        totalItems = response.totalItems,
                        errorMessage = null
                    )
                }
            } catch (error: Exception) {
                _listState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.toDisplayMessage("Không tải được lịch sử kiểm kê.")
                    )
                }
            }
        }
    }

    fun createStocktake(warehouseId: Long, note: String?) {
        viewModelScope.launch {
            _listState.update {
                it.copy(isCreating = true, createErrorMessage = null)
            }
            try {
                val created = repository.createStocktake(warehouseId, note)
                _listState.update { it.copy(isCreating = false) }
                _events.emit(StocktakeEvent.OpenStocktake(created.transactionId))
                loadStocktakes(page = 1)
            } catch (error: Exception) {
                _listState.update {
                    it.copy(
                        isCreating = false,
                        createErrorMessage = error.toDisplayMessage("Không tạo được phiếu kiểm kê.")
                    )
                }
            }
        }
    }

    fun loadStocktake(stocktakeId: Long) {
        viewModelScope.launch {
            _detailState.value = StocktakeDetailUiState(isLoading = true)
            try {
                val stocktake = repository.getStocktake(stocktakeId)
                _detailState.update {
                    it.copy(isLoading = false, stocktake = stocktake, errorMessage = null)
                }
            } catch (error: Exception) {
                _detailState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.toDisplayMessage("Không tải được chi tiết phiếu kiểm kê.")
                    )
                }
            }
        }
    }

    fun loadCandidates(stocktakeId: Long) {
        viewModelScope.launch {
            _detailState.update {
                it.copy(isLoadingCandidates = true, candidateErrorMessage = null)
            }
            try {
                val candidates = repository.getCandidates(stocktakeId)
                _detailState.update {
                    it.copy(
                        candidates = candidates,
                        isLoadingCandidates = false,
                        candidateErrorMessage = null
                    )
                }
            } catch (error: Exception) {
                _detailState.update {
                    it.copy(
                        isLoadingCandidates = false,
                        candidateErrorMessage = error.toDisplayMessage("Không tải được danh sách lô.")
                    )
                }
            }
        }
    }

    fun addCandidate(stocktakeId: Long, candidate: StocktakeCandidate) {
        runDetailAction(stocktakeId, "Đã thêm sản phẩm vào phiếu.") {
            repository.addItem(stocktakeId, candidate.productId, candidate.batchCode.orEmpty())
        }
    }

    fun scanCode(stocktakeId: Long, code: String, batchCode: String? = null) {
        viewModelScope.launch {
            _detailState.update {
                it.copy(
                    isRunningAction = true,
                    actionErrorMessage = null,
                    successMessage = null,
                    pendingCandidates = emptyList()
                )
            }
            try {
                val result: StocktakeScanResponse = repository.scan(stocktakeId, code, batchCode)
                if (result.candidates.isNotEmpty()) {
                    _detailState.update {
                        it.copy(
                            isRunningAction = false,
                            pendingCandidates = result.candidates
                        )
                    }
                } else {
                    refreshDetailAfterAction(stocktakeId, "Đã quét và thêm sản phẩm vào phiếu.")
                }
            } catch (error: Exception) {
                _detailState.update {
                    it.copy(
                        isRunningAction = false,
                        actionErrorMessage = error.toDisplayMessage("Không xử lý được mã quét.")
                    )
                }
            }
        }
    }

    fun addScannedCandidate(stocktakeId: Long, candidate: StocktakeCandidate) {
        _detailState.update { it.copy(pendingCandidates = emptyList()) }
        runDetailAction(stocktakeId, "Đã thêm lô ${candidate.displayBatch} vào phiếu.") {
            repository.addItem(stocktakeId, candidate.productId, candidate.batchCode.orEmpty())
        }
    }

    fun dismissPendingCandidates() {
        _detailState.update { it.copy(pendingCandidates = emptyList()) }
    }

    fun recordCount(stocktakeId: Long, detailId: Long, actualQuantity: Int) {
        runDetailAction(stocktakeId, "Đã lưu số lượng thực tế.") {
            repository.recordCount(stocktakeId, detailId, actualQuantity)
        }
    }

    fun submit(stocktakeId: Long) {
        runDetailAction(stocktakeId, "Phiếu đã được gửi chờ duyệt.") {
            repository.submit(stocktakeId)
        }
    }

    fun approve(stocktakeId: Long) {
        runDetailAction(stocktakeId, "Đã duyệt phiếu kiểm kê.") {
            repository.approve(stocktakeId)
        }
    }

    fun reject(stocktakeId: Long, reason: String) {
        runDetailAction(stocktakeId, "Đã từ chối phiếu kiểm kê.") {
            repository.reject(stocktakeId, reason)
        }
    }

    fun apply(stocktakeId: Long) {
        runDetailAction(stocktakeId, "Đã áp dụng chênh lệch vào tồn kho.") {
            repository.apply(stocktakeId)
        }
    }

    fun clearMessages() {
        _detailState.update { it.copy(actionErrorMessage = null, successMessage = null) }
        _listState.update { it.copy(createErrorMessage = null) }
    }

    private fun runDetailAction(
        stocktakeId: Long,
        successMessage: String,
        action: suspend () -> Any
    ) {
        viewModelScope.launch {
            _detailState.update {
                it.copy(
                    isRunningAction = true,
                    actionErrorMessage = null,
                    successMessage = null
                )
            }
            try {
                action()
                refreshDetailAfterAction(stocktakeId, successMessage)
            } catch (error: Exception) {
                _detailState.update {
                    it.copy(
                        isRunningAction = false,
                        actionErrorMessage = error.toDisplayMessage("Không thực hiện được thao tác.")
                    )
                }
            }
        }
    }

    private suspend fun refreshDetailAfterAction(stocktakeId: Long, successMessage: String) {
        val refreshed = repository.getStocktake(stocktakeId)
        _detailState.update {
            it.copy(
                isLoading = false,
                stocktake = refreshed,
                isRunningAction = false,
                actionErrorMessage = null,
                successMessage = successMessage,
                candidates = emptyList(),
                candidateErrorMessage = null
            )
        }
        loadStocktakes(page = _listState.value.page)
    }

    private fun Throwable.toDisplayMessage(fallback: String): String {
        val responseBody = (this as? HttpException)?.response()?.errorBody()?.string()
        val apiMessage = responseBody?.let { body ->
            runCatching {
                JSONObject(body).optString("message").takeIf(String::isNotBlank)
            }.getOrNull()
        }
        return apiMessage ?: localizedMessage?.takeIf(String::isNotBlank) ?: fallback
    }
}
