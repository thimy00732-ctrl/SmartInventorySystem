package com.smartinventory.rag.ingestion

import kotlin.math.ceil

data class ChunkDraft(
    val chunkIndex: Int,
    val pageNumber: Int,
    val content: String,
    val tokenCount: Int
)

class TextChunker(
    private val maxTokens: Int = 500,
    private val overlapTokens: Int = 80
) {
    init {
        require(maxTokens > 0) { "maxTokens phải lớn hơn 0" }
        require(overlapTokens in 0 until maxTokens) {
            "overlapTokens phải nằm trong [0, maxTokens)"
        }
    }

    fun chunkPages(pages: List<ExtractedPage>): List<ChunkDraft> {
        val result = ArrayList<ChunkDraft>()
        var nextIndex = 0

        for (page in pages) {
            for (content in chunkPage(page.text)) {
                val trimmed = content.trim()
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

    private fun chunkPage(text: String): List<String> {
        val units = text.trim()
            .split(Regex("\\n\\s*\\n+"))
            .flatMap(::splitParagraph)
            .flatMap(::splitOversizedUnit)
        if (units.isEmpty()) return emptyList()

        val chunks = mutableListOf<String>()
        var current = StringBuilder()

        for (unit in units) {
            val separator = if (current.isEmpty()) "" else unit.separatorBefore
            val candidate = current.toString() + separator + unit.text
            if (current.isEmpty() || estimateTokens(candidate) <= maxTokens) {
                current = StringBuilder(candidate)
                continue
            }

            chunks.add(current.toString().trim())
            val overlapBudget = (maxTokens - estimateTokens(unit.text))
                .coerceAtMost(overlapTokens)
                .coerceAtLeast(0)
            val overlap = trailingText(current.toString(), overlapBudget)
            current = StringBuilder(
                if (overlap.isEmpty()) unit.text else "$overlap ${unit.text}"
            )
        }

        if (current.isNotEmpty()) chunks.add(current.toString().trim())
        return chunks
    }

    private fun splitParagraph(paragraph: String): List<TextUnit> {
        val lines = paragraph.lines().map(String::trim).filter(String::isNotEmpty)
        if (lines.isEmpty()) return emptyList()

        val units = mutableListOf<TextUnit>()
        var bodyLines = mutableListOf<String>()
        var nextSeparator = "\n\n"

        fun flushBody() {
            if (bodyLines.isEmpty()) return
            val body = bodyLines.joinToString(" ")
            sentenceParts(body).forEachIndexed { index, sentence ->
                units.add(
                    TextUnit(
                        text = sentence,
                        separatorBefore = if (index == 0) nextSeparator else " "
                    )
                )
                nextSeparator = " "
            }
            bodyLines = mutableListOf()
        }

        for (line in lines) {
            if (isHeading(line)) {
                flushBody()
                units.add(TextUnit(line, nextSeparator))
                nextSeparator = "\n"
            } else {
                bodyLines.add(line)
            }
        }
        flushBody()
        return units
    }

    private fun sentenceParts(text: String): List<String> =
        text.split(Regex("(?<=[.!?。！？])\\s+"))
            .map(String::trim)
            .filter(String::isNotEmpty)

    private fun isHeading(line: String): Boolean {
        if (line.length > 120 || line.split(Regex("\\s+")).size > 14) return false
        return line.matches(Regex("""^#{1,6}\s+\S.*$""")) ||
            line.matches(Regex("""^(?:(?:\d+(?:\.\d+)*|[IVXLCDM]+)[.)]?\s+|Điều\s+\d+\b).+$""", RegexOption.IGNORE_CASE)) ||
            (line == line.uppercase() &&
                line.any(Char::isLetter) &&
                line.lastOrNull() !in setOf('.', '?', '!')) ||
            (line.firstOrNull()?.isUpperCase() == true &&
                line.lastOrNull() !in setOf('.', '?', '!', ',', ';', ':'))
    }

    private fun splitOversizedUnit(unit: TextUnit): List<TextUnit> {
        if (estimateTokens(unit.text) <= maxTokens) return listOf(unit)

        val pieces = mutableListOf<TextUnit>()
        var currentText = ""
        for (word in unit.text.split(Regex("\\s+"))) {
            val candidate = if (currentText.isEmpty()) word else "$currentText $word"
            if (currentText.isNotEmpty() && estimateTokens(candidate) > maxTokens) {
                pieces.add(
                    TextUnit(
                        currentText,
                        if (pieces.isEmpty()) unit.separatorBefore else " "
                    )
                )
                currentText = word
            } else {
                currentText = candidate
            }
        }
        if (currentText.isNotEmpty()) {
            pieces.add(
                TextUnit(
                    currentText,
                    if (pieces.isEmpty()) unit.separatorBefore else " "
                )
            )
        }
        return pieces
    }

    private fun trailingText(text: String, tokenBudget: Int): String {
        if (tokenBudget <= 0) return ""
        val words = text.split(Regex("\\s+")).filter(String::isNotEmpty)
        val tail = ArrayDeque<String>()
        for (word in words.asReversed()) {
            val candidate = (listOf(word) + tail).joinToString(" ")
            if (estimateTokens(candidate) > tokenBudget) break
            tail.addFirst(word)
        }
        return tail.joinToString(" ")
    }

    fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        val asciiChars = text.count { it.code < 128 }
        val nonAsciiChars = text.length - asciiChars
        val estimated = (asciiChars / 4.0) + (nonAsciiChars / 1.5)
        return ceil(estimated).toInt().coerceAtLeast(1)
    }

    private data class TextUnit(
        val text: String,
        val separatorBefore: String
    )
}
