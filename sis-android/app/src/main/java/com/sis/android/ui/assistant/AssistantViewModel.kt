package com.sis.android.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sis.android.data.model.RagChatMessage
import com.sis.android.data.model.RagChatSession
import com.sis.android.data.model.RagDocument
import com.sis.android.data.model.RagQueryRequest
import com.sis.android.data.model.RagSource
import com.sis.android.data.remote.ApiService
import com.sis.android.data.repository.RagRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssistantMessage(
    val question: String,
    val answer: String? = null,
    val sources: List<RagSource> = emptyList()
)

data class AssistantUiState(
    val sessionId: String? = null,
    val messages: List<AssistantMessage> = emptyList(),
    val chatSessions: List<RagChatSession> = emptyList(),
    val documents: List<RagDocument> = emptyList(),
    val selectedDocumentId: Long? = null,
    val isDocumentsLoading: Boolean = false,
    val isHistoryLoading: Boolean = false,
    val isHistoryActionBusy: Boolean = false,
    val isCreatingSession: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val documentsError: String? = null,
    val historyError: String? = null
)

class AssistantViewModel(
    private val repository: RagRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    fun resetForAccountChange() {
        _uiState.value = AssistantUiState()
    }

    fun loadDocuments() {
        if (_uiState.value.isDocumentsLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDocumentsLoading = true, documentsError = null) }
            try {
                val documents = repository.getDocuments()
                    .filter { it.isActive == 1 && it.processingStatus == "COMPLETED" }
                _uiState.update {
                    it.copy(documents = documents, isDocumentsLoading = false)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isDocumentsLoading = false,
                        documentsError = exception.message ?: "Không thể tải danh sách tài liệu."
                    )
                }
            }
        }
    }

    fun selectDocument(documentId: Long?) {
        _uiState.update { it.copy(selectedDocumentId = documentId) }
    }

    fun loadChatSessions() {
        if (_uiState.value.isHistoryLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isHistoryLoading = true, historyError = null) }
            try {
                val sessions = repository.getChatSessions()
                _uiState.update {
                    it.copy(chatSessions = sessions, isHistoryLoading = false)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isHistoryLoading = false,
                        historyError = exception.message ?: "Không thể tải lịch sử trò chuyện."
                    )
                }
            }
        }
    }

    fun openChatSession(sessionId: String) {
        if (_uiState.value.isHistoryLoading ||
            _uiState.value.isLoading ||
            _uiState.value.isCreatingSession
        ) return
        viewModelScope.launch {
            _uiState.update { it.copy(isHistoryLoading = true, historyError = null) }
            try {
                val history = repository.getChatSession(sessionId)
                _uiState.update {
                    it.copy(
                        sessionId = history.sessionId,
                        messages = history.messages.toAssistantMessages(),
                        isHistoryLoading = false,
                        error = null
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isHistoryLoading = false,
                        historyError = exception.message ?: "Không thể mở phiên chat."
                    )
                }
            }
        }
    }

    fun renameChatSession(sessionId: String, title: String) {
        val cleanTitle = title.trim()
        if (_uiState.value.isHistoryActionBusy) return
        if (cleanTitle.isEmpty() || cleanTitle.length > 80) {
            _uiState.update {
                it.copy(historyError = "Tên phiên chat phải có từ 1 đến 80 ký tự.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isHistoryActionBusy = true, historyError = null) }
            try {
                val renamed = repository.renameChatSession(sessionId, cleanTitle)
                _uiState.update { state ->
                    state.copy(
                        chatSessions = state.chatSessions.map {
                            if (it.sessionId == renamed.sessionId) renamed else it
                        },
                        isHistoryActionBusy = false
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isHistoryActionBusy = false,
                        historyError = exception.message ?: "Không thể đổi tên phiên chat."
                    )
                }
            }
        }
    }

    fun deleteChatSession(sessionId: String) {
        if (_uiState.value.isHistoryActionBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isHistoryActionBusy = true, historyError = null) }
            try {
                repository.deleteChatSession(sessionId)
                _uiState.update { state ->
                    if (state.sessionId == sessionId) {
                        state.copy(
                            sessionId = null,
                            messages = emptyList(),
                            chatSessions = state.chatSessions.filterNot {
                                it.sessionId == sessionId
                            },
                            isHistoryActionBusy = false
                        )
                    } else {
                        state.copy(
                            chatSessions = state.chatSessions.filterNot {
                                it.sessionId == sessionId
                            },
                            isHistoryActionBusy = false
                        )
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isHistoryActionBusy = false,
                        historyError = exception.message ?: "Không thể xóa phiên chat."
                    )
                }
            }
        }
    }

    fun deleteAllChatSessions() {
        if (_uiState.value.isHistoryActionBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isHistoryActionBusy = true, historyError = null) }
            try {
                repository.deleteAllChatSessions()
                _uiState.update {
                    it.copy(
                        sessionId = null,
                        messages = emptyList(),
                        chatSessions = emptyList(),
                        isHistoryActionBusy = false
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isHistoryActionBusy = false,
                        historyError = exception.message ?: "Không thể xóa lịch sử trò chuyện."
                    )
                }
            }
        }
    }

    fun submitQuestion(question: String) {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty() ||
            _uiState.value.isLoading ||
            _uiState.value.isCreatingSession
        ) return
        val selectedDocumentId = _uiState.value.selectedDocumentId
        val sessionId = _uiState.value.sessionId

        _uiState.update {
            it.copy(
                messages = it.messages + AssistantMessage(question = cleanQuestion),
                isLoading = true,
                error = null
            )
        }

        viewModelScope.launch {
            try {
                val response = repository.query(
                    RagQueryRequest(
                        question = cleanQuestion,
                        sessionId = sessionId,
                        documentId = selectedDocumentId
                    )
                )
                _uiState.update { state ->
                    state.copy(
                        sessionId = response.sessionId,
                        messages = state.messages.dropLast(1) + AssistantMessage(
                            question = cleanQuestion,
                            answer = response.answer,
                            sources = response.sources
                        ),
                        isLoading = false
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.dropLast(1),
                        isLoading = false,
                        error = exception.message ?: "Không thể kết nối trợ lý AI."
                    )
                }
            }
        }
    }

    fun startNewChat() {
        if (_uiState.value.isLoading || _uiState.value.isCreatingSession) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingSession = true, error = null) }
            try {
                val session = repository.createChatSession()
                _uiState.update { state ->
                    state.copy(
                        sessionId = session.sessionId,
                        messages = emptyList(),
                        chatSessions = listOf(session) +
                            state.chatSessions.filterNot { it.sessionId == session.sessionId },
                        isCreatingSession = false
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isCreatingSession = false,
                        error = exception.message ?: "Không thể tạo phiên chat mới."
                    )
                }
            }
        }
    }

    private fun List<RagChatMessage>.toAssistantMessages(): List<AssistantMessage> {
        val result = mutableListOf<AssistantMessage>()
        var pendingQuestion: String? = null
        forEach { message ->
            when (message.sender.uppercase()) {
                "USER" -> {
                    pendingQuestion?.let { result.add(AssistantMessage(question = it)) }
                    pendingQuestion = message.content
                }
                "ASSISTANT" -> {
                    val question = pendingQuestion
                    if (question != null) {
                        result.add(
                            AssistantMessage(
                                question = question,
                                answer = message.content,
                                sources = message.sources
                            )
                        )
                        pendingQuestion = null
                    } else {
                        result.add(
                            AssistantMessage(
                                question = "",
                                answer = message.content,
                                sources = message.sources
                            )
                        )
                    }
                }
            }
        }
        pendingQuestion?.let { result.add(AssistantMessage(question = it)) }
        return result
    }

    class Factory(
        private val apiService: ApiService
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(AssistantViewModel::class.java))
            return modelClass.cast(AssistantViewModel(RagRepository(apiService)))
        }
    }
}
