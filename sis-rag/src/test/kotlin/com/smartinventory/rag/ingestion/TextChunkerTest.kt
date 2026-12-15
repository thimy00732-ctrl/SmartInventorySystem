package com.smartinventory.rag.ingestion

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TextChunkerTest {
    @Test
    fun `chunks stay within each source page`() {
        val chunker = TextChunker(
            maxTokens = 12,
            overlapTokens = 2
        )

        val chunks = chunker.chunkPages(
            listOf(
                ExtractedPage(2, "Quy trình nhập hàng gồm bước tiếp nhận và kiểm đếm."),
                ExtractedPage(5, "Quy trình xuất hàng cần xác nhận người nhận.")
            )
        )

        assertEquals(listOf(2, 5), chunks.map { it.pageNumber }.distinct())
        assertTrue(chunks.all { it.tokenCount <= 12 })
    }

    @Test
    fun `long content is split near sentence boundaries with token overlap`() {
        val chunker = TextChunker(
            maxTokens = 16,
            overlapTokens = 4
        )
        val text = (1..18).joinToString(" ") {
            "Bước $it kiểm tra số lượng hàng."
        }

        val chunks = chunker.chunkPages(listOf(ExtractedPage(1, text)))

        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.tokenCount <= 16 })
        assertTrue(
            chunks.zipWithNext().all { (left, right) ->
                left.content.split(Regex("\\s+")).takeLast(3)
                    .any { token -> right.content.split(Regex("\\s+")).take(5).contains(token) }
            },
            "Adjacent chunks should preserve some trailing context."
        )
    }

    @Test
    fun `paragraph and heading boundaries are kept in chunk text`() {
        val chunker = TextChunker(maxTokens = 100, overlapTokens = 10)
        val text = "QUY TRÌNH NHẬP KHO\nBước một kiểm đếm hàng.\n\nBước hai xác nhận phiếu."

        val chunks = chunker.chunkPages(listOf(ExtractedPage(4, text)))

        assertEquals(1, chunks.size)
        assertTrue(chunks.single().content.contains("QUY TRÌNH NHẬP KHO"))
        assertTrue(chunks.single().content.contains("Bước hai xác nhận phiếu."))
    }
}
