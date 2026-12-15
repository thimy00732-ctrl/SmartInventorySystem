package com.sis.backend.rag.service

import com.sis.backend.rag.dto.RagForwardQueryRequest
import com.sis.backend.rag.dto.RagQueryRequest
import com.sis.backend.rag.dto.RagUpload
import com.sis.backend.rag.dto.CreateRagChatSessionRequest
import com.sis.backend.rag.dto.RenameRagChatSessionRequest
import com.sis.backend.rag.dto.UpdateRagDocumentRequest
import com.sis.backend.rag.repository.RagProxyRepository
import com.sis.backend.rag.repository.RagProxyResponse

class RagProxyService(
    private val repository: RagProxyRepository
) {
    suspend fun listDocuments(role: String): RagProxyResponse =
        repository.listDocuments(role)

    suspend fun getDocument(documentId: Long, role: String): RagProxyResponse =
        repository.getDocument(documentId, role)

    suspend fun query(
        request: RagQueryRequest,
        role: String,
        userId: String
    ): RagProxyResponse = repository.query(
        RagForwardQueryRequest(
            question = request.question.trim(),
            role = role,
            sessionId = request.sessionId?.trim()?.takeIf(String::isNotEmpty),
            topK = request.topK.coerceIn(1, 15),
            userId = userId,
            documentId = request.documentId
        )
    )

    suspend fun listChatSessions(userId: String): RagProxyResponse =
        repository.listChatSessions(userId)

    suspend fun getChatSession(sessionId: String, userId: String): RagProxyResponse =
        repository.getChatSession(sessionId, userId)

    suspend fun createChatSession(
        request: CreateRagChatSessionRequest,
        userId: String,
        role: String
    ): RagProxyResponse = repository.createChatSession(request, userId, role)

    suspend fun renameChatSession(
        sessionId: String,
        userId: String,
        request: RenameRagChatSessionRequest
    ): RagProxyResponse = repository.renameChatSession(sessionId, userId, request)

    suspend fun deleteChatSession(sessionId: String, userId: String): RagProxyResponse =
        repository.deleteChatSession(sessionId, userId)

    suspend fun deleteAllChatSessions(userId: String): RagProxyResponse =
        repository.deleteAllChatSessions(userId)

    suspend fun uploadDocument(
        upload: RagUpload,
        userId: String
    ): RagProxyResponse = repository.uploadDocument(upload, userId)

    suspend fun replaceDocumentContent(
        documentId: Long,
        upload: RagUpload,
        userId: String
    ): RagProxyResponse = repository.replaceDocumentContent(documentId, upload, userId)

    suspend fun updateDocument(
        documentId: Long,
        request: UpdateRagDocumentRequest
    ): RagProxyResponse = repository.updateDocument(documentId, request)

    suspend fun deleteDocument(
        documentId: Long,
        hardDelete: Boolean
    ): RagProxyResponse = repository.deleteDocument(documentId, hardDelete)
}
