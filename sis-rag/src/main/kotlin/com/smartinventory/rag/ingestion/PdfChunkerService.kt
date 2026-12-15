package com.smartinventory.rag.ingestion

import java.io.File

data class PdfIngestionResult(
    val fileName: String,
    val fileSize: Long,
    val fileHash: String,
    val pageCountWithText: Int,
    val chunks: List<ChunkDraft>
)

class PdfChunkerService(
    private val pageExtractor: PdfPageExtractor = PdfPageExtractor(),
    private val textChunker: TextChunker = TextChunker()
) {
    fun ingest(pdfFile: File): PdfIngestionResult {
        val hash = FileHasher.sha256(pdfFile)
        val pages = pageExtractor.extractPages(pdfFile)
        val chunks = textChunker.chunkPages(pages)

        return PdfIngestionResult(
            fileName = pdfFile.name,
            fileSize = pdfFile.length(),
            fileHash = hash,
            pageCountWithText = pages.size,
            chunks = chunks
        )
    }
}
