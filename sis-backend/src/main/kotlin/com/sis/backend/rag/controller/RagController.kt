package com.sis.backend.rag.controller

import com.sis.backend.rag.dto.RagQueryRequest
import com.sis.backend.rag.dto.RagUpload
import com.sis.backend.rag.dto.CreateRagChatSessionRequest
import com.sis.backend.rag.dto.RenameRagChatSessionRequest
import com.sis.backend.rag.dto.UpdateRagDocumentRequest
import com.sis.backend.rag.repository.RagProxyResponse
import com.sis.backend.rag.service.RagProxyService

class RagController(
    private val service: RagProxyService
) {
    suspend fun listDocuments(role: String): RagProxyResponse =
        service.listDocuments(role)

    suspend fun getDocument(documentId: Long, role: String): RagProxyResponse =
        service.getDocument(documentId, role)

    suspend fun query(
        request: RagQueryRequest,
        role: String,
        userId: String
    ): RagProxyResponse = service.query(request, role, userId)

    suspend fun listChatSessions(userId: String): RagProxyResponse =
        service.listChatSessions(userId)

    suspend fun getChatSession(
        sessionId: String,
        userId: String
    ): RagProxyResponse = service.getChatSession(sessionId, userId)

    suspend fun createChatSession(
        request: CreateRagChatSessionRequest,
        userId: String,
        role: String
    ): RagProxyResponse = service.createChatSession(request, userId, role)

    suspend fun renameChatSession(
        sessionId: String,
        userId: String,
        request: RenameRagChatSessionRequest
    ): RagProxyResponse = service.renameChatSession(sessionId, userId, request)

    suspend fun deleteChatSession(
        sessionId: String,
        userId: String
    ): RagProxyResponse = service.deleteChatSession(sessionId, userId)

    suspend fun deleteAllChatSessions(userId: String): RagProxyResponse =
        service.deleteAllChatSessions(userId)

    suspend fun uploadDocument(upload: RagUpload, userId: String): RagProxyResponse =
        service.uploadDocument(upload, userId)

    suspend fun updateDocument(
        documentId: Long,
        request: UpdateRagDocumentRequest
    ): RagProxyResponse = service.updateDocument(documentId, request)

    suspend fun replaceDocumentContent(
        documentId: Long,
        upload: RagUpload,
        userId: String
    ): RagProxyResponse = service.replaceDocumentContent(documentId, upload, userId)

    suspend fun deleteDocument(
        documentId: Long,
        hardDelete: Boolean
    ): RagProxyResponse = service.deleteDocument(documentId, hardDelete)
}
