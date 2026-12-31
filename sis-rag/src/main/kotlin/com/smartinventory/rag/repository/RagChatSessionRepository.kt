package com.smartinventory.rag.repository

import com.smartinventory.rag.llm.ConversationTurn
import com.smartinventory.rag.llm.RetrievedChunk
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.sql.Connection
import java.time.Instant
import javax.sql.DataSource

internal class RagChatSessionRepository(
    private val dataSource: DataSource
) {
    private val jsonFormatter = Json { encodeDefaults = true }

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

    fun createChatSession(
        userId: String,
        role: String,
        title: String? = null
    ): ChatSessionSummary {
        require(userId.isNotBlank()) { "Thiếu userId hợp lệ." }
        val cleanTitle = normalizeSessionTitle(title)
        val now = Instant.now().toString()

        return dataSource.connection.use { conn ->
            conn.prepareStatement(
                """
                INSERT INTO chat_sessions
                    (user_id, user_role, session_title, is_active, created_at, updated_at)
                VALUES (?, ?, ?, 1, ?, ?)
                """.trimIndent()
            ).use { stmt ->
                stmt.setString(1, userId.trim())
                stmt.setString(2, RagAccessPolicy.normalizeRole(role))
                stmt.setString(3, cleanTitle)
                stmt.setString(4, now)
                stmt.setString(5, now)
                stmt.executeUpdate()
            }
            ChatSessionSummary(
                sessionId = lastInsertRowId(conn).toString(),
                title = cleanTitle,
                turnCount = 0,
                createdAt = now,
                updatedAt = now
            )
        }
    }

    fun renameChatSession(
        sessionId: String,
        userId: String,
        title: String
    ): ChatSessionSummary? {
        val numericId = sessionId.toLongOrNull()?.takeIf { it > 0 } ?: return null
        if (userId.isBlank()) return null
        val cleanTitle = normalizeSessionTitle(title)
        val now = Instant.now().toString()

        val updated = dataSource.connection.use { conn ->
            conn.prepareStatement(
                """
                UPDATE chat_sessions
                SET session_title = ?, updated_at = ?
                WHERE session_id = ? AND user_id = ? AND is_active = 1
                """.trimIndent()
            ).use { stmt ->
                stmt.setString(1, cleanTitle)
                stmt.setString(2, now)
                stmt.setLong(3, numericId)
                stmt.setString(4, userId)
                stmt.executeUpdate() == 1
            }
        }
        return if (updated) {
            listChatSessions(userId).firstOrNull { it.sessionId == numericId.toString() }
        } else {
            null
        }
    }

    private fun normalizeSessionTitle(title: String?): String {
        val cleanTitle = title?.trim()?.takeIf(String::isNotEmpty) ?: "Phiên mới"
        require(cleanTitle.length <= 80) { "Tên phiên chat không được vượt quá 80 ký tự." }
        return cleanTitle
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

    internal fun recentConversationTurns(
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

    internal fun contextualizeFollowUp(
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
                    SET user_role = ?, updated_at = ?,
                        session_title = CASE
                            WHEN session_title IS NULL
                                OR trim(session_title) = ''
                                OR session_title = 'Phiên mới'
                            THEN ?
                            ELSE session_title
                        END
                    WHERE session_id = ? AND user_id = ?
                    """.trimIndent()
                ).use { stmt ->
                    stmt.setString(1, role)
                    stmt.setString(2, createdAt)
                    stmt.setString(3, question.trim().take(60).ifBlank { "Phiên hỏi đáp kho" })
                    stmt.setLong(4, ownedSessionId)
                    stmt.setString(5, userId)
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
}
