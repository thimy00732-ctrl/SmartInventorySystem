package com.sis.backend.service

import com.sis.backend.dto.ImportReportRow
import com.sis.backend.dto.ReportFilter
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReportExportServiceTest {
    private val exportService = ReportExportService()

    @Test
    fun `creates valid xlsx signature`() {
        val bytes = exportService.excel(
            "imports",
            "Báo cáo chi tiết nhập kho",
            listOf(
                ImportReportRow(
                    transactionId = 1,
                    completedAt = "2026-12-12T10:00:00",
                    warehouseName = "Kho chính",
                    supplierId = 10,
                    supplierName = "Nhà cung cấp A",
                    performerName = "Nguyễn Văn A",
                    approverName = "Quản trị",
                    sku = "SKU-001",
                    productName = "Sản phẩm thử",
                    batchCode = "LOT-001",
                    expiryDate = "2027-12-12",
                    quantity = 5,
                    unitPrice = BigDecimal("125000.00"),
                    lineTotal = BigDecimal("625000.00")
                )
            ),
            ReportFilter(fromDate = "2026-12-01", toDate = "2026-12-12")
        )

        assertTrue(bytes.size > 100)
        assertTrue(bytes.copyOfRange(0, 2).contentEquals(byteArrayOf(0x50, 0x4B)))
        XSSFWorkbook(ByteArrayInputStream(bytes)).use { workbook ->
            val sheet = workbook.getSheetAt(0)
            assertEquals("ID NCC", sheet.getRow(0).getCell(3).stringCellValue)
            assertEquals("Kho chính", sheet.getRow(1).getCell(2).stringCellValue)
            assertEquals(1.0, sheet.getRow(1).getCell(0).numericCellValue)
            assertEquals("Sản phẩm thử", sheet.getRow(1).getCell(8).stringCellValue)
        }
    }

    @Test
    fun `creates valid pdf signature`() {
        val bytes = exportService.pdf(
            "expiring-inventory",
            "Báo cáo hàng cận hạn",
            emptyList<Any>(),
            ReportFilter(expiringDays = 30)
        )

        assertTrue(bytes.size > 100)
        assertTrue(bytes.copyOfRange(0, 4).contentEquals("%PDF".toByteArray()))
    }
}
