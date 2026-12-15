package com.sis.android.data.model

import com.google.gson.annotations.SerializedName

data class RagQueryRequest(
    @SerializedName("question") val question: String,
    @SerializedName("sessionId") val sessionId: String? = null,
    @SerializedName("topK") val topK: Int = 5,
    @SerializedName("documentId") val documentId: Long? = null
)

data class RagQueryResponse(
    @SerializedName("sessionId") val sessionId: String,
    @SerializedName("question") val question: String,
    @SerializedName("answer") val answer: String,
    @SerializedName("sources") val sources: List<RagSource> = emptyList()
)

data class RagSource(
    @SerializedName("documentId") val documentId: Long,
    @SerializedName("fileName") val fileName: String,
    @SerializedName("pageNumber") val pageNumber: Int,
    @SerializedName("chunkId") val chunkId: Long,
    @SerializedName("distance") val distance: Float?
)

data class RagChatSession(
    @SerializedName("sessionId") val sessionId: String,
    @SerializedName("title") val title: String,
    @SerializedName("turnCount") val turnCount: Int,
    @SerializedName("createdAt") val createdAt: String,
    @SerializedName("updatedAt") val updatedAt: String
)

data class CreateRagChatSessionRequest(
    @SerializedName("title") val title: String? = null
)

data class RenameRagChatSessionRequest(
    @SerializedName("title") val title: String
)

data class RagChatMessage(
    @SerializedName("sender") val sender: String,
    @SerializedName("content") val content: String,
    @SerializedName("sources") val sources: List<RagSource> = emptyList(),
    @SerializedName("createdAt") val createdAt: String
)

data class RagChatSessionHistory(
    @SerializedName("sessionId") val sessionId: String,
    @SerializedName("title") val title: String,
    @SerializedName("createdAt") val createdAt: String,
    @SerializedName("updatedAt") val updatedAt: String,
    @SerializedName("messages") val messages: List<RagChatMessage> = emptyList()
)

data class RagDocument(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String,
    @SerializedName("fileName") val fileName: String,
    @SerializedName("category") val category: String,
    @SerializedName("processingStatus") val processingStatus: String,
    @SerializedName("isActive") val isActive: Int,
    @SerializedName("allowedRoles") val allowedRoles: String?,
    @SerializedName("errorMessage") val errorMessage: String?
)

data class RagDocumentDetail(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String,
    @SerializedName("fileName") val fileName: String,
    @SerializedName("fileSize") val fileSize: Long,
    @SerializedName("fileHash") val fileHash: String?,
    @SerializedName("category") val category: String,
    @SerializedName("allowedRoles") val allowedRoles: String?,
    @SerializedName("uploadedBy") val uploadedBy: String,
    @SerializedName("isActive") val isActive: Int,
    @SerializedName("processingStatus") val processingStatus: String,
    @SerializedName("errorMessage") val errorMessage: String?,
    @SerializedName("createdAt") val createdAt: String,
    @SerializedName("updatedAt") val updatedAt: String,
    @SerializedName("chunkCount") val chunkCount: Int,
    @SerializedName("chunks") val chunks: List<RagDocumentChunk> = emptyList()
)

data class RagDocumentChunk(
    @SerializedName("chunkId") val chunkId: Long,
    @SerializedName("chunkIndex") val chunkIndex: Int,
    @SerializedName("pageNumber") val pageNumber: Int,
    @SerializedName("tokenCount") val tokenCount: Int,
    @SerializedName("content") val content: String
)

data class UpdateRagDocumentRequest(
    @SerializedName("title") val title: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("allowedRoles") val allowedRoles: String? = null,
    @SerializedName("isActive") val isActive: Boolean? = null
)
