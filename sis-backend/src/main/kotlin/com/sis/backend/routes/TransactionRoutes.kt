package com.sis.backend.routes

import com.sis.backend.controller.TransactionController
import com.sis.backend.dto.CreateTransactionRequest
import com.sis.backend.dto.RejectTransactionRequest
import com.sis.backend.dto.UpdateImportDraftRequest
import com.sis.backend.security.RolePolicy
import com.sis.backend.security.getPrincipal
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
    route(ApiRoutes.TRANSACTIONS) {

        requireRole(*RolePolicy.TRANSACTION_CREATE.toTypedArray()) {
            post {
                val userId = call.getPrincipal()?.userId
                    ?: throw IllegalArgumentException("Token thiếu thông tin người lập phiếu.")
                val request = call.receive<CreateTransactionRequest>()
                val result = transactionController.createImportDraft(request, userId.toLong())
                call.respond(HttpStatusCode.Created, result)
            }
        }

        requireRole(*RolePolicy.TRANSACTION_UPDATE.toTypedArray()) {
            put("/{id}") {
                val id = call.parameters["id"]?.toLongOrNull() ?: throw IllegalArgumentException("Transaction ID không hợp lệ.")
                val principal = call.getPrincipal() ?: throw IllegalArgumentException("Token không hợp lệ.")
                val request = call.receive<UpdateImportDraftRequest>()
                call.respond(HttpStatusCode.OK, transactionController.updateImportDraft(id, principal.userId.toLong(), principal.role, request))
            }
        }

        requireRole(*RolePolicy.TRANSACTION_SUBMIT.toTypedArray()) {
            post("/{id}/submit") {
                val id = call.parameters["id"]?.toLongOrNull() ?: throw IllegalArgumentException("Transaction ID không hợp lệ.")
                val principal = call.getPrincipal() ?: throw IllegalArgumentException("Token không hợp lệ.")
                call.respond(HttpStatusCode.OK, transactionController.submitImportDraft(id, principal.userId.toLong(), principal.role))
            }
        }

        requireRole(*RolePolicy.TRANSACTION_APPROVE.toTypedArray()) {
            post("/{id}/approve") {
                val id = call.parameters["id"]?.toLongOrNull() ?: throw IllegalArgumentException("Transaction ID không hợp lệ.")
                val principal = call.getPrincipal() ?: throw IllegalArgumentException("Token không hợp lệ.")
                call.respond(HttpStatusCode.OK, transactionController.approveImport(id, principal.userId.toLong(), principal.role))
            }
        }

        requireRole(*RolePolicy.TRANSACTION_REJECT.toTypedArray()) {
            post("/{id}/reject") {
                val id = call.parameters["id"]?.toLongOrNull() ?: throw IllegalArgumentException("Transaction ID không hợp lệ.")
                val principal = call.getPrincipal() ?: throw IllegalArgumentException("Token không hợp lệ.")
                call.respond(HttpStatusCode.OK, transactionController.rejectImport(id, principal.userId.toLong(), principal.role, call.receive<RejectTransactionRequest>()))
            }
        }

        requireRole(*RolePolicy.TRANSACTION_CONFIRM.toTypedArray()) {
            post("/{id}/confirm") {
                val id = call.parameters["id"]?.toLongOrNull() ?: throw IllegalArgumentException("Transaction ID không hợp lệ.")
                val principal = call.getPrincipal() ?: throw IllegalArgumentException("Token không hợp lệ.")
                call.respond(HttpStatusCode.OK, transactionController.confirmImport(id, principal.role))
            }
        }

        requireRole(*RolePolicy.TRANSACTION_CANCEL.toTypedArray()) {
            post("/{id}/cancel") {
                val id = call.parameters["id"]?.toLongOrNull() ?: throw IllegalArgumentException("Transaction ID không hợp lệ.")
                val principal = call.getPrincipal() ?: throw IllegalArgumentException("Token không hợp lệ.")
                call.respond(HttpStatusCode.OK, transactionController.cancelImport(id, principal.userId.toLong(), principal.role))
            }
        }

        requireRole(*RolePolicy.TRANSACTION_IMPORT_LIST.toTypedArray()) {
            get("/imports") {
                fun longParam(name: String) = call.request.queryParameters[name]?.let {
                    it.toLongOrNull() ?: throw IllegalArgumentException("$name phải là số nguyên hợp lệ.")
                }
                fun dateParam(name: String) = call.request.queryParameters[name]?.let {
                    try { LocalDate.parse(it) } catch (e: DateTimeParseException) {
                        throw IllegalArgumentException("$name phải có định dạng yyyy-MM-dd.")
                    }
                }
                val page = call.request.queryParameters["page"]?.toIntOrNull() ?: 1
                val size = call.request.queryParameters["size"]?.toIntOrNull() ?: 10
                val result = transactionController.listImports(
                    longParam("warehouseId"), longParam("supplierId"), longParam("productId"),
                    call.request.queryParameters["status"], longParam("userId"), dateParam("fromDate"),
                    dateParam("toDate"), page, size
                )
                call.respond(HttpStatusCode.OK, result)
            }
        }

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
            get("/{id}/print") {
                val transactionId = call.parameters["id"]?.toLongOrNull()
                    ?: throw IllegalArgumentException("Transaction ID không hợp lệ")
                call.respond(
                    HttpStatusCode.OK,
                    transactionController.getPrintData(transactionId)
                )
            }

            get("/{id}") {
                val transactionId = call.parameters["id"]?.toLongOrNull()
                    ?: throw IllegalArgumentException("Transaction ID không hợp lệ")
                
                val result = transactionController.getTransactionDetail(transactionId)
                
                call.respond(HttpStatusCode.OK, result)
            }
        }

        requireRole(*RolePolicy.EXPORT_TRANSACTION_CREATE.toTypedArray()) {
            post("/export") {
                val request = call.receive<com.sis.backend.dto.CreateExportTransactionRequest>()
                call.respond(
                    HttpStatusCode.Created,
                    transactionController.createExportDraft(call.getUserId(), request)
                )
            }

            put("/export/{id}") {
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw IllegalArgumentException("Transaction ID không hợp lệ")
                val request = call.receive<com.sis.backend.dto.UpdateExportTransactionRequest>()
                call.respond(
                    HttpStatusCode.OK,
                    transactionController.updateExportDraft(id, call.getUserId(), request)
                )
            }

            post("/export/{id}/submit") {
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw IllegalArgumentException("Transaction ID không hợp lệ")
                call.respond(
                    HttpStatusCode.OK,
                    transactionController.submitExportForApproval(id, call.getUserId())
                )
            }

            post("/export/{id}/cancel") {
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw IllegalArgumentException("Transaction ID không hợp lệ")
                val request = call.receive<com.sis.backend.dto.CancelExportTransactionRequest>()
                call.respond(
                    HttpStatusCode.OK,
                    transactionController.cancelExport(id, call.getUserId(), request.cancellationReason)
                )
            }
        }

        requireRole(*RolePolicy.EXPORT_TRANSACTION_APPROVE.toTypedArray()) {
            post("/export/{id}/approve") {
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw IllegalArgumentException("Transaction ID không hợp lệ")
                call.respond(
                    HttpStatusCode.OK,
                    transactionController.approveExport(id, call.getUserId())
                )
            }

            post("/export/{id}/reject") {
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw IllegalArgumentException("Transaction ID không hợp lệ")
                val request = call.receive<com.sis.backend.dto.RejectExportTransactionRequest>()
                call.respond(
                    HttpStatusCode.OK,
                    transactionController.rejectExport(id, call.getUserId(), request.rejectionReason)
                )
            }
        }

        requireRole(*RolePolicy.EXPORT_TRANSACTION_COMPLETE.toTypedArray()) {
            post("/export/{id}/complete") {
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw IllegalArgumentException("Transaction ID không hợp lệ")
                call.respond(
                    HttpStatusCode.OK,
                    transactionController.completeExport(id, call.getUserId())
                )
            }
        }
    }
}
