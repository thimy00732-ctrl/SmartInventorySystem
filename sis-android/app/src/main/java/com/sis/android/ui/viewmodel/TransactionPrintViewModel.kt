package com.sis.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sis.android.data.model.TransactionPrintData
import com.sis.android.data.repository.TransactionPrintRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import retrofit2.HttpException

sealed interface TransactionPrintUiState {
    data object Loading : TransactionPrintUiState
    data class Success(val data: TransactionPrintData) : TransactionPrintUiState
    data class Error(val message: String) : TransactionPrintUiState
}

class TransactionPrintViewModel(
    private val repository: TransactionPrintRepository
) : ViewModel() {
    private val _state = MutableStateFlow<TransactionPrintUiState>(TransactionPrintUiState.Loading)
    val state: StateFlow<TransactionPrintUiState> = _state.asStateFlow()

    fun load(transactionId: Long) {
        viewModelScope.launch {
            _state.value = TransactionPrintUiState.Loading
            try {
                _state.value = TransactionPrintUiState.Success(
                    repository.getPrintData(transactionId)
                )
            } catch (error: Exception) {
                val responseBody = (error as? HttpException)?.response()?.errorBody()?.string()
                val apiMessage = responseBody?.let { body ->
                    runCatching {
                        JSONObject(body).optString("message").takeIf(String::isNotBlank)
                    }.getOrNull()
                }
                _state.value = TransactionPrintUiState.Error(
                    apiMessage ?: error.localizedMessage ?: "Không tải được dữ liệu in phiếu."
                )
            }
        }
    }
}
