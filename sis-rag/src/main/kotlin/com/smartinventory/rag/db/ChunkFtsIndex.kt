package com.smartinventory.rag.db

import java.sql.Connection

object ChunkFtsIndex {
    fun initialize(connection: Connection) {
        connection.createStatement().use { statement ->
            statement.executeUpdate(
                """
                CREATE VIRTUAL TABLE IF NOT EXISTS document_chunks_fts
                USING fts5(content, tokenize = 'unicode61 remove_diacritics 2')
                """.trimIndent()
            )
            statement.executeUpdate(
                """
                CREATE TRIGGER IF NOT EXISTS document_chunks_fts_insert
                AFTER INSERT ON document_chunks
                BEGIN
                    INSERT INTO document_chunks_fts(rowid, content)
                    VALUES (new.chunk_id, new.content);
                END
                """.trimIndent()
            )
            statement.executeUpdate(
                """
                CREATE TRIGGER IF NOT EXISTS document_chunks_fts_update
                AFTER UPDATE OF content ON document_chunks
                BEGIN
                    DELETE FROM document_chunks_fts WHERE rowid = old.chunk_id;
                    INSERT INTO document_chunks_fts(rowid, content)
                    VALUES (new.chunk_id, new.content);
                END
                """.trimIndent()
            )
            statement.executeUpdate(
                """
                CREATE TRIGGER IF NOT EXISTS document_chunks_fts_delete
                AFTER DELETE ON document_chunks
                BEGIN
                    DELETE FROM document_chunks_fts WHERE rowid = old.chunk_id;
                END
                """.trimIndent()
            )
            statement.executeUpdate(
                """
                INSERT INTO document_chunks_fts(rowid, content)
                SELECT c.chunk_id, c.content
                FROM document_chunks c
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM document_chunks_fts f
                    WHERE f.rowid = c.chunk_id
                )
                """.trimIndent()
            )
            statement.executeUpdate(
                """
                DELETE FROM document_chunks_fts
                WHERE rowid NOT IN (SELECT chunk_id FROM document_chunks)
                """.trimIndent()
            )
        }
    }

    fun toMatchExpression(query: String): String? =
        Regex("""[\p{L}\p{N}]+""")
            .findAll(query)
            .map { it.value }
            .distinctBy(String::lowercase)
            .take(20)
            .map { "\"$it\"" }
            .toList()
            .takeIf(List<String>::isNotEmpty)
            ?.joinToString(" OR ")
}
