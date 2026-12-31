package com.sis.android.ui.assistant

import com.sis.android.data.model.RagSource
import org.junit.Assert.assertEquals
import org.junit.Test

class AssistantSourcesGroupingTest {
    @Test
    fun `groups chunks from the same document and deduplicates page chunk pairs`() {
        val grouped = groupSourcesByDocument(
            listOf(
                RagSource(4, "guide.pdf", 1, 10, 0.4f),
                RagSource(4, "guide.pdf", 1, 10, 0.3f),
                RagSource(4, "guide.pdf", 2, 12, 0.5f),
                RagSource(8, "policy.pdf", 1, 20, 0.2f)
            )
        )

        assertEquals(2, grouped.size)
        assertEquals("guide.pdf", grouped[0].fileName)
        assertEquals(mapOf(1 to listOf(10L), 2 to listOf(12L)), grouped[0].pageChunks)
        assertEquals("policy.pdf", grouped[1].fileName)
    }
}
