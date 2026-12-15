package com.smartinventory.rag.repository

import com.smartinventory.rag.ingestion.PdfChunkerService
import com.smartinventory.rag.llm.ConversationTurn
import com.smartinventory.rag.llm.GeminiService
import com.smartinventory.rag.llm.RetrievedChunk
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.sql.Connection
import java.time.Instant
import javax.sql.DataSource

@Serializable
data class DocumentIngestResponse(
    val documentId: Long,
    val fileName: String,
    val fileHash: String,
    val status: String,
    val chunkCount: Int,
    val message: String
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

class RagRepository(
    private val dataSource: DataSource,
    private val pdfChunkerService: PdfChunkerService,
    private val geminiService: GeminiService
) {
    private val allowedRoleSet = setOf("ADMIN", "WAREHOUSE_STAFF")
    private val allowedCategorySet = setOf("POLICY", "GUIDE", "FAQ", "OTHER")
    private val jsonFormatter = Json { encodeDefaults = true }
    private val logger = java.util.logging.Logger.getLogger(RagRepository::class.java.name)

    fun normalizeRole(rawRole: String?): String {
        val upper = rawRole?.trim()?.uppercase().orEmpty()
        return if (upper in allowedRoleSet) upper else "WAREHOUSE_STAFF"
    }

    private fun pdfReadFailure(
        pdfFile: File,
        displayFileName: String?,
        replaceDocumentId: Long?,
        titleOverride: String?,
        category: String,
        allowedRolesJson: String,
        uploadedBy: String,
        timestamp: String,
        exception: Exception
    ): DocumentIngestResponse {
        logger.log(java.util.logging.Level.WARNING, "Không thể đọc PDF được tải lên.", exception)
        val fileName = displayFileName?.takeIf(String::isNotBlank) ?: pdfFile.name
        val message = "Không thể đọc PDF. Kiểm tra file hợp lệ và không đặt mật khẩu."
        val documentId = if (replaceDocumentId != null) {
            replaceDocumentId
        } else {
            upsertDocumentRecord(
                existingId = null,
                title = titleOverride?.trim()?.takeIf(String::isNotEmpty)
                    ?: fileName.substringBeforeLast(".").ifBlank { fileName },
                fileName = fileName,
                filePath = pdfFile.absolutePath,
                fileHash = null,
                fileSize = pdfFile.length(),
                category = normalizeCategory(category),
                allowedRolesJson = allowedRolesJson,
                uploadedBy = uploadedBy.trim().ifBlank { "SYSTEM" },
                status = "FAILED",
                errorMessage = message,
                isActive = 1,
                timestamp = timestamp
            )
        }
        return DocumentIngestResponse(
            documentId = documentId,
            fileName = fileName,
            fileHash = "",
            status = "FAILED",
            chunkCount = if (replaceDocumentId != null) countChunks(replaceDocumentId) else 0,
            message = message
        )
    }

    private fun normalizeCategory(rawCategory: String?, fallback: String = "GUIDE"): String {
        val upper = rawCategory?.trim()?.uppercase().orEmpty()
        return when {
            upper in allowedCategorySet -> upper
            fallback.uppercase() in allowedCategorySet -> fallback.uppercase()
            else -> "GUIDE"
        }
    }

    private fun findDocumentById(docId: Long): KnowledgeDocumentSummary? {
        val sql = """
            SELECT doc_id, title, file_name, file_hash, category, processing_status,
                   is_active, allowed_roles, error_message
            FROM knowledge_documents
            WHERE doc_id = ?
            LIMIT 1
        """.trimIndent()

        return dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setLong(1, docId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return@use null
                    KnowledgeDocumentSummary(
                        id = rs.getLong("doc_id"),
                        title = rs.getString("title") ?: "",
                        fileName = rs.getString("file_name") ?: "",
                        fileHash = rs.getString("file_hash"),
                        category = rs.getString("category") ?: "GUIDE",
                        processingStatus = rs.getString("processing_status") ?: "PENDING",
                        isActive = rs.getInt("is_active"),
                        allowedRoles = rs.getString("allowed_roles"),
                        errorMessage = rs.getString("error_message")
                    )
                }
            }
        }
    }

    private fun deletePreviousFileIfUnused(filePath: String?, documentId: Long) {
        if (filePath.isNullOrBlank()) return
        val referenceCount = dataSource.connection.use { conn ->
            conn.prepareStatement(
                "SELECT COUNT(*) FROM knowledge_documents WHERE file_path = ? AND doc_id != ?"
            ).use { stmt ->
                stmt.setString(1, filePath)
                stmt.setLong(2, documentId)
                stmt.executeQuery().use { rs -> if (rs.next()) rs.getInt(1) else 0 }
            }
        }
        if (referenceCount > 0) return

        val oldFile = File(filePath)
        if (oldFile.exists() && !oldFile.delete()) {
            logger.warning("Không thể xóa file PDF cũ sau khi thay nội dung: $filePath")
        }
    }

    fun cleanupUnreferencedUpload(file: File) {
        val filePath = file.absolutePath
        val referenceCount = dataSource.connection.use { conn ->
            conn.prepareStatement(
                "SELECT COUNT(*) FROM knowledge_documents WHERE file_path = ?"
            ).use { stmt ->
                stmt.setString(1, filePath)
                stmt.executeQuery().use { rs -> if (rs.next()) rs.getInt(1) else 0 }
            }
        }
        if (referenceCount == 0 && file.exists() && !file.delete()) {
            logger.warning("Không thể xóa file PDF chưa được gắn với tài liệu: $filePath")
        }
    }

    private fun normalizeRolesJson(allowedRoles: String): String {
        val requestedRoles = allowedRoles
            .split(",")
            .map { it.trim().uppercase() }
            .distinct()
        require(requestedRoles.isNotEmpty() && requestedRoles.all { it in allowedRoleSet }) {
            "allowedRoles chỉ nhận ADMIN và WAREHOUSE_STAFF."
        }
        return jsonFormatter.encodeToString(requestedRoles)
    }

    fun listDocuments(role: String? = "WAREHOUSE_STAFF"): List<KnowledgeDocumentSummary> {
        val effectiveRole = normalizeRole(role)
        val sql = """
            SELECT doc_id, title, file_name, file_hash, category, processing_status,
                   is_active, allowed_roles, error_message
            FROM knowledge_documents
            ORDER BY doc_id DESC
        """.trimIndent()

        return dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.executeQuery().use { rs ->
                    val list = mutableListOf<KnowledgeDocumentSummary>()
                    while (rs.next()) {
                        if (!isRoleAllowed(effectiveRole, rs.getString("allowed_roles"))) continue
                        list.add(
                            KnowledgeDocumentSummary(
                                id = rs.getLong("doc_id"),
                                title = rs.getString("title") ?: "",
                                fileName = rs.getString("file_name") ?: "",
                                fileHash = rs.getString("file_hash"),
                                category = rs.getString("category") ?: "GUIDE",
                                processingStatus = rs.getString("processing_status") ?: "PENDING",
                                isActive = rs.getInt("is_active"),
                                allowedRoles = rs.getString("allowed_roles"),
                                errorMessage = rs.getString("error_message")
                            )
                        )
                    }
                    list
                }
            }
        }
    }

    fun getDocumentDetail(
        docId: Long,
        includeChunks: Boolean = true,
        role: String? = null
    ): KnowledgeDocumentDetail? {
        val sql = """
            SELECT doc_id, title, file_name, file_path, file_size, file_hash, category,
                   allowed_roles, uploaded_by, is_active, processing_status, error_message,
                   created_at, updated_at
            FROM knowledge_documents
            WHERE doc_id = ?
            LIMIT 1
        """.trimIndent()

        return dataSource.connection.use { conn ->
            val doc = conn.prepareStatement(sql).use { stmt ->
                stmt.setLong(1, docId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return@use null
                    if (role != null &&
                        !isRoleAllowed(normalizeRole(role), rs.getString("allowed_roles"))
                    ) {
                        return@use null
                    }
                    KnowledgeDocumentDetail(
                        id = rs.getLong("doc_id"),
                        title = rs.getString("title") ?: "",
                        fileName = rs.getString("file_name") ?: "",
                        filePath = rs.getString("file_path") ?: "",
                        fileSize = rs.getLong("file_size"),
                        fileHash = rs.getString("file_hash"),
                        category = rs.getString("category") ?: "GUIDE",
                        allowedRoles = rs.getString("allowed_roles"),
                        uploadedBy = rs.getString("uploaded_by") ?: "SYSTEM",
                        isActive = rs.getInt("is_active"),
                        processingStatus = rs.getString("processing_status") ?: "PENDING",
                        errorMessage = rs.getString("error_message"),
                        createdAt = rs.getString("created_at") ?: "",
                        updatedAt = rs.getString("updated_at") ?: "",
                        chunkCount = 0,
                        chunks = emptyList()
                    )
                }
            } ?: return null

            val chunks = if (includeChunks) {
                conn.prepareStatement(
                    """
                    SELECT chunk_id, chunk_index, page_number, token_count, content
                    FROM document_chunks
                    WHERE doc_id = ?
                    ORDER BY chunk_index ASC, chunk_id ASC
                    """.trimIndent()
                ).use { stmt ->
                    stmt.setLong(1, docId)
                    stmt.executeQuery().use { rs ->
                        val items = mutableListOf<DocumentChunkDetail>()
                        while (rs.next()) {
                            items.add(
                                DocumentChunkDetail(
                                    chunkId = rs.getLong("chunk_id"),
                                    chunkIndex = rs.getInt("chunk_index"),
                                    pageNumber = rs.getInt("page_number"),
                                    tokenCount = rs.getInt("token_count"),
                                    content = rs.getString("content") ?: ""
                                )
                            )
                        }
                        items
                    }
                }
            } else {
                emptyList()
            }

            val totalChunks = if (includeChunks) {
                chunks.size
            } else {
                conn.prepareStatement("SELECT COUNT(*) FROM document_chunks WHERE doc_id = ?").use { stmt ->
                    stmt.setLong(1, docId)
                    stmt.executeQuery().use { rs -> if (rs.next()) rs.getInt(1) else 0 }
                }
            }

            doc.copy(chunkCount = totalChunks, chunks = chunks)
        }
    }

    fun updateDocumentMetadata(
        docId: Long,
        title: String? = null,
        category: String? = null,
        allowedRoles: String? = null,
        isActive: Boolean? = null
    ): KnowledgeDocumentDetail? {
        val current = getDocumentDetail(docId, includeChunks = false) ?: return null
        val nextTitle = title?.trim()?.takeIf { it.isNotEmpty() } ?: current.title
        val nextCategory = if (category != null && category.isNotBlank()) {
            normalizeCategory(category, fallback = current.category)
        } else {
            normalizeCategory(current.category, fallback = "GUIDE")
        }
        val nextAllowedRolesJson = if (allowedRoles != null && allowedRoles.isNotBlank()) {
            normalizeRolesJson(allowedRoles)
        } else {
            current.allowedRoles ?: normalizeRolesJson("ADMIN,WAREHOUSE_STAFF")
        }
        val nextActiveInt = isActive?.let { if (it) 1 else 0 } ?: current.isActive
        val now = Instant.now().toString()

        val sql = """
            UPDATE knowledge_documents
            SET title = ?, category = ?, allowed_roles = ?, is_active = ?, updated_at = ?
            WHERE doc_id = ?
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, nextTitle)
                stmt.setString(2, nextCategory)
                stmt.setString(3, nextAllowedRolesJson)
                stmt.setInt(4, nextActiveInt)
                stmt.setString(5, now)
                stmt.setLong(6, docId)
                stmt.executeUpdate()
            }
        }

        return getDocumentDetail(docId, includeChunks = false)
    }

    fun setDocumentActive(docId: Long, active: Boolean): KnowledgeDocumentDetail? {
        return updateDocumentMetadata(docId = docId, isActive = active)
    }

    fun deleteDocument(docId: Long): Boolean {
        val existing = getDocumentDetail(docId, includeChunks = false) ?: return false

        if (existing.filePath.isNotBlank()) {
            val sharedByOtherDocument = dataSource.connection.use { conn ->
                conn.prepareStatement(
                    "SELECT COUNT(*) FROM knowledge_documents WHERE file_path = ? AND doc_id != ?"
                ).use { stmt ->
                    stmt.setString(1, existing.filePath)
                    stmt.setLong(2, docId)
                    stmt.executeQuery().use { rs -> rs.next() && rs.getInt(1) > 0 }
                }
            }
            val file = File(existing.filePath)
            if (!sharedByOtherDocument && file.exists() && !file.delete()) {
                throw java.io.IOException("Không thể xóa file PDF gốc của tài liệu.")
            }
        }

        dataSource.connection.use { conn ->
            deleteChunksAndVectors(docId)
            conn.prepareStatement("DELETE FROM knowledge_documents WHERE doc_id = ?").use { stmt ->
                stmt.setLong(1, docId)
                stmt.executeUpdate()
            }
        }

        return true
    }

    suspend fun ingestPdf(
        pdfFile: File,
        allowedRoles: String = "ADMIN,WAREHOUSE_STAFF",
        uploadedBy: String = "SYSTEM",
        category: String = "GUIDE",
        titleOverride: String? = null,
        displayFileName: String? = null,
        replaceDocumentId: Long? = null
    ): DocumentIngestResponse {
        val allowedRolesJson = normalizeRolesJson(allowedRoles)
        val fileName = displayFileName?.trim()?.takeIf { it.isNotEmpty() } ?: pdfFile.name
        val title = titleOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: fileName.substringBeforeLast(".").ifBlank { fileName }
        val cleanCategory = normalizeCategory(category, fallback = "GUIDE")
        val cleanUploader = uploadedBy.trim().ifBlank { "SYSTEM" }
        val now = Instant.now().toString()
        val ingestion = try {
            pdfChunkerService.ingest(pdfFile)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: IOException) {
            return pdfReadFailure(
                pdfFile, displayFileName, replaceDocumentId, title, cleanCategory,
                allowedRolesJson, cleanUploader, now, exception
            )
        } catch (exception: IllegalArgumentException) {
            return pdfReadFailure(
                pdfFile, displayFileName, replaceDocumentId, title, cleanCategory,
                allowedRolesJson, cleanUploader, now, exception
            )
        } catch (exception: IllegalStateException) {
            return pdfReadFailure(
                pdfFile, displayFileName, replaceDocumentId, title, cleanCategory,
                allowedRolesJson, cleanUploader, now, exception
            )
        }

        val existingDoc = if (replaceDocumentId == null) {
            findDocumentByHash(ingestion.fileHash)
        } else {
            findDocumentById(replaceDocumentId)
        }
        val existingFilePath = replaceDocumentId?.let {
            getDocumentDetail(it, includeChunks = false)?.filePath
        }
        if (replaceDocumentId != null && existingDoc == null) {
            throw IllegalArgumentException("Không tìm thấy tài liệu cần thay nội dung.")
        }
        if (existingDoc != null &&
            existingDoc.processingStatus == "COMPLETED" &&
            existingDoc.fileHash == ingestion.fileHash &&
            (replaceDocumentId != null || existingDoc.isActive == 1)
        ) {
            return DocumentIngestResponse(
                documentId = existingDoc.id,
                fileName = fileName,
                fileHash = existingDoc.fileHash.orEmpty(),
                status = existingDoc.processingStatus,
                chunkCount = countChunks(existingDoc.id),
                message = if (replaceDocumentId != null) {
                    "Nội dung PDF không thay đổi."
                } else {
                    "Tài liệu đã tồn tại trong hệ thống (trùng SHA-256), bỏ qua nạp lại."
                }
            )
        }

        if (ingestion.chunks.isEmpty()) {
            val failMsg = "Không trích xuất được văn bản từ PDF (có thể là file ảnh scan không có text layer)."
            if (replaceDocumentId != null) {
                return DocumentIngestResponse(
                    documentId = replaceDocumentId,
                    fileName = fileName,
                    fileHash = ingestion.fileHash,
                    status = "FAILED",
                    chunkCount = countChunks(replaceDocumentId),
                    message = failMsg
                )
            }
            val docId = upsertDocumentRecord(
                existingId = existingDoc?.id,
                title = title,
                fileName = fileName,
                filePath = pdfFile.absolutePath,
                fileHash = ingestion.fileHash,
                fileSize = ingestion.fileSize,
                category = cleanCategory,
                allowedRolesJson = allowedRolesJson,
                uploadedBy = cleanUploader,
                status = "FAILED",
                errorMessage = failMsg,
                isActive = 1,
                timestamp = now
            )
            return DocumentIngestResponse(
                documentId = docId,
                fileName = fileName,
                fileHash = ingestion.fileHash,
                status = "FAILED",
                chunkCount = 0,
                message = failMsg
            )
        }

        val replacementVectors = if (replaceDocumentId != null) {
            try {
                ingestion.chunks.map { chunk ->
                    geminiService.embedText(
                        text = chunk.content,
                        taskType = "RETRIEVAL_DOCUMENT"
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                return DocumentIngestResponse(
                    documentId = replaceDocumentId,
                    fileName = fileName,
                    fileHash = ingestion.fileHash,
                    status = "FAILED",
                    chunkCount = countChunks(replaceDocumentId),
                    message = "Không thể tạo embedding cho nội dung mới: ${
                        exception.message ?: "lỗi dịch vụ embedding"
                    }"
                )
            }
        } else {
            null
        }

        val docId = upsertDocumentRecord(
            existingId = existingDoc?.id,
            title = title,
            fileName = fileName,
            filePath = pdfFile.absolutePath,
            fileHash = ingestion.fileHash,
            fileSize = ingestion.fileSize,
            category = cleanCategory,
            allowedRolesJson = allowedRolesJson,
            uploadedBy = cleanUploader,
            status = "PROCESSING",
            errorMessage = null,
            isActive = if (replaceDocumentId != null) existingDoc?.isActive ?: 1 else 1,
            timestamp = now
        )

        return try {
            deleteChunksAndVectors(docId)

            var embeddedCount = 0
            for ((index, chunk) in ingestion.chunks.withIndex()) {
                val chunkId = insertChunk(
                    docId = docId,
                    chunkIndex = chunk.chunkIndex,
                    pageNumber = chunk.pageNumber,
                    content = chunk.content,
                    tokenCount = chunk.tokenCount,
                    createdAt = now
                )
                val vector = replacementVectors?.get(index) ?: geminiService.embedText(
                    text = chunk.content,
                    taskType = "RETRIEVAL_DOCUMENT"
                )
                insertVector(chunkId = chunkId, vector = vector)
                embeddedCount++
            }

            updateDocumentStatus(
                docId = docId,
                status = "COMPLETED",
                errorMessage = null,
                updatedAt = Instant.now().toString()
            )

            if (replaceDocumentId != null && existingFilePath != pdfFile.absolutePath) {
                deletePreviousFileIfUnused(existingFilePath, replaceDocumentId)
            }

            DocumentIngestResponse(
                documentId = docId,
                fileName = fileName,
                fileHash = ingestion.fileHash,
                status = "COMPLETED",
                chunkCount = embeddedCount,
                message = "Nạp PDF và lập chỉ mục vector thành công."
            )
        } catch (ex: Exception) {
            val errMsg = ex.message ?: "Lỗi trong quá trình tạo embedding hoặc lưu vector."
            updateDocumentStatus(
                docId = docId,
                status = "FAILED",
                errorMessage = errMsg,
                updatedAt = Instant.now().toString()
            )
            DocumentIngestResponse(
                documentId = docId,
                fileName = fileName,
                fileHash = ingestion.fileHash,
                status = "FAILED",
                chunkCount = 0,
                message = "Xử lý tài liệu thất bại: $errMsg"
            )
        }
    }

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
        val conversationHistory = recentConversationTurns(sessionId, userId)
        val retrievalQuestion = contextualizeFollowUp(question, conversationHistory.lastOrNull())

        val queryVector = geminiService.embedText(
            text = retrievalQuestion,
            taskType = "RETRIEVAL_QUERY"
        )
        val vectorBytes = floatArrayToLittleEndianBytes(queryVector)

        val candidates = searchSimilarChunks(
            queryVectorBytes = vectorBytes,
            role = effectiveRole,
            limit = limit,
            documentId = documentId
        )

        val answer = geminiService.generateGroundedAnswer(
            question = question,
            contextChunks = candidates,
            conversationHistory = conversationHistory
        )

        val savedSessionId = saveChatTurn(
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

    fun listChatSessions(userId: String): List<ChatSessionSummary> =
        dataSource.connection.use { conn ->
            conn.prepareStatement(
                """
                SELECT s.session_id, s.session_title, s.created_at, s.updated_at,
                       COUNT(m.message_id) AS message_count
                FROM chat_sessions s
                LEFT JOIN chat_messages m ON m.session_id = s.session_id
                WHERE s.user_id = ? AND s.is_active = 1
                GROUP BY s.session_id
                ORDER BY s.updated_at DESC, s.session_id DESC
                """.trimIndent()
            ).use { stmt ->
                stmt.setString(1, userId)
                stmt.executeQuery().use { rs ->
                    buildList {
                        while (rs.next()) {
                            add(
                                ChatSessionSummary(
                                    sessionId = rs.getLong("session_id").toString(),
                                    title = rs.getString("session_title")
                                        ?.takeIf(String::isNotBlank)
                                        ?: "Phiên hỏi đáp kho",
                                    turnCount = rs.getInt("message_count") / 2,
                                    createdAt = rs.getString("created_at"),
                                    updatedAt = rs.getString("updated_at")
                                )
                            )
                        }
                    }
                }
            }
        }

    fun getChatSession(sessionId: String, userId: String): ChatSessionHistory? {
        val numericId = sessionId.toLongOrNull()?.takeIf { it > 0 } ?: return null
        return dataSource.connection.use { conn ->
            val session = conn.prepareStatement(
                """
                SELECT session_title, created_at, updated_at
                FROM chat_sessions
                WHERE session_id = ? AND user_id = ? AND is_active = 1
                """.trimIndent()
            ).use { stmt ->
                stmt.setLong(1, numericId)
                stmt.setString(2, userId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) null else {
                        Triple(
                            rs.getString("session_title")?.takeIf(String::isNotBlank)
                                ?: "Phiên hỏi đáp kho",
                            rs.getString("created_at"),
                            rs.getString("updated_at")
                        )
                    }
                }
            } ?: return@use null

            val messages = conn.prepareStatement(
                """
                SELECT sender, message_content, source_documents, created_at
                FROM chat_messages
                WHERE session_id = ?
                ORDER BY message_id ASC
                """.trimIndent()
            ).use { stmt ->
                stmt.setLong(1, numericId)
                stmt.executeQuery().use { rs ->
                    buildList {
                        while (rs.next()) {
                            val sourceJson = rs.getString("source_documents")
                            add(
                                ChatMessageRecord(
                                    sender = rs.getString("sender"),
                                    content = rs.getString("message_content"),
                                    sources = sourceJson
                                        ?.takeIf(String::isNotBlank)
                                        ?.let { jsonFormatter.decodeFromString<List<CitationSource>>(it) }
                                        .orEmpty(),
                                    createdAt = rs.getString("created_at")
                                )
                            )
                        }
                    }
                }
            }
            ChatSessionHistory(
                sessionId = numericId.toString(),
                title = session.first,
                createdAt = session.second,
                updatedAt = session.third,
                messages = messages
            )
        }
    }

    fun deleteChatSession(sessionId: String, userId: String): Boolean {
        val numericId = sessionId.toLongOrNull()?.takeIf { it > 0 } ?: return false
        return dataSource.connection.use { conn ->
            conn.createStatement().use { it.execute("PRAGMA foreign_keys = ON") }
            conn.prepareStatement(
                "DELETE FROM chat_sessions WHERE session_id = ? AND user_id = ?"
            ).use { stmt ->
                stmt.setLong(1, numericId)
                stmt.setString(2, userId)
                stmt.executeUpdate() == 1
            }
        }
    }

    fun deleteAllChatSessions(userId: String): Int =
        dataSource.connection.use { conn ->
            conn.createStatement().use { it.execute("PRAGMA foreign_keys = ON") }
            conn.prepareStatement("DELETE FROM chat_sessions WHERE user_id = ?").use { stmt ->
                stmt.setString(1, userId)
                stmt.executeUpdate()
            }
        }

    private fun recentConversationTurns(
        sessionId: String?,
        userId: String
    ): List<ConversationTurn> {
        val numericId = sessionId?.toLongOrNull()?.takeIf { it > 0 } ?: return emptyList()
        return dataSource.connection.use { conn ->
            if (!sessionExists(conn, numericId, userId)) return@use emptyList()
            val messages = conn.prepareStatement(
                """
                SELECT sender, message_content
                FROM chat_messages
                WHERE session_id = ?
                ORDER BY message_id DESC
                LIMIT 10
                """.trimIndent()
            ).use { stmt ->
                stmt.setLong(1, numericId)
                stmt.executeQuery().use { rs ->
                    buildList {
                        while (rs.next()) {
                            add(rs.getString("sender") to rs.getString("message_content"))
                        }
                    }
                }
            }.asReversed()

            val turns = mutableListOf<ConversationTurn>()
            var pendingQuestion: String? = null
            messages.forEach { (sender, content) ->
                when (sender) {
                    "USER" -> pendingQuestion = content
                    "ASSISTANT" -> {
                        val question = pendingQuestion
                        if (question != null) {
                            turns.add(ConversationTurn(question, content))
                            pendingQuestion = null
                        }
                    }
                }
            }
            turns.takeLast(4)
        }
    }

    private fun contextualizeFollowUp(
        question: String,
        previousTurn: ConversationTurn?
    ): String {
        val previousQuestion = previousTurn?.question ?: return question
        val words = question.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).toSet()
        val followUpMarkers = setOf("nó", "đó", "này", "vậy", "trên", "còn", "tiếp")
        val refersToPriorContext = words.any { it in followUpMarkers } ||
            listOf("bao lâu", "ở đâu", "mục này", "cái này").any(question.lowercase()::contains)
        return if (refersToPriorContext) {
            "Câu hỏi trước: $previousQuestion\nCâu hỏi hiện tại: $question"
        } else {
            question
        }
    }

    private fun searchSimilarChunks(
        queryVectorBytes: ByteArray,
        role: String,
        limit: Int,
        documentId: Long?
    ): List<RetrievedChunk> {
        val candidatePool = (limit * 6).coerceAtLeast(30)
        val sql = if (documentId == null) {
            """
            SELECT
                c.chunk_id AS chunk_id,
                c.doc_id AS doc_id,
                d.file_name AS file_name,
                c.page_number AS page_number,
                c.content AS content,
                d.allowed_roles AS allowed_roles,
                v.distance AS distance
            FROM chunk_vectors v
            JOIN document_chunks c ON c.chunk_id = v.chunk_id
            JOIN knowledge_documents d ON d.doc_id = c.doc_id
            WHERE v.embedding MATCH ?
              AND k = ?
              AND d.is_active = 1
              AND d.processing_status = 'COMPLETED'
            ORDER BY v.distance ASC
            """.trimIndent()
        } else {
            """
            SELECT
                c.chunk_id AS chunk_id,
                c.doc_id AS doc_id,
                d.file_name AS file_name,
                c.page_number AS page_number,
                c.content AS content,
                d.allowed_roles AS allowed_roles,
                vec_distance_cosine(v.embedding, ?) AS distance
            FROM chunk_vectors v
            JOIN document_chunks c ON c.chunk_id = v.chunk_id
            JOIN knowledge_documents d ON d.doc_id = c.doc_id
            WHERE d.doc_id = ?
              AND d.is_active = 1
              AND d.processing_status = 'COMPLETED'
            ORDER BY distance ASC
            LIMIT ?
            """.trimIndent()
        }

        return dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setBytes(1, queryVectorBytes)
                if (documentId == null) {
                    stmt.setInt(2, candidatePool)
                } else {
                    stmt.setLong(2, documentId)
                    stmt.setInt(3, limit)
                }
                stmt.executeQuery().use { rs ->
                    val results = mutableListOf<RetrievedChunk>()
                    while (rs.next()) {
                        val allowedRolesRaw = rs.getString("allowed_roles")
                        if (!isRoleAllowed(role, allowedRolesRaw)) continue

                        val dist = rs.getObject("distance")?.let { (it as Number).toFloat() }
                        results.add(
                            RetrievedChunk(
                                chunkId = rs.getLong("chunk_id"),
                                documentId = rs.getLong("doc_id"),
                                fileName = rs.getString("file_name") ?: "",
                                pageNumber = rs.getInt("page_number"),
                                content = rs.getString("content") ?: "",
                                distance = dist
                            )
                        )
                        if (results.size >= limit) break
                    }
                    results
                }
            }
        }
    }

    private fun isRoleAllowed(role: String, allowedRolesRaw: String?): Boolean {
        if (role.equals("ADMIN", ignoreCase = true)) return true
        if (allowedRolesRaw.isNullOrBlank()) return false
        val roles = try {
            Json.decodeFromString<List<String>>(allowedRolesRaw)
                .map { it.uppercase() }
        } catch (_: SerializationException) {
            return false
        }
        return roles.isNotEmpty() &&
            roles.all { it in allowedRoleSet } &&
            role.uppercase() in roles
    }

    private fun findDocumentByHash(hash: String): KnowledgeDocumentSummary? {
        val sql = """
            SELECT doc_id, title, file_name, file_hash, category, processing_status,
                   is_active, allowed_roles, error_message
            FROM knowledge_documents
            WHERE file_hash = ?
            LIMIT 1
        """.trimIndent()

        return dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, hash)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) null
                    else KnowledgeDocumentSummary(
                        id = rs.getLong("doc_id"),
                        title = rs.getString("title") ?: "",
                        fileName = rs.getString("file_name") ?: "",
                        fileHash = rs.getString("file_hash"),
                        category = rs.getString("category") ?: "GUIDE",
                        processingStatus = rs.getString("processing_status") ?: "PENDING",
                        isActive = rs.getInt("is_active"),
                        allowedRoles = rs.getString("allowed_roles"),
                        errorMessage = rs.getString("error_message")
                    )
                }
            }
        }
    }

    private fun countChunks(docId: Long): Int {
        val sql = "SELECT COUNT(*) FROM document_chunks WHERE doc_id = ?"
        return dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setLong(1, docId)
                stmt.executeQuery().use { rs ->
                    if (rs.next()) rs.getInt(1) else 0
                }
            }
        }
    }

    private fun upsertDocumentRecord(
        existingId: Long?,
        title: String,
        fileName: String,
        filePath: String,
        fileHash: String?,
        fileSize: Long,
        category: String,
        allowedRolesJson: String,
        uploadedBy: String,
        status: String,
        errorMessage: String?,
        isActive: Int,
        timestamp: String
    ): Long {
        return dataSource.connection.use { conn ->
            if (existingId != null) {
                val sql = """
                    UPDATE knowledge_documents
                    SET title = ?, file_name = ?, file_path = ?, file_size = ?, file_hash = ?,
                        category = ?, allowed_roles = ?, uploaded_by = ?,
                        processing_status = ?, error_message = ?, is_active = ?, updated_at = ?
                    WHERE doc_id = ?
                """.trimIndent()
                conn.prepareStatement(sql).use { stmt ->
                    stmt.setString(1, title)
                    stmt.setString(2, fileName)
                    stmt.setString(3, filePath)
                    stmt.setLong(4, fileSize)
                    stmt.setString(5, fileHash)
                    stmt.setString(6, category)
                    stmt.setString(7, allowedRolesJson)
                    stmt.setString(8, uploadedBy)
                    stmt.setString(9, status)
                    stmt.setString(10, errorMessage)
                    stmt.setInt(11, isActive)
                    stmt.setString(12, timestamp)
                    stmt.setLong(13, existingId)
                    stmt.executeUpdate()
                }
                existingId
            } else {
                val sql = """
                    INSERT INTO knowledge_documents
                        (title, file_name, file_path, file_size, file_hash, category, allowed_roles,
                         uploaded_by, is_active, processing_status, error_message, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()
                conn.prepareStatement(sql).use { stmt ->
                    stmt.setString(1, title)
                    stmt.setString(2, fileName)
                    stmt.setString(3, filePath)
                    stmt.setLong(4, fileSize)
                    stmt.setString(5, fileHash)
                    stmt.setString(6, category)
                    stmt.setString(7, allowedRolesJson)
                    stmt.setString(8, uploadedBy)
                    stmt.setInt(9, isActive)
                    stmt.setString(10, status)
                    stmt.setString(11, errorMessage)
                    stmt.setString(12, timestamp)
                    stmt.setString(13, timestamp)
                    stmt.executeUpdate()
                }
                lastInsertRowId(conn)
            }
        }
    }

    private fun updateDocumentStatus(
        docId: Long,
        status: String,
        errorMessage: String?,
        updatedAt: String
    ) {
        val sql = """
            UPDATE knowledge_documents
            SET processing_status = ?, error_message = ?, updated_at = ?
            WHERE doc_id = ?
        """.trimIndent()
        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, status)
                stmt.setString(2, errorMessage)
                stmt.setString(3, updatedAt)
                stmt.setLong(4, docId)
                stmt.executeUpdate()
            }
        }
    }

    private fun deleteChunksAndVectors(docId: Long) {
        dataSource.connection.use { conn ->
            conn.prepareStatement("SELECT chunk_id FROM document_chunks WHERE doc_id = ?").use { selectStmt ->
                selectStmt.setLong(1, docId)
                selectStmt.executeQuery().use { rs ->
                    conn.prepareStatement("DELETE FROM chunk_vectors WHERE chunk_id = ?").use { delVecStmt ->
                        while (rs.next()) {
                            delVecStmt.setLong(1, rs.getLong("chunk_id"))
                            delVecStmt.addBatch()
                        }
                        delVecStmt.executeBatch()
                    }
                }
            }
            conn.prepareStatement("DELETE FROM document_chunks WHERE doc_id = ?").use { delChunkStmt ->
                delChunkStmt.setLong(1, docId)
                delChunkStmt.executeUpdate()
            }
        }
    }

    private fun insertChunk(
        docId: Long,
        chunkIndex: Int,
        pageNumber: Int,
        content: String,
        tokenCount: Int,
        createdAt: String
    ): Long {
        val sql = """
            INSERT INTO document_chunks
                (doc_id, chunk_index, page_number, content, token_count, created_at)
            VALUES (?, ?, ?, ?, ?, ?)
        """.trimIndent()

        return dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setLong(1, docId)
                stmt.setInt(2, chunkIndex)
                stmt.setInt(3, pageNumber)
                stmt.setString(4, content)
                stmt.setInt(5, tokenCount)
                stmt.setString(6, createdAt)
                stmt.executeUpdate()
            }
            lastInsertRowId(conn)
        }
    }

    private fun insertVector(chunkId: Long, vector: FloatArray) {
        val sql = "INSERT INTO chunk_vectors (chunk_id, embedding) VALUES (?, ?)"
        val bytes = floatArrayToLittleEndianBytes(vector)
        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setLong(1, chunkId)
                stmt.setBytes(2, bytes)
                stmt.executeUpdate()
            }
        }
    }

    internal fun saveChatTurn(
        requestedSessionId: String?,
        userId: String,
        role: String,
        question: String,
        answer: String,
        sources: List<RetrievedChunk>,
        createdAt: String
    ): String {
        return dataSource.connection.use { conn: Connection ->
            val numericId = requestedSessionId?.trim()?.toLongOrNull()
            val ownedSessionId = numericId?.takeIf { sessionExists(conn, it, userId) }
            val resolvedSessionId: Long = if (ownedSessionId != null) {
                conn.prepareStatement(
                    """
                    UPDATE chat_sessions
                    SET user_role = ?, updated_at = ?
                    WHERE session_id = ? AND user_id = ?
                    """.trimIndent()
                ).use { stmt ->
                    stmt.setString(1, role)
                    stmt.setString(2, createdAt)
                    stmt.setLong(3, ownedSessionId)
                    stmt.setString(4, userId)
                    stmt.executeUpdate()
                }
                ownedSessionId
            } else {
                val titlePreview = question.trim().take(60).ifBlank { "Phiên hỏi đáp kho" }
                conn.prepareStatement(
                    """
                    INSERT INTO chat_sessions
                        (user_id, user_role, session_title, is_active, created_at, updated_at)
                    VALUES (?, ?, ?, 1, ?, ?)
                    """.trimIndent()
                ).use { stmt ->
                    stmt.setString(1, userId.ifBlank { "anonymous" })
                    stmt.setString(2, role)
                    stmt.setString(3, titlePreview)
                    stmt.setString(4, createdAt)
                    stmt.setString(5, createdAt)
                    stmt.executeUpdate()
                }
                lastInsertRowId(conn)
            }

            val sourcesJson = jsonFormatter.encodeToString(
                sources.map {
                    CitationSource(
                        documentId = it.documentId,
                        fileName = it.fileName,
                        pageNumber = it.pageNumber,
                        chunkId = it.chunkId,
                        distance = it.distance
                    )
                }
            )
            val grounded = if (sources.isNotEmpty()) 1 else 0

            conn.prepareStatement(
                """
                INSERT INTO chat_messages
                    (session_id, sender, message_content, source_documents, grounded, created_at)
                VALUES (?, ?, ?, NULL, 0, ?), (?, ?, ?, ?, ?, ?)
                """.trimIndent()
            ).use { stmt ->
                stmt.setLong(1, resolvedSessionId)
                stmt.setString(2, "USER")
                stmt.setString(3, question)
                stmt.setString(4, createdAt)

                stmt.setLong(5, resolvedSessionId)
                stmt.setString(6, "ASSISTANT")
                stmt.setString(7, answer)
                stmt.setString(8, sourcesJson)
                stmt.setInt(9, grounded)
                stmt.setString(10, createdAt)
                stmt.executeUpdate()
            }

            resolvedSessionId.toString()
        }
    }

    private fun sessionExists(conn: Connection, sessionId: Long, userId: String): Boolean {
        conn.prepareStatement(
            "SELECT 1 FROM chat_sessions WHERE session_id = ? AND user_id = ? LIMIT 1"
        ).use { stmt ->
            stmt.setLong(1, sessionId)
            stmt.setString(2, userId)
            stmt.executeQuery().use { rs ->
                return rs.next()
            }
        }
    }

    private fun lastInsertRowId(conn: Connection): Long {
        conn.createStatement().use { stmt ->
            stmt.executeQuery("SELECT last_insert_rowid();").use { rs ->
                if (rs.next()) return rs.getLong(1)
            }
        }
        error("Không lấy được last_insert_rowid() từ SQLite")
    }

    private fun floatArrayToLittleEndianBytes(values: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (v in values) {
            buffer.putFloat(v)
        }
        return buffer.array()
    }
}