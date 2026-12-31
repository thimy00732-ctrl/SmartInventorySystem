package com.smartinventory.rag.repository

import com.smartinventory.rag.ingestion.PdfChunkerService
import com.smartinventory.rag.llm.GeminiService
import com.smartinventory.rag.llm.GeminiServiceException
import com.smartinventory.rag.llm.GeminiTimeoutException
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.sql.Connection
import java.time.Instant
import javax.sql.DataSource

internal class RagDocumentIngestionService(
    private val dataSource: DataSource,
    private val pdfChunkerService: PdfChunkerService,
    private val geminiService: GeminiService,
    private val documentRepository: RagDocumentRepository
) {
    private val logger = java.util.logging.Logger.getLogger(RagDocumentIngestionService::class.java.name)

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
                category = documentRepository.normalizeCategory(category),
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
            message = message,
            errorCode = "UNREADABLE_PDF"
        )
    }

    private fun embeddingFailure(
        documentId: Long,
        fileName: String,
        fileHash: String,
        chunkCount: Int,
        exception: GeminiServiceException
    ): DocumentIngestResponse {
        logger.warning(
            "Không thể tạo embedding cho tài liệu (${exception.javaClass.simpleName})."
        )
        val timedOut = exception is GeminiTimeoutException
        return DocumentIngestResponse(
            documentId = documentId,
            fileName = fileName,
            fileHash = fileHash,
            status = "FAILED",
            chunkCount = chunkCount,
            message = if (timedOut) {
                "Gemini quá thời gian tạo embedding. Vui lòng thử lại."
            } else {
                "Gemini không thể tạo embedding cho tài liệu. Vui lòng thử lại."
            },
            errorCode = if (timedOut) "GEMINI_TIMEOUT" else "EMBEDDING_FAILED"
        )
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

    suspend fun ingestPdf(
        pdfFile: File,
        allowedRoles: String = "ADMIN,WAREHOUSE_STAFF",
        uploadedBy: String = "SYSTEM",
        category: String = "GUIDE",
        titleOverride: String? = null,
        displayFileName: String? = null,
        replaceDocumentId: Long? = null
    ): DocumentIngestResponse {
        val allowedRolesJson = documentRepository.normalizeRolesJson(allowedRoles)
        val fileName = displayFileName?.trim()?.takeIf { it.isNotEmpty() } ?: pdfFile.name
        val title = titleOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: fileName.substringBeforeLast(".").ifBlank { fileName }
        val cleanCategory = documentRepository.normalizeCategory(category, fallback = "GUIDE")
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
            documentRepository.getDocumentDetail(it, includeChunks = false)?.filePath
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
                    message = failMsg,
                    errorCode = "NO_EXTRACTABLE_TEXT"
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
                message = failMsg,
                errorCode = "NO_EXTRACTABLE_TEXT"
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
            } catch (exception: GeminiServiceException) {
                return embeddingFailure(
                    documentId = replaceDocumentId,
                    fileName = fileName,
                    fileHash = ingestion.fileHash,
                    chunkCount = countChunks(replaceDocumentId),
                    exception = exception
                )
            } catch (exception: Exception) {
                logger.warning(
                    "Không thể tạo embedding cho nội dung thay thế (${exception.javaClass.simpleName})."
                )
                return DocumentIngestResponse(
                    documentId = replaceDocumentId,
                    fileName = fileName,
                    fileHash = ingestion.fileHash,
                    status = "FAILED",
                    chunkCount = countChunks(replaceDocumentId),
                    message = "Không thể tạo embedding cho nội dung mới. Vui lòng thử lại.",
                    errorCode = "EMBEDDING_FAILED"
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
            documentRepository.deleteChunksAndVectors(docId)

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
        } catch (ex: CancellationException) {
            documentRepository.deleteChunksAndVectors(docId)
            updateDocumentStatus(
                docId = docId,
                status = "FAILED",
                errorMessage = "Xử lý tài liệu bị hủy.",
                updatedAt = Instant.now().toString()
            )
            throw ex
        } catch (ex: GeminiServiceException) {
            documentRepository.deleteChunksAndVectors(docId)
            updateDocumentStatus(
                docId = docId,
                status = "FAILED",
                errorMessage = ex.message,
                updatedAt = Instant.now().toString()
            )
            embeddingFailure(
                documentId = docId,
                fileName = fileName,
                fileHash = ingestion.fileHash,
                chunkCount = 0,
                exception = ex
            )
        } catch (ex: Exception) {
            logger.log(
                java.util.logging.Level.SEVERE,
                "Không thể ghi chỉ mục cho tài liệu PDF.",
                ex
            )
            documentRepository.deleteChunksAndVectors(docId)
            val errMsg = ex.message ?: "Lỗi trong quá trình lưu chỉ mục."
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
                message = "Không thể lưu chỉ mục tài liệu. Vui lòng thử lại.",
                errorCode = "INDEXING_FAILED"
            )
        }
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
