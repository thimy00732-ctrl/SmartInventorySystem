package com.smartinventory.rag.db

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.sqlite.SQLiteDataSource
import java.nio.file.Files

class ChunkFtsIndexTest {
    @Test
    fun `existing chunks are indexed and changes stay synchronized`() {
        val databaseFile = Files.createTempFile("rag-fts-test", ".db").toFile()
        val dataSource = SQLiteDataSource().apply {
            url = "jdbc:sqlite:${databaseFile.absolutePath}"
        }

        try {
            dataSource.connection.use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeUpdate(
                        """
                        CREATE TABLE document_chunks (
                            chunk_id INTEGER PRIMARY KEY,
                            content TEXT NOT NULL
                        )
                        """.trimIndent()
                    )
                }
                connection.prepareStatement(
                    "INSERT INTO document_chunks (chunk_id, content) VALUES (?, ?)"
                ).use { statement ->
                    statement.setLong(1, 21)
                    statement.setString(2, "Chính sách đổi trả hàng trong bảy ngày.")
                    statement.executeUpdate()
                }

                ChunkFtsIndex.initialize(connection)

                assertEquals(
                    listOf(21L),
                    searchChunkIds(connection, "CHINH sach doi tra")
                )

                connection.prepareStatement(
                    "UPDATE document_chunks SET content = ? WHERE chunk_id = ?"
                ).use { statement ->
                    statement.setString(1, "Hướng dẫn kiểm kê hàng hóa theo tháng.")
                    statement.setLong(2, 21)
                    statement.executeUpdate()
                }
                assertTrue(searchChunkIds(connection, "đổi trả").isEmpty())
                assertEquals(listOf(21L), searchChunkIds(connection, "kiem ke"))

                connection.prepareStatement(
                    "DELETE FROM document_chunks WHERE chunk_id = ?"
                ).use { statement ->
                    statement.setLong(1, 21)
                    statement.executeUpdate()
                }
                assertTrue(searchChunkIds(connection, "kiểm kê").isEmpty())
            }
        } finally {
            databaseFile.delete()
        }
    }

    @Test
    fun `query builder ignores punctuation and quotes terms safely`() {
        assertNull(ChunkFtsIndex.toMatchExpression("!@#$%^&*()"))
        assertEquals(
            "\"hàng\" OR \"kho\"",
            ChunkFtsIndex.toMatchExpression("hàng kho")
        )
    }

    private fun searchChunkIds(
        connection: java.sql.Connection,
        query: String
    ): List<Long> {
        val expression = ChunkFtsIndex.toMatchExpression(query) ?: return emptyList()
        return connection.prepareStatement(
            """
            SELECT rowid
            FROM document_chunks_fts
            WHERE document_chunks_fts MATCH ?
            ORDER BY bm25(document_chunks_fts)
            """.trimIndent()
        ).use { statement ->
            statement.setString(1, expression)
            statement.executeQuery().use { results ->
                buildList {
                    while (results.next()) add(results.getLong(1))
                }
            }
        }
    }
}
