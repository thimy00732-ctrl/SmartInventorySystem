package com.smartinventory.rag.ingestion

import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.io.File

data class ExtractedPage(
    val pageNumber: Int,
    val text: String
)

class PdfPageExtractor {
    fun extractPages(pdfFile: File): List<ExtractedPage> {
        require(pdfFile.exists() && pdfFile.isFile) {
            "Không tìm thấy file PDF: ${pdfFile.absolutePath}"
        }

        Loader.loadPDF(pdfFile).use { document ->
            if (document.isEncrypted) {
                error("File PDF đang bị mã hóa/đặt mật khẩu: ${pdfFile.name}")
            }

            val totalPages = document.numberOfPages
            if (totalPages <= 0) {
                return emptyList()
            }

            val stripper = PDFTextStripper().apply {
                sortByPosition = true
            }

            val pages = ArrayList<ExtractedPage>(totalPages)
            for (page in 1..totalPages) {
                stripper.startPage = page
                stripper.endPage = page
                val rawText = stripper.getText(document)
                val cleaned = normalizeText(rawText)
                if (cleaned.isNotBlank()) {
                    pages.add(ExtractedPage(pageNumber = page, text = cleaned))
                }
            }
            return pages
        }
    }

    private fun normalizeText(input: String): String {
        return input
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("[ \\t\\x0B\\f]+"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }
}
