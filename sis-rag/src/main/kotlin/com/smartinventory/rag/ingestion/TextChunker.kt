package com.smartinventory.rag.ingestion

data class ChunkDraft(
    val chunkIndex: Int,
    val pageNumber: Int,
    val content: String,
    val tokenCount: Int
)

class TextChunker(
    private val maxChars: Int = 800,
    private val overlapChars: Int = 120,
    private val minChunkChars: Int = 40
) {
    init {
        require(maxChars > 0) { "maxChars phải lớn hơn 0" }
        require(overlapChars in 0 until maxChars) { "overlapChars phải nằm trong [0, maxChars)" }
    }

    fun chunkPages(pages: List<ExtractedPage>): List<ChunkDraft> {
        val result = ArrayList<ChunkDraft>()
        var nextIndex = 0

        for (page in pages) {
            val pageChunks = splitSinglePage(page.text)
            for (piece in pageChunks) {
                val trimmed = piece.trim()
                if (trimmed.length < minChunkChars && pageChunks.size > 1) continue
                if (trimmed.isEmpty()) continue

                result.add(
                    ChunkDraft(
                        chunkIndex = nextIndex++,
                        pageNumber = page.pageNumber,
                        content = trimmed,
                        tokenCount = estimateTokens(trimmed)
                    )
                )
            }
        }

        return result
    }

    private fun splitSinglePage(text: String): List<String> {
        if (text.length <= maxChars) {
            return listOf(text)
        }

        val chunks = mutableListOf<String>()
        var start = 0

        while (start < text.length) {
            val hardEnd = (start + maxChars).coerceAtMost(text.length)
            if (hardEnd == text.length) {
                chunks.add(text.substring(start, hardEnd))
                break
            }

            val breakPoint = findBestBreakPoint(text, start, hardEnd)
            val end = if (breakPoint > start + (maxChars / 2)) breakPoint else hardEnd
            chunks.add(text.substring(start, end))

            val nextStart = (end - overlapChars).coerceAtLeast(0)
            start = if (nextStart <= start) end else nextStart
        }

        return chunks
    }

    private fun findBestBreakPoint(text: String, start: Int, hardEnd: Int): Int {
        val searchFrom = (hardEnd - 150).coerceAtLeast(start)
        val window = text.substring(searchFrom, hardEnd)

        val delimiters = listOf("\n\n", "\n", ". ", "? ", "! ", "; ", ", ", " ")
        for (delimiter in delimiters) {
            val idx = window.lastIndexOf(delimiter)
            if (idx >= 0) {
                return searchFrom + idx + delimiter.length
            }
        }
        return hardEnd
    }

    fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        val asciiChars = text.count { it.code < 128 }
        val nonAsciiChars = text.length - asciiChars
        val estimated = (asciiChars / 4.0) + (nonAsciiChars / 1.5)
        return estimated.toInt().coerceAtLeast(1)
    }
}
