package com.sis.backend.routes

import com.sis.backend.controller.StocktakeController
import com.sis.backend.dto.AddStocktakeItemRequest
import com.sis.backend.dto.CreateStocktakeRequest
import com.sis.backend.dto.RecordStocktakeCountRequest
import com.sis.backend.dto.RejectStocktakeRequest
import com.sis.backend.exception.UnauthorizedException
import com.sis.backend.security.RolePolicy
import com.sis.backend.security.getPrincipal
import com.sis.backend.security.requireRole
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.stocktakeRoutes(controller: StocktakeController) {
    route(ApiRoutes.STOCKTAKES) {
        requireRole(*RolePolicy.STOCKTAKE_OPERATIONS.toTypedArray()) {
            post {
                val response = controller.create(call.receive<CreateStocktakeRequest>(), call.stocktakeUserId())
                call.respond(HttpStatusCode.Created, response)
            }

            get {
                val query = call.request.queryParameters
                val warehouseId = query["warehouseId"]?.let {
                    it.toLongOrNull() ?: throw IllegalArgumentException("warehouseId không hợp lệ.")
                }
                val page = query["page"]?.let {
                    it.toIntOrNull() ?: throw IllegalArgumentException("page không hợp lệ.")
                } ?: 1
                val size = query["size"]?.let {
                    it.toIntOrNull() ?: throw IllegalArgumentException("size không hợp lệ.")
                } ?: 10
                call.respond(
                    HttpStatusCode.OK,
                    controller.listHistory(warehouseId, query["status"], page, size)
                )
            }

            get("/{id}") {
                call.respond(HttpStatusCode.OK, controller.getById(call.stocktakeId()))
            }

            get("/{id}/candidates") {
                call.respond(
                    HttpStatusCode.OK,
                    controller.listCandidates(
                        call.stocktakeId(),
                        call.stocktakeUserId(),
                        call.isStocktakeAdmin()
                    )
                )
            }

            post("/{id}/items") {
                val response = controller.addItem(
                    call.stocktakeId(),
                    call.receive<AddStocktakeItemRequest>(),
                    call.stocktakeUserId(),
                    call.isStocktakeAdmin()
                )
                call.respond(HttpStatusCode.Created, response)
            }

            post("/{id}/scan") {
                val request = call.receive<com.sis.backend.dto.ScanStocktakeRequest>()
                call.respond(
                    HttpStatusCode.OK,
                    controller.scan(
                        call.stocktakeId(),
                        request.code,
                        request.batchCode,
                        call.stocktakeUserId(),
                        call.isStocktakeAdmin()
                    )
                )
            }

            patch("/{id}/items/{detailId}/count") {
                val detailId = call.parameters["detailId"]?.toLongOrNull()
                    ?: throw IllegalArgumentException("detailId không hợp lệ.")
                call.respond(
                    HttpStatusCode.OK,
                    controller.recordCount(
                        call.stocktakeId(),
                        detailId,
                        call.receive<RecordStocktakeCountRequest>(),
                        call.stocktakeUserId(),
                        call.isStocktakeAdmin()
                    )
                )
            }

            post("/{id}/submit") {
                call.respond(
                    HttpStatusCode.OK,
                    controller.submit(
                        call.stocktakeId(),
                        call.stocktakeUserId(),
                        call.isStocktakeAdmin()
                    )
                )
            }

            requireRole(*RolePolicy.STOCKTAKE_APPROVE.toTypedArray()) {
                post("/{id}/approve") {
                    call.respond(
                        HttpStatusCode.OK,
                        controller.approve(call.stocktakeId(), call.stocktakeUserId())
                    )
                }

                post("/{id}/reject") {
                    call.respond(
                        HttpStatusCode.OK,
                        controller.reject(
                            call.stocktakeId(),
                            call.stocktakeUserId(),
                            call.receive<RejectStocktakeRequest>()
                        )
                    )
                }

            }

            requireRole(*RolePolicy.STOCKTAKE_APPLY.toTypedArray()) {
                post("/{id}/apply") {
                    call.respond(
                        HttpStatusCode.OK,
                        controller.apply(call.stocktakeId(), call.stocktakeUserId())
                    )
                }
            }
        }
    }
}

private fun io.ktor.server.application.ApplicationCall.stocktakeId(): Long =
    parameters["id"]?.toLongOrNull()
        ?: throw IllegalArgumentException("Mã phiếu kiểm kê không hợp lệ.")

private fun io.ktor.server.application.ApplicationCall.stocktakeUserId(): Long =
    stocktakePrincipal().userId.toLong()

private fun io.ktor.server.application.ApplicationCall.isStocktakeAdmin(): Boolean =
    stocktakePrincipal().role == "ADMIN"

private fun io.ktor.server.application.ApplicationCall.stocktakePrincipal() =
    getPrincipal() ?: throw UnauthorizedException()
