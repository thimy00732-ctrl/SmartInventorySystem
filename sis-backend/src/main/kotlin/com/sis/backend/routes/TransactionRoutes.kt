package com.sis.backend.routes

import com.sis.backend.controller.TransactionController
import com.sis.backend.security.RolePolicy
import com.sis.backend.security.getUserId
import com.sis.backend.security.requireRole
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Khai báo các API transactions (UC37, UC38).
 * 
 * ADMIN và STAFF đều được xem.
 * 
 * @param transactionController Controller xử lý transactions.
 */
fun Route.transactionRoutes(
    transactionController: TransactionController
) {
    route("/api/transactions") {
        
        /**
         * UC37: Lấy lịch sử biến động với phân trang.
         * 
         * GET /api/transactions/movements?productId&warehouseId&type&status&userId&fromDate&toDate&sortBy&sortDir&page&size
         * 
         * ADMIN và STAFF đều được xem (RolePolicy.TRANSACTION_MOVEMENTS).
         */
        requireRole(*RolePolicy.TRANSACTION_MOVEMENTS.toTypedArray()) {
            get("/movements") {
                val productId = call.request.queryParameters["productId"]?.toLongOrNull()
                val warehouseId = call.request.queryParameters["warehouseId"]?.toLongOrNull()
                val type = call.request.queryParameters["type"]?.takeIf { it.isNotBlank() }
                val status = call.request.queryParameters["status"]?.takeIf { it.isNotBlank() }
                val userId = call.request.queryParameters["userId"]?.toLongOrNull()
                
                val fromDateStr = call.request.queryParameters["fromDate"]
                val toDateStr = call.request.queryParameters["toDate"]
                
                val fromDate = try {
                    fromDateStr?.let { LocalDate.parse(it) }
                } catch (e: DateTimeParseException) {
                    throw IllegalArgumentException("fromDate phải có định dạng yyyy-MM-dd")
                }
                
                val toDate = try {
                    toDateStr?.let { LocalDate.parse(it) }
                } catch (e: DateTimeParseException) {
                    throw IllegalArgumentException("toDate phải có định dạng yyyy-MM-dd")
                }
                
                val sortBy = call.request.queryParameters["sortBy"] ?: "txTime"
                val sortDir = call.request.queryParameters["sortDir"] ?: "DESC"
                val page = call.request.queryParameters["page"]?.toIntOrNull() ?: 1
                val size = call.request.queryParameters["size"]?.toIntOrNull() ?: 10
                
                val result = transactionController.getTransactionMovements(
                    productId, warehouseId, type, status, userId,
                    fromDate, toDate, sortBy, sortDir, page, size
                )
                
                call.respond(HttpStatusCode.OK, result)
            }
        }
        
        /**
         * UC38: Lấy chi tiết giao dịch theo ID.
         * 
         * GET /api/transactions/{id}
         * 
         * ADMIN và STAFF đều được xem (RolePolicy.TRANSACTION_DETAIL).
         */
        requireRole(*RolePolicy.TRANSACTION_DETAIL.toTypedArray()) {
            get("/{id}") {
                val transactionId = call.parameters["id"]?.toLongOrNull()
                    ?: throw IllegalArgumentException("Transaction ID không hợp lệ")
                
                val result = transactionController.getTransactionDetail(transactionId)
                
                call.respond(HttpStatusCode.OK, result)
            }
        }

        /**
         * US-49 / UC49: Tạo phiếu xuất kho ở trạng thái DRAFT.
         * 
         * POST /api/transactions/export
         */
        post("/export") {
            val userId = try {
                call.getUserId()
            } catch (_: Exception) {
                1L // Fallback user_id = 1 cho việc test trực tiếp
            }
            val request = call.receive<com.sis.backend.dto.CreateExportTransactionRequest>()
            val result = transactionController.createExportDraft(userId, request)
            
            call.respond(HttpStatusCode.Created, result)
        }

        /**
         * US-53 / UC53: Cập nhật phiếu xuất kho ở trạng thái DRAFT.
         * 
         * PUT /api/transactions/export/{id}
         */
        put("/export/{id}") {
            val userId = try {
                call.getUserId()
            } catch (_: Exception) {
                1L // Fallback user_id = 1 cho việc test trực tiếp
            }
            val transactionId = call.parameters["id"]?.toLongOrNull()
                ?: throw IllegalArgumentException("Transaction ID không hợp lệ")

            val request = call.receive<com.sis.backend.dto.UpdateExportTransactionRequest>()
            val result = transactionController.updateExportDraft(transactionId, userId, request)

            call.respond(HttpStatusCode.OK, result)
        }

        /**
         * US-54 / UC54: Gửi duyệt phiếu xuất kho DRAFT và TĂNG reserved_quantity.
         * 
         * POST /api/transactions/export/{id}/submit
         */
        post("/export/{id}/submit") {
            val userId = try {
                call.getUserId()
            } catch (_: Exception) {
                1L // Fallback user_id = 1 cho việc test trực tiếp
            }
            val transactionId = call.parameters["id"]?.toLongOrNull()
                ?: throw IllegalArgumentException("Transaction ID không hợp lệ")

            val result = transactionController.submitExportForApproval(transactionId, userId)

            call.respond(HttpStatusCode.OK, result)
        }

        /**
         * US-55 / UC55: Phê duyệt phiếu xuất kho PENDING.
         * 
         * POST /api/transactions/export/{id}/approve
         */
        post("/export/{id}/approve") {
            val userId = try {
                call.getUserId()
            } catch (_: Exception) {
                1L // Fallback user_id = 1 cho việc test trực tiếp
            }
            val transactionId = call.parameters["id"]?.toLongOrNull()
                ?: throw IllegalArgumentException("Transaction ID không hợp lệ")

            val result = transactionController.approveExport(transactionId, userId)

            call.respond(HttpStatusCode.OK, result)
        }

        /**
         * US-55 / UC55: Từ chối phiếu xuất kho PENDING.
         * 
         * POST /api/transactions/export/{id}/reject
         */
        post("/export/{id}/reject") {
            val userId = try {
                call.getUserId()
            } catch (_: Exception) {
                1L // Fallback user_id = 1 cho việc test trực tiếp
            }
            val transactionId = call.parameters["id"]?.toLongOrNull()
                ?: throw IllegalArgumentException("Transaction ID không hợp lệ")

            val request = call.receive<com.sis.backend.dto.RejectExportTransactionRequest>()
            val result = transactionController.rejectExport(transactionId, userId, request.rejectionReason)

            call.respond(HttpStatusCode.OK, result)
        }

        /**
         * US-56 / UC56: Xác nhận xuất kho COMPLETED.
         * 
         * POST /api/transactions/export/{id}/complete
         */
        post("/export/{id}/complete") {
            val userId = try {
                call.getUserId()
            } catch (_: Exception) {
                1L // Fallback user_id = 1 cho việc test trực tiếp
            }
            val transactionId = call.parameters["id"]?.toLongOrNull()
                ?: throw IllegalArgumentException("Transaction ID không hợp lệ")

            val result = transactionController.completeExport(transactionId, userId)

            call.respond(HttpStatusCode.OK, result)
        }

        /**
         * US-57 / UC57: Hủy phiếu xuất kho DRAFT hoặc PENDING và giải phóng reserved_quantity.
         * 
         * POST /api/transactions/export/{id}/cancel
         */
        post("/export/{id}/cancel") {
            val userId = try {
                call.getUserId()
            } catch (_: Exception) {
                1L // Fallback user_id = 1 cho việc test trực tiếp
            }
            val transactionId = call.parameters["id"]?.toLongOrNull()
                ?: throw IllegalArgumentException("Transaction ID không hợp lệ")

            val request = call.receive<com.sis.backend.dto.CancelExportTransactionRequest>()
            val result = transactionController.cancelExport(transactionId, userId, request.cancellationReason)

            call.respond(HttpStatusCode.OK, result)
        }
    }
}
