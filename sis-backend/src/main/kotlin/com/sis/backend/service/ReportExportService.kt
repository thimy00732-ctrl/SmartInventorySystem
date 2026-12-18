package com.sis.backend.service

import com.lowagie.text.*
import com.lowagie.text.pdf.PdfPCell
import com.lowagie.text.pdf.PdfPTable
import com.lowagie.text.pdf.PdfWriter
import com.lowagie.text.pdf.BaseFont
import com.sis.backend.dto.*
import org.apache.poi.ss.usermodel.HorizontalAlignment
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class ReportExportService {

    fun excel(reportType: String, title: String, rows: List<*>, filter: ReportFilter): ByteArray {
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet(title)
            val headers = headers(reportType)
            val headerRow = sheet.createRow(0)
            headers.forEachIndexed { index, text ->
                val cell = headerRow.createCell(index)
                cell.setCellValue(text)
                val style = workbook.createCellStyle()
                style.wrapText = true
                style.alignment = HorizontalAlignment.CENTER
                cell.cellStyle = style
            }
            rows.forEachIndexed { rowIndex, row ->
                val dataRow = sheet.createRow(rowIndex + 1)
                values(reportType, row).forEachIndexed { columnIndex, value ->
                    val cell = dataRow.createCell(columnIndex)
                    when (value) {
                        null -> cell.setBlank()
                        is Number -> cell.setCellValue(value.toDouble())
                        else -> cell.setCellValue(value.toString())
                    }
                }
            }
            headers.indices.forEach { index ->
                sheet.autoSizeColumn(index)
                if (sheet.getColumnWidth(index) > 12000) sheet.setColumnWidth(index, 12000)
            }
            sheet.createFreezePane(0, 1)
            return ByteArrayOutputStream().use { output ->
                workbook.write(output)
                output.toByteArray()
            }
        }
    }

    fun pdf(reportType: String, title: String, rows: List<*>, filter: ReportFilter): ByteArray {
        val document = Document(PageSize.A4.rotate(), 36f, 36f, 36f, 36f)
        return ByteArrayOutputStream().use { output ->
            PdfWriter.getInstance(document, output)
            document.open()
            val font = findVietnameseFont()
            val titleFont = Font(font, 16f, Font.BOLD)
            val normalFont = Font(font, 8f)
            document.add(Paragraph(title, titleFont))
            val exportedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
            document.add(Paragraph("Thời gian xuất: $exportedAt", normalFont))
            document.add(Paragraph("Bộ lọc: ${filterDescription(filter)}", normalFont))

            val headers = headers(reportType)
            val table = PdfPTable(headers.size)
            table.widthPercentage = 100f
            table.headerRows = 1
            headers.forEach { text ->
                table.addCell(PdfPCell(Phrase(text, normalFont)).apply {
                    horizontalAlignment = Element.ALIGN_CENTER
                })
            }
            rows.forEach { row ->
                values(reportType, row).forEach { value ->
                    table.addCell(PdfPCell(Phrase(value?.toString() ?: "", normalFont)))
                }
            }
            document.add(table)
            document.close()
            output.toByteArray()
        }
    }

    private fun headers(reportType: String): List<String> = when (reportType) {
        "inventory-summary" -> listOf("SKU","Tên sản phẩm","Danh mục","Kho","Mã lô","Tồn đầu","Nhập","Xuất","Đ. tăng","Đ. giảm","Tồn cuối","Giá vốn","Giá trị tồn")
        "imports" -> listOf("Mã phiếu","Ngày hoàn thành","Kho","ID NCC","Tên NCC","Người thực hiện","Người duyệt","SKU","Tên SP","Mã lô","Hạn sử dụng","Số lượng","Đơn giá","Thành tiền")
        "exports" -> listOf("Mã phiếu","Ngày hoàn thành","Kho","Loại xuất","Người thực hiện","Người duyệt","SKU","Tên SP","Mã lô","Số lượng","Đơn giá","Thành tiền")
        "inventory-movements" -> listOf("Mã phiếu","Loại giao dịch","Loại chi tiết","Ngày hoàn thành","Kho","SKU","Tên SP","Mã lô","SL tăng","SL giảm","Biến động","Người thực hiện","Người duyệt")
        "expiring-inventory" -> listOf("Kho","SKU","Tên SP","Mã lô","Ngày SX","Hạn SD","Tồn kho","Giữ chỗ","Khả dụng","Số ngày còn lại")
        "stocktake-discrepancies" -> listOf("Mã kiểm kê","Ngày kiểm kê","Kho","Người thực hiện","Người duyệt","Ngày duyệt","SKU","Tên SP","Mã lô","Tồn hệ thống","Tồn thực tế","Chênh lệch","Mã điều chỉnh","Trạng thái")
        else -> listOf("Dữ liệu")
    }

    private fun values(reportType: String, row: Any?): List<Any?> = when (reportType) {
        "inventory-summary" -> (row as InventorySummaryRow).let {
            listOf(it.sku,it.productName,it.categoryName,it.warehouseName,it.batchCode,it.openingStock,it.totalImport,it.totalExport,it.adjustmentIn,it.adjustmentOut,it.closingStock,it.costPrice,it.inventoryValue)
        }
        "imports" -> (row as ImportReportRow).let {
            listOf(it.transactionId,it.completedAt,it.warehouseName,it.supplierId,it.supplierName,it.performerName,it.approverName,it.sku,it.productName,it.batchCode,it.expiryDate,it.quantity,it.unitPrice,it.lineTotal)
        }
        "exports" -> (row as ExportReportRow).let {
            listOf(it.transactionId,it.completedAt,it.warehouseName,it.exportType,it.performerName,it.approverName,it.sku,it.productName,it.batchCode,it.quantity,it.unitPrice,it.lineTotal)
        }
        "inventory-movements" -> (row as InventoryMovementRow).let {
            listOf(it.transactionId,it.transactionType,it.transactionSubtype,it.completedAt,it.warehouseName,it.sku,it.productName,it.batchCode,it.quantityIn,it.quantityOut,it.netChange,it.performerName,it.approverName)
        }
        "expiring-inventory" -> (row as ExpiringInventoryRow).let {
            listOf(it.warehouseName,it.sku,it.productName,it.batchCode,it.manufactureDate,it.expiryDate,it.stockQuantity,it.reservedQuantity,it.availableQuantity,it.daysRemaining)
        }
        "stocktake-discrepancies" -> (row as StocktakeDiscrepancyRow).let {
            listOf(it.transactionId,it.checkedAt,it.warehouseName,it.performerName,it.approverName,it.approvedAt,it.sku,it.productName,it.batchCode,it.systemQuantity,it.actualQuantity,it.differenceQuantity,it.adjustmentTransactionId,it.status)
        }
        else -> listOf(row?.toString())
    }

    private fun filterDescription(filter: ReportFilter): String =
        listOfNotNull(
            filter.warehouseId?.let { "warehouseId=$it" },
            filter.productId?.let { "productId=$it" },
            filter.categoryId?.let { "categoryId=$it" },
            filter.supplierId?.let { "supplierId=$it" },
            filter.userId?.let { "userId=$it" },
            filter.fromDate?.let { "fromDate=$it" },
            filter.toDate?.let { "toDate=$it" },
            filter.transactionType?.let { "transactionType=$it" },
            filter.transactionSubtype?.let { "transactionSubtype=$it" },
            filter.status?.let { "status=$it" },
            filter.batchCode?.let { "batchCode=$it" },
            filter.expiryFrom?.let { "expiryFrom=$it" },
            filter.expiryTo?.let { "expiryTo=$it" }
        ).joinToString(", ").ifBlank { "Tất cả" }

    private fun findVietnameseFont(): com.lowagie.text.pdf.BaseFont {
        val candidates = listOf(
            "C:/Windows/Fonts/arial.ttf",
            "C:/Windows/Fonts/segoeui.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/liberation2/LiberationSans-Regular.ttf"
        )
        for (path in candidates) {
            if (File(path).isFile) {
                return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED)
            }
        }
        return BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED)
    }
}
