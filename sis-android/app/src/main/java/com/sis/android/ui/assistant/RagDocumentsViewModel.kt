package com.sis.android.ui.assistant

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sis.android.data.model.RagDocument
import com.sis.android.data.model.RagDocumentDetail
import com.sis.android.data.model.UpdateRagDocumentRequest
import com.sis.android.data.remote.ApiService
import com.sis.android.data.repository.RagRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RagDocumentsUiState(
    val documents: List<RagDocument> = emptyList(),
    val selectedDocument: RagDocumentDetail? = null,
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

class RagDocumentsViewModel(
    private val repository: RagRepository,
    private val contentResolver: ContentResolver
) : ViewModel() {
    private val _uiState = MutableStateFlow(RagDocumentsUiState())
    val uiState: StateFlow<RagDocumentsUiState> = _uiState.asStateFlow()

    fun loadDocuments() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val documents = repository.getDocuments()
                _uiState.update { it.copy(documents = documents, isLoading = false) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = exception.message ?: "Không thể tải danh sách tài liệu."
                    )
                }
            }
        }
    }

    fun showDocument(documentId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, selectedDocument = null) }
            try {
                val document = repository.getDocument(documentId)
                _uiState.update { it.copy(isBusy = false, selectedDocument = document) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        error = exception.message ?: "Không thể tải thông tin tài liệu."
                    )
                }
            }
        }
    }

    fun closeDocumentDetails() {
        _uiState.update { it.copy(selectedDocument = null) }
    }

    fun updateMetadata(
        documentId: Long,
        title: String,
        category: String,
        allowedRoles: String
    ) {
        performAction("Đã cập nhật metadata.") {
            repository.updateDocument(
                documentId,
                UpdateRagDocumentRequest(
                    title = title.trim(),
                    category = category,
                    allowedRoles = allowedRoles
                )
            )
        }
    }

    fun uploadDocument(
        uri: Uri,
        title: String,
        category: String,
        allowedRoles: String
    ) {
        performAction("Đã tải tài liệu lên.") {
            val (fileName, bytes) = readPdf(uri)
            repository.uploadDocument(fileName, bytes, title, category, allowedRoles)
        }
    }

    fun replaceDocumentContent(uri: Uri, document: RagDocumentDetail) {
        performAction("Đã thay PDF và nạp lại nội dung tài liệu.") {
            val (fileName, bytes) = readPdf(uri)
            repository.replaceDocumentContent(
                documentId = document.id,
                fileName = fileName,
                content = bytes,
                title = document.title,
                category = document.category,
                allowedRoles = document.allowedRoles.toRoleCsv()
            )
        }
    }

    fun setDocumentActive(documentId: Long, active: Boolean) {
        performAction(if (active) "Đã kích hoạt tài liệu." else "Đã ngừng sử dụng tài liệu.") {
            repository.setDocumentActive(documentId, active)
        }
    }

    fun deleteDocumentPermanently(documentId: Long) {
        performAction("Đã xóa tài liệu và PDF gốc.") {
            repository.deleteDocumentPermanently(documentId)
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(error = null, message = null) }
    }

    private fun performAction(successMessage: String, action: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                action()
                val documents = repository.getDocuments()
                val selectedId = _uiState.value.selectedDocument?.id
                val selected = selectedId?.let { repository.getDocument(it) }
                _uiState.update {
                    it.copy(
                        documents = documents,
                        selectedDocument = selected,
                        isBusy = false,
                        message = successMessage
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val actionError = exception.message ?: "Không thể hoàn tất thao tác."
                try {
                    val documents = repository.getDocuments()
                    _uiState.update {
                        it.copy(
                            documents = documents,
                            isBusy = false,
                            error = actionError,
                            message = null
                        )
                    }
                } catch (refreshException: CancellationException) {
                    throw refreshException
                } catch (refreshException: Exception) {
                    val refreshError = refreshException.message
                        ?: "Không thể tải lại danh sách tài liệu."
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            error = "$actionError\n$refreshError",
                            message = null
                        )
                    }
                }
            }
        }
    }

    private suspend fun readPdf(uri: Uri): Pair<String, ByteArray> =
        withContext(Dispatchers.IO) {
            val fileName = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
            }?.takeIf(String::isNotBlank) ?: "document.pdf"

            if (!fileName.endsWith(".pdf", ignoreCase = true)) {
                throw IllegalArgumentException("Chỉ hỗ trợ file định dạng .pdf.")
            }
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Không thể đọc file PDF đã chọn.")
            if (bytes.isEmpty()) throw IllegalArgumentException("File PDF không có dữ liệu.")
            fileName to bytes
        }

    private fun String?.toRoleCsv(): String {
        val matchedRoles = listOf("ADMIN", "WAREHOUSE_STAFF")
            .filter { this?.contains("\"$it\"") == true }
        return matchedRoles.joinToString(",").ifBlank { "ADMIN" }
    }

    class Factory(
        private val apiService: ApiService,
        private val contentResolver: ContentResolver
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(RagDocumentsViewModel::class.java))
            return modelClass.cast(
                RagDocumentsViewModel(RagRepository(apiService), contentResolver)
            )
        }
    }
}
