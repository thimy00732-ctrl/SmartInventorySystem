package com.sis.backend.rag.dto

import kotlinx.serialization.Serializable

@Serializable
data class RagQueryRequest(
    val question: String,
    val sessionId: String? = null,
    val topK: Int = 5,
    val documentId: Long? = null
)

@Serializable
data class RagForwardQueryRequest(
    val question: String,
    val role: String,
    val sessionId: String? = null,
    val topK: Int,
    val userId: String,
    val documentId: Long? = null
)

@Serializable
data class CreateRagChatSessionRequest(
    val title: String? = null
)

@Serializable
data class RenameRagChatSessionRequest(
    val title: String
)

@Serializable
data class UpdateRagDocumentRequest(
    val title: String? = null,
    val category: String? = null,
    val allowedRoles: String? = null,
    val isActive: Boolean? = null
)

data class RagUpload(
    val fileName: String,
    val content: ByteArray,
    val allowedRoles: String? = null,
    val category: String? = null,
    val title: String? = null
)
