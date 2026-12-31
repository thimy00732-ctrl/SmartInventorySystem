package com.smartinventory.rag.repository

import com.smartinventory.rag.ingestion.PdfChunkerService
import com.smartinventory.rag.llm.GeminiService
import com.smartinventory.rag.llm.GeminiServiceException
import com.smartinventory.rag.llm.GeminiTimeoutException
import com.smartinventory.rag.llm.RetrievedChunk
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Instant
import javax.sql.DataSource

class RagRepository(
    dataSource: DataSource,
    pdfChunkerService: PdfChunkerService,
    private val geminiService: GeminiService
) {
    private val documentRepository = RagDocumentRepository(dataSource)
    private val chatSessionRepository = RagChatSessionRepository(dataSource)
    private val chunkSearchRepository = RagChunkSearchRepository(dataSource)
    private val ingestionService = RagDocumentIngestionService(
        dataSource, pdfChunkerService, geminiService, documentRepository
    )
    private val logger = java.util.logging.Logger.getLogger(RagRepository::class.java.name)

    fun normalizeRole(rawRole: String?): String = RagAccessPolicy.normalizeRole(rawRole)

    fun listDocuments(role: String? = "WAREHOUSE_STAFF"): List<KnowledgeDocumentSummary> =
        documentRepository.listDocuments(role)

    fun getDocumentDetail(
        docId: Long,
        includeChunks: Boolean = true,
        role: String? = null
    ): KnowledgeDocumentDetail? =
        documentRepository.getDocumentDetail(docId, includeChunks, role)

    fun updateDocumentMetadata(
        docId: Long,
        title: String? = null,
        category: String? = null,
        allowedRoles: String? = null,
        isActive: Boolean? = null
    ): KnowledgeDocumentDetail? =
        documentRepository.updateDocumentMetadata(docId, title, category, allowedRoles, isActive)

    fun setDocumentActive(docId: Long, active: Boolean): KnowledgeDocumentDetail? =
        documentRepository.setDocumentActive(docId, active)

    fun deleteDocument(docId: Long): Boolean =
        documentRepository.deleteDocument(docId)

    fun listChatSessions(userId: String): List<ChatSessionSummary> =
        chatSessionRepository.listChatSessions(userId)

    fun createChatSession(
        userId: String,
        role: String,
        title: String? = null
    ): ChatSessionSummary =
        chatSessionRepository.createChatSession(userId, role, title)

    fun renameChatSession(
        sessionId: String,
        userId: String,
        title: String
    ): ChatSessionSummary? =
        chatSessionRepository.renameChatSession(sessionId, userId, title)

    fun getChatSession(sessionId: String, userId: String): ChatSessionHistory? =
        chatSessionRepository.getChatSession(sessionId, userId)

    fun deleteChatSession(sessionId: String, userId: String): Boolean =
        chatSessionRepository.deleteChatSession(sessionId, userId)

    fun deleteAllChatSessions(userId: String): Int =
        chatSessionRepository.deleteAllChatSessions(userId)

    internal fun searchKeywordChunks(
        question: String,
        role: String,
        limit: Int,
        documentId: Long? = null
    ): List<RetrievedChunk> =
        chunkSearchRepository.searchKeywordChunks(question, role, limit, documentId)

    internal fun saveChatTurn(
        requestedSessionId: String?,
        userId: String,
        role: String,
        question: String,
        answer: String,
        sources: List<RetrievedChunk>,
        createdAt: String
    ): String =
        chatSessionRepository.saveChatTurn(
            requestedSessionId,
            userId,
            role,
            question,
            answer,
            sources,
            createdAt
        )

    fun cleanupUnreferencedUpload(file: File) = ingestionService.cleanupUnreferencedUpload(file)

    suspend fun ingestPdf(
        pdfFile: File,
        allowedRoles: String = "ADMIN,WAREHOUSE_STAFF",
        uploadedBy: String = "SYSTEM",
        category: String = "GUIDE",
        titleOverride: String? = null,
        displayFileName: String? = null,
        replaceDocumentId: Long? = null
    ): DocumentIngestResponse = ingestionService.ingestPdf(
        pdfFile = pdfFile,
        allowedRoles = allowedRoles,
        uploadedBy = uploadedBy,
        category = category,
        titleOverride = titleOverride,
        displayFileName = displayFileName,
        replaceDocumentId = replaceDocumentId
    )

    suspend fun queryRag(
        question: String,
        role: String?,
        sessionId: String?,
        topK: Int = 5,
        userId: String = "anonymous",
        documentId: Long? = null
    ): RagQueryResponse {
        require(question.isNotBlank()) { "Câu hỏi không được rỗng" }

        val effectiveRole = normalizeRole(role)
        val limit = topK.coerceIn(1, 15)
        val now = Instant.now().toString()
        val conversationHistory = chatSessionRepository.recentConversationTurns(sessionId, userId)
        val retrievalQuestion = chatSessionRepository.contextualizeFollowUp(question, conversationHistory.lastOrNull())

        val queryVector = geminiService.embedText(
            text = retrievalQuestion,
            taskType = "RETRIEVAL_QUERY"
        )
        val vectorBytes = floatArrayToLittleEndianBytes(queryVector)

        val candidatePool = (limit * 6).coerceAtLeast(30)
        val semanticCandidates = chunkSearchRepository.searchSemanticChunks(
            queryVectorBytes = vectorBytes,
            role = effectiveRole,
            limit = candidatePool,
            documentId = documentId
        )
        val keywordCandidates = chunkSearchRepository.searchKeywordChunks(
            question = retrievalQuestion,
            role = effectiveRole,
            limit = candidatePool,
            documentId = documentId
        )
        val candidates = HybridSearch.reciprocalRankFusion(
            semantic = semanticCandidates,
            keyword = keywordCandidates,
            limit = limit
        )

        val answer = geminiService.generateGroundedAnswer(
            question = question,
            contextChunks = candidates,
            conversationHistory = conversationHistory
        )

        val savedSessionId = chatSessionRepository.saveChatTurn(
            requestedSessionId = sessionId,
            userId = userId,
            role = effectiveRole,
            question = question,
            answer = answer,
            sources = candidates,
            createdAt = now
        )

        return RagQueryResponse(
            sessionId = savedSessionId,
            question = question,
            answer = answer,
            sources = candidates.map {
                CitationSource(
                    documentId = it.documentId,
                    fileName = it.fileName,
                    pageNumber = it.pageNumber,
                    chunkId = it.chunkId,
                    distance = it.distance
                )
            }
        )
    }

    private fun floatArrayToLittleEndianBytes(values: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (v in values) {
            buffer.putFloat(v)
        }
        return buffer.array()
    }

}