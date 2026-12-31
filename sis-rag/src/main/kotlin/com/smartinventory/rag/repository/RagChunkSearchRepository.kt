package com.smartinventory.rag.repository

import com.smartinventory.rag.db.ChunkFtsIndex
import com.smartinventory.rag.llm.RetrievedChunk
import javax.sql.DataSource

internal class RagChunkSearchRepository(
    private val dataSource: DataSource
) {
    internal fun searchSemanticChunks(
        queryVectorBytes: ByteArray,
        role: String,
        limit: Int,
        documentId: Long?
    ): List<RetrievedChunk> {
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
              AND ${RagAccessPolicy.roleSqlPredicate}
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
              AND ${RagAccessPolicy.roleSqlPredicate}
            ORDER BY distance ASC
            LIMIT ?
            """.trimIndent()
        }

        return dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setBytes(1, queryVectorBytes)
                if (documentId == null) {
                    stmt.setInt(2, limit)
                    stmt.setString(3, role)
                    stmt.setString(4, role)
                } else {
                    stmt.setLong(2, documentId)
                    stmt.setInt(3, limit)
                    stmt.setString(4, role)
                    stmt.setString(5, role)
                }
                stmt.executeQuery().use { rs ->
                    val results = mutableListOf<RetrievedChunk>()
                    while (rs.next()) {
                        val allowedRolesRaw = rs.getString("allowed_roles")
                        if (!RagAccessPolicy.isRoleAllowed(role, allowedRolesRaw)) continue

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

    internal fun searchKeywordChunks(
        question: String,
        role: String,
        limit: Int,
        documentId: Long? = null
    ): List<RetrievedChunk> {
        val matchExpression = ChunkFtsIndex.toMatchExpression(question) ?: return emptyList()
        val sql = if (documentId == null) {
            """
            SELECT c.chunk_id, c.doc_id, d.file_name, c.page_number, c.content,
                   d.allowed_roles
            FROM document_chunks_fts
            JOIN document_chunks c ON c.chunk_id = document_chunks_fts.rowid
            JOIN knowledge_documents d ON d.doc_id = c.doc_id
            WHERE document_chunks_fts MATCH ?
              AND d.is_active = 1
              AND d.processing_status = 'COMPLETED'
              AND ${RagAccessPolicy.roleSqlPredicate}
            ORDER BY bm25(document_chunks_fts) ASC, c.chunk_id ASC
            LIMIT ?
            """.trimIndent()
        } else {
            """
            SELECT c.chunk_id, c.doc_id, d.file_name, c.page_number, c.content,
                   d.allowed_roles
            FROM document_chunks_fts
            JOIN document_chunks c ON c.chunk_id = document_chunks_fts.rowid
            JOIN knowledge_documents d ON d.doc_id = c.doc_id
            WHERE document_chunks_fts MATCH ?
              AND d.doc_id = ?
              AND d.is_active = 1
              AND d.processing_status = 'COMPLETED'
              AND ${RagAccessPolicy.roleSqlPredicate}
            ORDER BY bm25(document_chunks_fts) ASC, c.chunk_id ASC
            LIMIT ?
            """.trimIndent()
        }

        return dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, matchExpression)
                if (documentId == null) {
                    stmt.setString(2, role)
                    stmt.setString(3, role)
                    stmt.setInt(4, limit)
                } else {
                    stmt.setLong(2, documentId)
                    stmt.setString(3, role)
                    stmt.setString(4, role)
                    stmt.setInt(5, limit)
                }
                stmt.executeQuery().use { rs ->
                    buildList {
                        while (rs.next()) {
                            val allowedRolesRaw = rs.getString("allowed_roles")
                            if (!RagAccessPolicy.isRoleAllowed(role, allowedRolesRaw)) continue
                            add(
                                RetrievedChunk(
                                    chunkId = rs.getLong("chunk_id"),
                                    documentId = rs.getLong("doc_id"),
                                    fileName = rs.getString("file_name") ?: "",
                                    pageNumber = rs.getInt("page_number"),
                                    content = rs.getString("content") ?: ""
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
