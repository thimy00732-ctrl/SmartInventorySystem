package com.smartinventory.rag.repository

import kotlinx.serialization.Serializable

@Serializable
data class DocumentIngestResponse(
    val documentId: Long,
    val fileName: String,
    val fileHash: String,
    val status: String,
    val chunkCount: Int,
    val message: String,
    val errorCode: String? = null
)

@Serializable
data class CitationSource(
    val documentId: Long,
    val fileName: String,
    val pageNumber: Int,
    val chunkId: Long,
    val distance: Float?
)

@Serializable
data class RagQueryResponse(
    val sessionId: String,
    val question: String,
    val answer: String,
    val sources: List<CitationSource>
)

@Serializable
data class ChatSessionSummary(
    val sessionId: String,
    val title: String,
    val turnCount: Int,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class ChatMessageRecord(
    val sender: String,
    val content: String,
    val sources: List<CitationSource> = emptyList(),
    val createdAt: String
)

@Serializable
data class ChatSessionHistory(
    val sessionId: String,
    val title: String,
    val createdAt: String,
    val updatedAt: String,
    val messages: List<ChatMessageRecord>
)

@Serializable
data class KnowledgeDocumentSummary(
    val id: Long,
    val title: String,
    val fileName: String,
    val fileHash: String?,
    val category: String,
    val processingStatus: String,
    val isActive: Int,
    val allowedRoles: String?,
    val errorMessage: String?
)

@Serializable
data class DocumentChunkDetail(
    val chunkId: Long,
    val chunkIndex: Int,
    val pageNumber: Int,
    val tokenCount: Int,
    val content: String
)

@Serializable
data class KnowledgeDocumentDetail(
    val id: Long,
    val title: String,
    val fileName: String,
    val filePath: String,
    val fileHash: String?,
    val fileSize: Long,
    val category: String,
    val allowedRoles: String?,
    val uploadedBy: String,
    val isActive: Int,
    val processingStatus: String,
    val errorMessage: String?,
    val createdAt: String,
    val updatedAt: String,
    val chunkCount: Int,
    val chunks: List<DocumentChunkDetail> = emptyList()
)
