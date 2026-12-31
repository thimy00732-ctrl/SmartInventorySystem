package com.smartinventory.rag.repository

import com.smartinventory.rag.llm.RetrievedChunk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class HybridSearchTest {
    @Test
    fun `rrf promotes chunks ranked by both semantic and keyword search`() {
        val semantic = listOf(
            chunk(1, distance = 0.1f),
            chunk(2, distance = 0.2f)
        )
        val keyword = listOf(
            chunk(2),
            chunk(3)
        )

        val fused = HybridSearch.reciprocalRankFusion(
            semantic = semantic,
            keyword = keyword,
            limit = 3
        )

        assertEquals(listOf(2L, 1L, 3L), fused.map { it.chunkId })
        assertEquals(0.2f, fused.first().distance)
        assertNull(fused.last().distance)
    }

    @Test
    fun `rrf is deterministic for equal scores and observes top k`() {
        val fused = HybridSearch.reciprocalRankFusion(
            semantic = listOf(chunk(9), chunk(3)),
            keyword = emptyList(),
            limit = 1
        )

        assertEquals(listOf(9L), fused.map { it.chunkId })
    }

    private fun chunk(id: Long, distance: Float? = null) =
        RetrievedChunk(
            chunkId = id,
            documentId = id,
            fileName = "$id.pdf",
            pageNumber = 1,
            content = "nội dung $id",
            distance = distance
        )
}
