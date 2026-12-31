package com.sis.android.ui.transactions

import com.sis.android.data.model.TransactionDetailItem
import com.sis.android.data.model.TransactionPrintData
import java.math.BigDecimal
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionPrintHtmlTest {
    @Test
    fun `renders standard import and export document content`() {
        val importHtml = transactionPrintHtml(printData("IMPORT"))
        val exportHtml = transactionPrintHtml(printData("EXPORT"))

        assertTrue(importHtml.contains("Phiếu nhập kho"))
        assertTrue(importHtml.contains("2 Box"))
        assertTrue(importHtml.contains("4.5"))
        assertTrue(importHtml.contains("9"))
        assertTrue(exportHtml.contains("Phiếu xuất kho"))
        assertTrue(exportHtml.contains("2 Box"))
    }

    @Test
    fun `renders stocktake system actual and difference counts`() {
        val stocktakeHtml = transactionPrintHtml(
            printData(
                type = "STOCKTAKE",
                details = listOf(
                    printItem().copy(
                        quantity = null,
                        unitPrice = null,
                        lineValue = null
                    )
                )
            )
        )

        assertTrue(stocktakeHtml.contains("Phiếu kiểm kê"))
        assertTrue(stocktakeHtml.contains("Tồn HT"))
        assertTrue(stocktakeHtml.contains(">5</td>"))
        assertTrue(stocktakeHtml.contains("Thực tế"))
        assertTrue(stocktakeHtml.contains(">4</td>"))
        assertTrue(stocktakeHtml.contains("Chênh lệch"))
        assertTrue(stocktakeHtml.contains(">-1</td>"))
        assertTrue(stocktakeHtml.contains("<td class=\"number\" data-label=\"SL\"></td>"))
        assertFalse(stocktakeHtml.contains("data-label=\"Đơn giá\">4.5"))
    }

    @Test
    fun `escapes dynamic document text before embedding it in HTML`() {
        val html = transactionPrintHtml(
            printData(
                type = "IMPORT",
                warehouseName = "<img src=x>",
                note = "<script>alert('x')</script>",
                details = listOf(printItem().copy(productName = "A & B"))
            )
        )

        assertTrue(html.contains("&lt;img src=x&gt;"))
        assertTrue(html.contains("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;"))
        assertTrue(html.contains("A &amp; B"))
        assertFalse(html.contains("<script>alert"))
    }

    private fun printData(
        type: String,
        warehouseName: String = "Kho A",
        note: String? = null,
        details: List<TransactionDetailItem> = listOf(printItem())
    ) = TransactionPrintData(
        transactionId = 42L,
        transactionType = type,
        transactionSubtype = if (type == "STOCKTAKE") "COUNT" else null,
        status = "COMPLETED",
        note = note,
        createdAt = "2026-12-12T10:00:00",
        submittedAt = null,
        approvedAt = null,
        completedAt = "2026-12-12T10:01:00",
        warehouseId = 1L,
        warehouseName = warehouseName,
        supplierId = null,
        supplierName = null,
        createdById = 5L,
        createdByName = "Staff",
        approvedById = 2L,
        approvedByName = "Admin",
        details = details
    )

    private fun printItem() = TransactionDetailItem(
        detailId = 1L,
        productId = 2L,
        sku = "SKU-2",
        productName = "Product",
        unit = "Box",
        batchCode = "LOT-1",
        manufactureDate = null,
        expiryDate = null,
        warehouseId = 1L,
        warehouseName = "Kho A",
        targetWarehouseId = null,
        targetWarehouseName = null,
        quantity = BigDecimal("2.00"),
        unitPrice = BigDecimal("4.50"),
        lineValue = BigDecimal("9.00"),
        systemQuantity = BigDecimal("5"),
        actualQuantity = BigDecimal("4"),
        differenceQuantity = BigDecimal("-1"),
        note = null
    )
}
