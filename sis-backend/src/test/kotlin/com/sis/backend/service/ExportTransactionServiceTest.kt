package com.sis.backend.service

import com.sis.backend.dto.CreateExportTransactionRequest
import com.sis.backend.dto.ExportTransactionItemRequest
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal

class ExportTransactionServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test createExportDraft throws ValidationException when warehouseId is invalid`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 0,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(
                    productId = 1,
                    quantity = BigDecimal("10")
                )
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft throws ValidationException when items list is empty`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "SALE",
            items = emptyList()
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft throws ValidationException when item quantity is zero or negative`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(
                    productId = 1,
                    quantity = BigDecimal.ZERO
                )
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft throws ValidationException when subtype is invalid`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "INVALID_TYPE",
            items = listOf(
                ExportTransactionItemRequest(
                    productId = 1,
                    quantity = BigDecimal("5")
                )
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }

        @Test
        fun `test createExportDraft rejects negative unit price`() {
            val request = CreateExportTransactionRequest(
                warehouseId = 1,
                subtype = "DISPOSAL",
                note = "Thanh ly loi",
                items = listOf(
                    ExportTransactionItemRequest(
                        productId = 1,
                        batchCode = "LO-A",
                        quantity = BigDecimal("5"),
                        unitPrice = BigDecimal("-1")
                    )
                )
            )

            assertThrows<ValidationException> {
                runBlocking {
                    transactionService.createExportDraft(1, request)
                }
            }
        }

        @Test
        fun `test createExportDraft preserves product batch quantity and price in payload`() {
            val request = CreateExportTransactionRequest(
                warehouseId = 1,
                subtype = "SALE",
                items = listOf(
                    ExportTransactionItemRequest(
                        productId = 1,
                        batchCode = "LO-A",
                        quantity = BigDecimal("5"),
                        unitPrice = BigDecimal("15000")
                    )
                )
            )

            every {
                transactionRepository.getAvailableQuantity(1, 1, "LO-A")
            } returns BigDecimal("10")
            every {
                transactionRepository.getBatchExpiryDate(1, 1, "LO-A")
            } returns null
            every {
                transactionRepository.createExportDraftTransaction(1, any())
            } returns mockk(relaxed = true)

            val capturedRequest = slot<CreateExportTransactionRequest>()
            every {
                transactionRepository.createExportDraftTransaction(7, capture(capturedRequest))
            } returns mockk(relaxed = true)

            runBlocking {
                transactionService.createExportDraft(7, request)
            }

            verify(exactly = 1) {
                transactionRepository.createExportDraftTransaction(7, any())
            }

            val capturedItem = capturedRequest.captured.items.single()
            assert(capturedRequest.captured.subtype == "SALE")
            assert(capturedItem.productId == 1L)
            assert(capturedItem.batchCode == "LO-A")
            assert(capturedItem.quantity.compareTo(BigDecimal("5")) == 0)
            assert(capturedItem.unitPrice.compareTo(BigDecimal("15000")) == 0)
        }
    }
}
