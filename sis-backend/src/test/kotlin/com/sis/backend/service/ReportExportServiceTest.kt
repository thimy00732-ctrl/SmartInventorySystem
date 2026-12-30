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
            "Từ ngày: 2026-12-01, Đến ngày: 2026-12-12",
            "Nguyễn Văn B"
        )

        assertTrue(bytes.size > 100)
        assertTrue(bytes.copyOfRange(0, 2).contentEquals(byteArrayOf(0x50, 0x4B)))
        XSSFWorkbook(ByteArrayInputStream(bytes)).use { workbook ->
            val sheet = workbook.getSheetAt(0)
            assertEquals("Tên NCC", sheet.getRow(6).getCell(2).stringCellValue)
            assertEquals("Kho chính", sheet.getRow(7).getCell(1).stringCellValue)
            assertEquals("Sản phẩm thử", sheet.getRow(7).getCell(6).stringCellValue)
        }
    }

    @Test
    fun `creates valid pdf signature`() {
        val bytes = exportService.pdf(
            "expiring-inventory",
            "Báo cáo hàng cận hạn",
            emptyList<Any>(),
            "Số ngày cận hạn: 30",
            "Nguyễn Văn B"
        )

        assertTrue(bytes.size > 100)
        assertTrue(bytes.copyOfRange(0, 4).contentEquals("%PDF".toByteArray()))
    }
}
