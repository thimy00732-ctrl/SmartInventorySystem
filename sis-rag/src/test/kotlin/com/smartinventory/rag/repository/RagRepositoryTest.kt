package com.smartinventory.rag.repository

import com.smartinventory.rag.ingestion.PdfChunkerService
import com.smartinventory.rag.db.ChunkFtsIndex
import com.smartinventory.rag.llm.GeminiConfig
import com.smartinventory.rag.llm.GeminiService
import com.smartinventory.rag.llm.RetrievedChunk
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.sqlite.SQLiteDataSource
import kotlinx.coroutines.runBlocking
import java.nio.file.Files

class RagRepositoryTest {
    private val databaseFile = Files.createTempFile("rag-repository-test", ".db").toFile()
    private val dataSource = SQLiteDataSource().apply {
        url = "jdbc:sqlite:${databaseFile.absolutePath}"
    }
    private val geminiService = GeminiService(
        GeminiConfig(
            apiKey = "test-key",
            embeddingModel = "models/test-embedding",
            chatModel = "models/test-chat"
        )
    )
    private val repository = RagRepository(dataSource, PdfChunkerService(), geminiService)

    @BeforeEach
    fun createSchema() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    """
                    CREATE TABLE knowledge_documents (
                        doc_id INTEGER PRIMARY KEY,
                        title TEXT NOT NULL,
                        file_name TEXT NOT NULL,
                        file_path TEXT NOT NULL DEFAULT '',
                        file_size INTEGER NOT NULL DEFAULT 0,
                        file_hash TEXT,
                        category TEXT NOT NULL,
                        processing_status TEXT NOT NULL,
                        is_active INTEGER NOT NULL,
                        allowed_roles TEXT,
                        error_message TEXT,
                        uploaded_by TEXT NOT NULL DEFAULT '',
                        created_at TEXT NOT NULL DEFAULT '',
                        updated_at TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    CREATE TABLE document_chunks (
                        chunk_id INTEGER PRIMARY KEY,
                        doc_id INTEGER NOT NULL,
                        chunk_index INTEGER NOT NULL,
                        page_number INTEGER,
                        token_count INTEGER,
                        content TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    CREATE TABLE chunk_vectors (
                        chunk_id INTEGER PRIMARY KEY,
                        embedding BLOB NOT NULL
                    )
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    CREATE TABLE chat_sessions (
                        session_id INTEGER PRIMARY KEY AUTOINCREMENT,
                        user_id TEXT NOT NULL,
                        user_role TEXT NOT NULL,
                        session_title TEXT,
                        is_active INTEGER NOT NULL,
                        created_at TEXT NOT NULL,
                        updated_at TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    CREATE TABLE chat_messages (
                        message_id INTEGER PRIMARY KEY AUTOINCREMENT,
                        session_id INTEGER NOT NULL,
                        sender TEXT NOT NULL,
                        message_content TEXT NOT NULL,
                        source_documents TEXT,
                        grounded INTEGER NOT NULL,
                        created_at TEXT NOT NULL,
                        FOREIGN KEY (session_id) REFERENCES chat_sessions(session_id)
                            ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
            }
            ChunkFtsIndex.initialize(connection)
        }
    }

    @AfterEach
    fun cleanUp() {
        geminiService.close()
        databaseFile.delete()
    }

    @Test
    fun `staff listing is role filtered while admin can manage every document`() {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO knowledge_documents
                    (doc_id, title, file_name, category, processing_status, is_active, allowed_roles)
                VALUES (?, ?, ?, 'GUIDE', 'COMPLETED', 1, ?)
                """.trimIndent()
            ).use { statement ->
                listOf(
                    Triple(1, "Admin", "admin.pdf") to """["ADMIN"]""",
                    Triple(2, "Staff", "staff.pdf") to """["WAREHOUSE_STAFF"]""",
                    Triple(3, "Shared", "shared.pdf") to """["ADMIN","WAREHOUSE_STAFF"]""",
                    Triple(4, "Malformed", "malformed.pdf") to "invalid"
                ).forEach { (document, allowedRoles) ->
                    statement.setInt(1, document.first)
                    statement.setString(2, document.second)
                    statement.setString(3, document.third)
                    statement.setString(4, allowedRoles)
                    statement.addBatch()
                }
                statement.executeBatch()
            }
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    """
                    INSERT INTO knowledge_documents
                        (doc_id, title, file_name, category, processing_status, is_active, allowed_roles)
                    VALUES
                        (5, 'Inactive', 'inactive.pdf', 'GUIDE', 'COMPLETED', 0,
                            '["WAREHOUSE_STAFF"]'),
                        (6, 'Failed', 'failed.pdf', 'GUIDE', 'FAILED', 1,
                            '["WAREHOUSE_STAFF"]')
                    """.trimIndent()
                )
            }
        }

        assertEquals(
            setOf("staff.pdf", "shared.pdf"),
            repository.listDocuments("WAREHOUSE_STAFF").map { it.fileName }.toSet()
        )
        assertEquals(
            setOf(
                "admin.pdf", "staff.pdf", "shared.pdf", "malformed.pdf",
                "inactive.pdf", "failed.pdf"
            ),
            repository.listDocuments("ADMIN").map { it.fileName }.toSet()
        )
        assertTrue(repository.listDocuments("WAREHOUSE_STAFF").none { it.fileName == "admin.pdf" })
        assertTrue(repository.listDocuments("WAREHOUSE_STAFF").none { it.fileName == "malformed.pdf" })
        assertTrue(repository.listDocuments("WAREHOUSE_STAFF").none { it.fileName == "inactive.pdf" })
        assertTrue(repository.listDocuments("WAREHOUSE_STAFF").none { it.fileName == "failed.pdf" })
    }

    @Test
    fun `document details respect role access but admin can inspect all documents`() {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO knowledge_documents
                    (doc_id, title, file_name, category, processing_status, is_active, allowed_roles)
                VALUES
                    (1, 'Admin', 'admin.pdf', 'GUIDE', 'COMPLETED', 1, '["ADMIN"]'),
                    (2, 'Staff', 'staff.pdf', 'GUIDE', 'COMPLETED', 1, '["WAREHOUSE_STAFF"]'),
                    (3, 'Inactive', 'inactive.pdf', 'GUIDE', 'COMPLETED', 0,
                        '["WAREHOUSE_STAFF"]'),
                    (4, 'Failed', 'failed.pdf', 'GUIDE', 'FAILED', 1,
                        '["WAREHOUSE_STAFF"]')
                """.trimIndent()
            ).executeUpdate()
        }

        assertNull(repository.getDocumentDetail(1, includeChunks = false, role = "WAREHOUSE_STAFF"))
        assertEquals(
            "admin.pdf",
            repository.getDocumentDetail(1, includeChunks = false, role = "ADMIN")?.fileName
        )
        assertEquals(
            "staff.pdf",
            repository.getDocumentDetail(2, includeChunks = false, role = "ADMIN")?.fileName
        )
        assertNull(repository.getDocumentDetail(3, includeChunks = false, role = "WAREHOUSE_STAFF"))
        assertNull(repository.getDocumentDetail(4, includeChunks = false, role = "WAREHOUSE_STAFF"))
        assertEquals(
            "inactive.pdf",
            repository.getDocumentDetail(3, includeChunks = false, role = "ADMIN")?.fileName
        )
    }

    @Test
    fun `Vietnamese keyword search ignores accents and filters access activity and processing state`() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    """
                    INSERT INTO knowledge_documents
                        (doc_id, title, file_name, category, processing_status, is_active, allowed_roles)
                    VALUES
                        (10, 'Nhân viên', 'staff.pdf', 'GUIDE', 'COMPLETED', 1, '["WAREHOUSE_STAFF"]'),
                        (11, 'Quản trị', 'admin.pdf', 'GUIDE', 'COMPLETED', 1, '["ADMIN"]'),
                        (12, 'Ngừng dùng', 'inactive.pdf', 'GUIDE', 'COMPLETED', 0, '["WAREHOUSE_STAFF"]'),
                        (13, 'Đang xử lý', 'processing.pdf', 'GUIDE', 'PROCESSING', 1, '["WAREHOUSE_STAFF"]'),
                        (14, 'Role sai', 'malformed-role.pdf', 'GUIDE', 'COMPLETED', 1,
                            '["WAREHOUSE_STAFF","UNKNOWN"]')
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    INSERT INTO document_chunks
                        (chunk_id, doc_id, chunk_index, page_number, token_count, content)
                    VALUES
                        (100, 10, 0, 3, 10, 'Chính sách đổi trả hàng trong bảy ngày.'),
                        (101, 11, 0, 2, 10, 'Chính sách đổi trả dành cho quản trị viên.'),
                        (102, 12, 0, 1, 10, 'Chính sách đổi trả của tài liệu ngừng dùng.'),
                        (103, 13, 0, 1, 10, 'Chính sách đổi trả đang xử lý.'),
                        (104, 14, 0, 1, 10, 'Chính sách đổi trả có quyền không hợp lệ.')
                    """.trimIndent()
                )
            }
        }

        val staffResults = repository.searchKeywordChunks(
            question = "CHINH sach DOI TRA?",
            role = "WAREHOUSE_STAFF",
            limit = 10
        )
        val adminResults = repository.searchKeywordChunks(
            question = "chính sách đổi trả",
            role = "ADMIN",
            limit = 10
        )

        assertEquals(listOf(100L), staffResults.map { it.chunkId })
        assertEquals(setOf(100L, 101L, 104L), adminResults.map { it.chunkId }.toSet())
        assertTrue(repository.searchKeywordChunks("!!!", "ADMIN", 10).isEmpty())
    }

    @Test
    fun `Vietnamese evaluation fixtures meet MRR threshold and preserve citation metadata`() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    """
                    INSERT INTO knowledge_documents
                        (doc_id, title, file_name, category, processing_status, is_active, allowed_roles)
                    VALUES
                        (21, 'Đổi trả', 'doi-tra.pdf', 'POLICY', 'COMPLETED', 1,
                            '["ADMIN","WAREHOUSE_STAFF"]'),
                        (22, 'Nhập kho', 'nhap-kho.pdf', 'GUIDE', 'COMPLETED', 1,
                            '["ADMIN","WAREHOUSE_STAFF"]'),
                        (23, 'Bảo quản', 'bao-quan.pdf', 'GUIDE', 'COMPLETED', 1,
                            '["ADMIN","WAREHOUSE_STAFF"]')
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    INSERT INTO document_chunks
                        (chunk_id, doc_id, chunk_index, page_number, token_count, content)
                    VALUES
                        (201, 21, 0, 4, 20,
                            'Khách hàng được đổi trả sản phẩm trong vòng bảy ngày kể từ ngày nhận.'),
                        (202, 22, 0, 2, 20,
                            'Nhân viên cần kiểm đếm số lượng và đối chiếu mã hàng khi nhập kho.'),
                        (203, 23, 0, 7, 20,
                            'Bảo quản hàng hóa ở nhiệt độ khô ráo, tránh ánh nắng trực tiếp.')
                    """.trimIndent()
                )
            }
        }

        val evaluationCases = listOf(
            "bao lâu đổi trả hàng" to 201L,
            "kiểm đếm số lượng nhập kho" to 202L,
            "nhiệt độ bảo quản hàng hóa" to 203L
        )
        val reciprocalRanks = evaluationCases.map { (question, expectedChunkId) ->
            val ranked = repository.searchKeywordChunks(
                question = question,
                role = "WAREHOUSE_STAFF",
                limit = 5
            )
            val rank = ranked.indexOfFirst { it.chunkId == expectedChunkId } + 1
            if (rank == 0) 0.0 else 1.0 / rank
        }

        val meanReciprocalRank = reciprocalRanks.average()
        assertTrue(
            meanReciprocalRank >= 0.8,
            "Vietnamese fixture MRR@5 was $meanReciprocalRank"
        )

        val noData = repository.searchKeywordChunks(
            question = "tàu vũ trụ",
            role = "WAREHOUSE_STAFF",
            limit = 5
        )
        assertTrue(noData.isEmpty())

        val ambiguous = repository.searchKeywordChunks(
            question = "hàng",
            role = "WAREHOUSE_STAFF",
            limit = 5
        )
        assertEquals(3, ambiguous.size)
        assertTrue(ambiguous.all { it.fileName.endsWith(".pdf") && it.pageNumber > 0 })
    }

    @Test
    fun `soft delete deactivates document and permanent delete removes its PDF`() {
        val sourcePdf = Files.createTempFile("rag-document-delete", ".pdf").toFile()
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO knowledge_documents
                    (doc_id, title, file_name, file_path, category, processing_status, is_active, allowed_roles)
                VALUES (1, 'Policy', 'policy.pdf', ?, 'POLICY', 'COMPLETED', 1, '["ADMIN"]')
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, sourcePdf.absolutePath)
                statement.executeUpdate()
            }
        }

        assertTrue(repository.setDocumentActive(1, active = false)?.isActive == 0)
        assertTrue(sourcePdf.exists())
        assertTrue(repository.deleteDocument(1))
        assertNull(repository.getDocumentDetail(1, includeChunks = false))
        assertTrue(!sourcePdf.exists())
    }

    @Test
    fun `failed replacement PDF leaves the current document intact`() = runBlocking {
        val currentPdf = Files.createTempFile("rag-current-document", ".pdf").toFile()
        val invalidPdf = Files.createTempFile("rag-invalid-replacement", ".pdf").toFile()
        try {
            Files.write(invalidPdf.toPath(), "not a PDF".toByteArray())
            dataSource.connection.use { connection ->
                connection.prepareStatement(
                    """
                    INSERT INTO knowledge_documents
                        (doc_id, title, file_name, file_path, file_size, file_hash, category,
                         processing_status, is_active, allowed_roles)
                    VALUES (1, 'Current title', 'current.pdf', ?, 100, 'current-hash',
                            'POLICY', 'COMPLETED', 1, '["ADMIN"]')
                    """.trimIndent()
                ).use { statement ->
                    statement.setString(1, currentPdf.absolutePath)
                    statement.executeUpdate()
                }
            }

            val response = repository.ingestPdf(
                pdfFile = invalidPdf,
                replaceDocumentId = 1
            )

            assertEquals("FAILED", response.status)
            assertEquals(1, response.documentId)
            val current = repository.getDocumentDetail(1, includeChunks = false)
            assertEquals("current-hash", current?.fileHash)
            assertEquals(currentPdf.absolutePath, current?.filePath)
            assertEquals("COMPLETED", current?.processingStatus)
        } finally {
            currentPdf.delete()
            invalidPdf.delete()
        }
    }

    @Test
    fun `unreadable uploaded PDF is listed as failed and its original file is retained`() = runBlocking {
        val invalidPdf = Files.createTempFile("rag-invalid-upload", ".pdf").toFile()
        try {
            Files.write(invalidPdf.toPath(), "not a PDF".toByteArray())

            val response = repository.ingestPdf(
                pdfFile = invalidPdf,
                allowedRoles = "ADMIN,WAREHOUSE_STAFF",
                titleOverride = "Hướng dẫn kho",
                displayFileName = "guide.pdf"
            )

            assertEquals("FAILED", response.status)
            assertTrue(response.documentId > 0)
            val stored = repository.getDocumentDetail(
                response.documentId,
                includeChunks = false,
                role = "ADMIN"
            )
            assertEquals("guide.pdf", stored?.fileName)
            assertEquals("FAILED", stored?.processingStatus)
            assertEquals("Hướng dẫn kho", stored?.title)
            assertNull(stored?.fileHash)
            assertEquals(invalidPdf.absolutePath, stored?.filePath)
            assertTrue(invalidPdf.exists())
        } finally {
            invalidPdf.delete()
        }
    }

    @Test
    fun `a user cannot continue another user's chat session`() {
        val otherUsersSessionId = dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO chat_sessions
                    (user_id, user_role, session_title, is_active, created_at, updated_at)
                VALUES ('user-2', 'ADMIN', 'Private', 1, 'now', 'now')
                """.trimIndent()
            ).executeUpdate()
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT last_insert_rowid()").use { result ->
                    result.next()
                    result.getLong(1).toString()
                }
            }
        }

        val returnedSessionId = repository.saveChatTurn(
            requestedSessionId = otherUsersSessionId,
            userId = "user-1",
            role = "WAREHOUSE_STAFF",
            question = "Question",
            answer = "Answer",
            sources = emptyList<RetrievedChunk>(),
            createdAt = "later"
        )

        assertNotEquals(otherUsersSessionId, returnedSessionId)
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "SELECT user_id FROM chat_sessions WHERE session_id = ?"
            ).use { statement ->
                statement.setLong(1, returnedSessionId.toLong())
                statement.executeQuery().use { result ->
                    assertTrue(result.next())
                    assertEquals("user-1", result.getString("user_id"))
                }
            }
            connection.prepareStatement(
                "SELECT COUNT(*) FROM chat_messages WHERE session_id = ?"
            ).use { statement ->
                statement.setLong(1, otherUsersSessionId.toLong())
                statement.executeQuery().use { result ->
                    result.next()
                    assertEquals(0, result.getInt(1))
                }
            }
    }
}

    @Test
    fun `chat history is ordered and isolated by user`() {
        val ownedSessionId = insertChatSession("user-1", "Hướng dẫn nhập kho")
        val privateSessionId = insertChatSession("user-2", "Riêng tư")
        insertChatMessage(ownedSessionId, "USER", "Nhập kho thế nào?")
        insertChatMessage(
            ownedSessionId,
            "ASSISTANT",
            "Thực hiện theo hướng dẫn.",
            """[{"documentId":1,"fileName":"guide.pdf","pageNumber":2,"chunkId":8,"distance":0.1}]"""
        )

        val sessions = repository.listChatSessions("user-1")
        assertEquals(listOf(ownedSessionId), sessions.map { it.sessionId })
        assertEquals(1, sessions.single().turnCount)

        val history = repository.getChatSession(ownedSessionId, "user-1")
        assertEquals(listOf("USER", "ASSISTANT"), history?.messages?.map { it.sender })
        assertEquals("guide.pdf", history?.messages?.last()?.sources?.single()?.fileName)
        assertNull(repository.getChatSession(privateSessionId, "user-1"))
    }

    @Test
    fun `chat sessions can be created empty and renamed only by their owner`() {
        val created = repository.createChatSession("user-1", "WAREHOUSE_STAFF")

        assertEquals("Phiên mới", created.title)
        assertEquals(0, created.turnCount)
        assertTrue(repository.getChatSession(created.sessionId, "user-1")?.messages.isNullOrEmpty())
        assertNull(repository.renameChatSession(created.sessionId, "user-2", "Không thuộc quyền"))

        val renamed = repository.renameChatSession(created.sessionId, "user-1", "Kiểm kê tháng 12")
        assertEquals("Kiểm kê tháng 12", renamed?.title)

        repository.saveChatTurn(
            requestedSessionId = created.sessionId,
            userId = "user-1",
            role = "WAREHOUSE_STAFF",
            question = "Làm sao kiểm kê hàng?",
            answer = "Theo quy trình.",
            sources = emptyList(),
            createdAt = "2026-12-16T00:00:00Z"
        )

        assertEquals(
            "Kiểm kê tháng 12",
            repository.listChatSessions("user-1").single().title
        )
        assertEquals(
            "Làm sao kiểm kê hàng?",
            repository.getChatSession(created.sessionId, "user-1")?.messages?.first()?.content
        )
    }

    @Test
    fun `first question provides a title for a newly created default session`() {
        val created = repository.createChatSession("user-1", "ADMIN")

        repository.saveChatTurn(
            requestedSessionId = created.sessionId,
            userId = "user-1",
            role = "ADMIN",
            question = "Quy trình nhập hàng là gì?",
            answer = "Theo tài liệu.",
            sources = emptyList(),
            createdAt = "2026-12-16T00:00:00Z"
        )

        assertEquals(
            "Quy trình nhập hàng là gì?",
            repository.listChatSessions("user-1").single().title
        )
    }

    @Test
    fun `chat deletion removes messages but cannot delete another user's session`() {
        val ownedSessionId = insertChatSession("user-1", "Cần xóa")
        val anotherOwnedSessionId = insertChatSession("user-1", "Xóa toàn bộ")
        val privateSessionId = insertChatSession("user-2", "Không được xóa")
        insertChatMessage(ownedSessionId, "USER", "Câu hỏi")
        insertChatMessage(privateSessionId, "USER", "Riêng tư")

        assertFalse(repository.deleteChatSession(privateSessionId, "user-1"))
        assertTrue(repository.deleteChatSession(ownedSessionId, "user-1"))
        assertEquals(0, countChatMessages(ownedSessionId))
        assertEquals(1, repository.deleteAllChatSessions("user-1"))
        assertEquals(0, countChatMessages(anotherOwnedSessionId))
        assertEquals(
            listOf(privateSessionId),
            repository.listChatSessions("user-2").map { it.sessionId }
        )
        assertEquals(1, countChatMessages(privateSessionId))
    }

    private fun insertChatSession(userId: String, title: String): String =
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO chat_sessions
                    (user_id, user_role, session_title, is_active, created_at, updated_at)
                VALUES (?, 'ADMIN', ?, 1, '2025-01-01', '2025-01-01')
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, userId)
                statement.setString(2, title)
                statement.executeUpdate()
            }
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT last_insert_rowid()").use { result ->
                    result.next()
                    result.getLong(1).toString()
                }
            }
        }

    private fun insertChatMessage(
        sessionId: String,
        sender: String,
        content: String,
        sources: String? = null
    ) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO chat_messages
                    (session_id, sender, message_content, source_documents, grounded, created_at)
                VALUES (?, ?, ?, ?, 0, '2025-01-01')
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, sessionId.toLong())
                statement.setString(2, sender)
                statement.setString(3, content)
                statement.setString(4, sources)
                statement.executeUpdate()
            }
        }
    }

    private fun countChatMessages(sessionId: String): Int =
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "SELECT COUNT(*) FROM chat_messages WHERE session_id = ?"
            ).use { statement ->
                statement.setLong(1, sessionId.toLong())
                statement.executeQuery().use { result ->
                    result.next()
                    result.getInt(1)
                }
            }
        }
}
