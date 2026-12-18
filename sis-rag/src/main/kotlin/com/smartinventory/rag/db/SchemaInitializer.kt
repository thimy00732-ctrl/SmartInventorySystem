package com.smartinventory.rag.db

import java.sql.Connection

object SchemaInitializer {
    fun createAllTables(conn: Connection, vectorDimension: Int) {
        conn.createStatement().use { stmt ->
            // 1. knowledge_documents
            stmt.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS knowledge_documents (
                    doc_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    title TEXT NOT NULL,
                    file_name TEXT NOT NULL,
                    file_path TEXT NOT NULL,
                    file_size INTEGER NOT NULL DEFAULT 0,
                    file_hash TEXT,
                    category TEXT NOT NULL DEFAULT 'GUIDE'
                        CHECK (category IN ('POLICY', 'GUIDE', 'FAQ', 'OTHER')),
                    allowed_roles TEXT NOT NULL DEFAULT '["ADMIN"]',
                    uploaded_by TEXT NOT NULL,
                    is_active INTEGER NOT NULL DEFAULT 1
                        CHECK (is_active IN (0, 1)),
                    processing_status TEXT NOT NULL DEFAULT 'PENDING'
                        CHECK (processing_status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED')),
                    error_message TEXT,
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                );
                """.trimIndent()
            )
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_documents_active ON knowledge_documents(is_active);")
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_documents_category ON knowledge_documents(category);")
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_documents_status ON knowledge_documents(processing_status);")
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_documents_hash ON knowledge_documents(file_hash);")

            // 2. document_chunks
            stmt.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS document_chunks (
                    chunk_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    doc_id INTEGER NOT NULL,
                    chunk_index INTEGER NOT NULL,
                    page_number INTEGER,
                    content TEXT NOT NULL,
                    token_count INTEGER DEFAULT 0,
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (doc_id)
                        REFERENCES knowledge_documents(doc_id)
                        ON DELETE CASCADE,
                    UNIQUE(doc_id, chunk_index)
                );
                """.trimIndent()
            )
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_chunks_document ON document_chunks(doc_id);")
            ChunkFtsIndex.initialize(conn)

            // 3. chat_sessions
            stmt.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS chat_sessions (
                    session_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id TEXT NOT NULL,
                    user_role TEXT NOT NULL
                        CHECK (user_role IN ('ADMIN', 'WAREHOUSE_STAFF')),
                    session_title TEXT,
                    is_active INTEGER NOT NULL DEFAULT 1
                        CHECK (is_active IN (0, 1)),
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                );
                """.trimIndent()
            )
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_sessions_user ON chat_sessions(user_id);")
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_sessions_updated ON chat_sessions(updated_at);")

            // 4. chat_messages
            stmt.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS chat_messages (
                    message_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    session_id INTEGER NOT NULL,
                    sender TEXT NOT NULL
                        CHECK (sender IN ('USER', 'ASSISTANT')),
                    message_content TEXT NOT NULL,
                    source_documents TEXT,
                    grounded INTEGER NOT NULL DEFAULT 0
                        CHECK (grounded IN (0, 1)),
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (session_id)
                        REFERENCES chat_sessions(session_id)
                        ON DELETE CASCADE
                );
                """.trimIndent()
            )
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_messages_session ON chat_messages(session_id, created_at);")

            // 5. chunk_vectors (virtual table sqlite-vec)
            stmt.executeUpdate(
                """
                CREATE VIRTUAL TABLE IF NOT EXISTS chunk_vectors
                USING vec0(
                    chunk_id INTEGER PRIMARY KEY,
                    embedding FLOAT[$vectorDimension]
                );
                """.trimIndent()
            )
        }
    }
}
