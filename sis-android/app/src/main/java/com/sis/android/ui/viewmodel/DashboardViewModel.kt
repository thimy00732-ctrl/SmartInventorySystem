package com.sis.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sis.android.data.model.DashboardResponse
import com.sis.android.data.repository.DashboardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface DashboardUiState {
    data object Loading : DashboardUiState
    data class Success(val data: DashboardResponse) : DashboardUiState
    data class Error(val message: String) : DashboardUiState
}

class DashboardViewModel(
    private val repository: DashboardRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _warehouseId = MutableStateFlow<Long?>(null)
    val warehouseId: StateFlow<Long?> = _warehouseId.asStateFlow()

    private val _categoryId = MutableStateFlow<Long?>(null)
    val categoryId: StateFlow<Long?> = _categoryId.asStateFlow()

    private val _dateRange = MutableStateFlow(DashboardDateRange.LAST_30_DAYS)
    val dateRange: StateFlow<DashboardDateRange> = _dateRange.asStateFlow()

    init {
        load()
    }

    fun selectWarehouse(warehouseId: Long?) {
        _warehouseId.value = warehouseId
        load()
    }

    fun selectCategory(categoryId: Long?) {
        _categoryId.value = categoryId
        load()
    }

    fun selectDateRange(range: DashboardDateRange) {
        _dateRange.value = range
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = DashboardUiState.Loading
            try {
                val today = LocalDate.now()
                val fromDate = when (_dateRange.value) {
                    DashboardDateRange.TODAY -> today
                    DashboardDateRange.LAST_7_DAYS -> today.minusDays(6)
                    DashboardDateRange.LAST_30_DAYS -> today.minusDays(29)
                }
                val data = repository.getDashboard(
                    warehouseId = _warehouseId.value,
                    categoryId = _categoryId.value,
                    fromDate = fromDate.toString(),
                    toDate = today.toString()
                )
                _uiState.value = DashboardUiState.Success(data)
            } catch (exception: Exception) {
                _uiState.value = DashboardUiState.Error(
                    exception.localizedMessage ?: "Không thể tải dữ liệu Dashboard."
                )
            }
        }
    }
}

enum class DashboardDateRange(val label: String) {
    TODAY("Hôm nay"),
    LAST_7_DAYS("7 ngày qua"),
    LAST_30_DAYS("30 ngày qua")
}
