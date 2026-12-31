package com.smartinventory.rag.repository

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.time.Instant
import javax.sql.DataSource

internal class RagDocumentRepository(
    private val dataSource: DataSource
) {
    private val allowedCategorySet = setOf("POLICY", "GUIDE", "FAQ", "OTHER")
    private val allowedRoleSet = setOf("ADMIN", "WAREHOUSE_STAFF")
    private val jsonFormatter = Json { encodeDefaults = true }

    fun listDocuments(role: String? = "WAREHOUSE_STAFF"): List<KnowledgeDocumentSummary> {
        val effectiveRole = RagAccessPolicy.normalizeRole(role)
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
                        if (!RagAccessPolicy.isRoleAllowed(
                                effectiveRole,
                                rs.getString("allowed_roles")
                            )
                        ) continue
                        if (effectiveRole != "ADMIN" &&
                            (rs.getInt("is_active") != 1 ||
                                rs.getString("processing_status") != "COMPLETED")
                        ) continue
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
                    if (role != null) {
                        val effectiveRole = RagAccessPolicy.normalizeRole(role)
                        if (!RagAccessPolicy.isRoleAllowed(
                                effectiveRole,
                                rs.getString("allowed_roles")
                            ) ||
                            (effectiveRole != "ADMIN" &&
                                (rs.getInt("is_active") != 1 ||
                                    rs.getString("processing_status") != "COMPLETED"))
                        ) {
                            return@use null
                        }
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

    fun setDocumentActive(docId: Long, active: Boolean): KnowledgeDocumentDetail? =
        updateDocumentMetadata(docId = docId, isActive = active)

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
                throw IOException("Không thể xóa file PDF gốc của tài liệu.")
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

    internal fun normalizeCategory(
        rawCategory: String?,
        fallback: String = "GUIDE"
    ): String {
        val upper = rawCategory?.trim()?.uppercase().orEmpty()
        return when {
            upper in allowedCategorySet -> upper
            fallback.uppercase() in allowedCategorySet -> fallback.uppercase()
            else -> "GUIDE"
        }
    }

    internal fun normalizeRolesJson(allowedRoles: String): String {
        val requestedRoles = allowedRoles
            .split(",")
            .map { it.trim().uppercase() }
            .distinct()
        require(requestedRoles.isNotEmpty() && requestedRoles.all { it in allowedRoleSet }) {
            "allowedRoles chỉ nhận ADMIN và WAREHOUSE_STAFF."
        }
        return jsonFormatter.encodeToString(requestedRoles)
    }

    internal fun deleteChunksAndVectors(docId: Long) {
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
}
