package com.sis.backend.rag.routes

import com.sis.backend.entity.UserRole
import com.sis.backend.exception.ForbiddenException
import com.sis.backend.exception.UnauthorizedException
import com.sis.backend.rag.controller.RagController
import com.sis.backend.rag.dto.RagQueryRequest
import com.sis.backend.rag.dto.RagUpload
import com.sis.backend.rag.dto.CreateRagChatSessionRequest
import com.sis.backend.rag.dto.RenameRagChatSessionRequest
import com.sis.backend.rag.dto.UpdateRagDocumentRequest
import com.sis.backend.security.AuthContract
import com.sis.backend.security.getUserId
import com.sis.backend.security.getUserRole
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.http.content.streamProvider
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.auth.authenticate
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Route.ragRoutes(controller: RagController) {
    authenticate(AuthContract.PROVIDER) {
        route("/api/rag") {
            get("/sessions") {
                call.requireRagAccess(UserRole.ADMIN, UserRole.WAREHOUSE_STAFF)
                call.respondWithProxy(
                    controller.listChatSessions(
                        userId = call.getUserId().toString()
                    )
                )
            }

            post("/sessions") {
                call.requireRagAccess(UserRole.ADMIN, UserRole.WAREHOUSE_STAFF)
                val request = call.receive<CreateRagChatSessionRequest>()
                if (request.title != null &&
                    (request.title.isBlank() || request.title.trim().length > 80)
                ) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Tên phiên chat phải có từ 1 đến 80 ký tự.")
                    )
                    return@post
                }
                call.respondWithProxy(
                    controller.createChatSession(
                        request = request,
                        userId = call.getUserId().toString(),
                        role = call.getUserRole().name
                    )
                )
            }

            get("/sessions/{id}") {
                call.requireRagAccess(UserRole.ADMIN, UserRole.WAREHOUSE_STAFF)
                val sessionId = call.parameters["id"]?.toLongOrNull()
                if (sessionId == null || sessionId <= 0) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "ID phiên chat không hợp lệ.")
                    )
                    return@get
                }
                call.respondWithProxy(
                    controller.getChatSession(
                        sessionId = sessionId.toString(),
                        userId = call.getUserId().toString()
                    )
                )
            }

            patch("/sessions/{id}") {
                call.requireRagAccess(UserRole.ADMIN, UserRole.WAREHOUSE_STAFF)
                val sessionId = call.parameters["id"]?.toLongOrNull()
                if (sessionId == null || sessionId <= 0) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "ID phiên chat không hợp lệ.")
                    )
                    return@patch
                }
                val request = call.receive<RenameRagChatSessionRequest>()
                if (request.title.isBlank() || request.title.trim().length > 80) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Tên phiên chat phải có từ 1 đến 80 ký tự.")
                    )
                    return@patch
                }
                call.respondWithProxy(
                    controller.renameChatSession(
                        sessionId = sessionId.toString(),
                        userId = call.getUserId().toString(),
                        request = request
                    )
                )
            }

            delete("/sessions") {
                call.requireRagAccess(UserRole.ADMIN, UserRole.WAREHOUSE_STAFF)
                call.respondWithProxy(
                    controller.deleteAllChatSessions(
                        userId = call.getUserId().toString()
                    )
                )
            }

            delete("/sessions/{id}") {
                call.requireRagAccess(UserRole.ADMIN, UserRole.WAREHOUSE_STAFF)
                val sessionId = call.parameters["id"]?.toLongOrNull()
                if (sessionId == null || sessionId <= 0) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "ID phiên chat không hợp lệ.")
                    )
                    return@delete
                }
                call.respondWithProxy(
                    controller.deleteChatSession(
                        sessionId = sessionId.toString(),
                        userId = call.getUserId().toString()
                    )
                )
            }

            get("/documents") {
                val role = call.getUserRole()
                call.requireRagAccess(UserRole.ADMIN, UserRole.WAREHOUSE_STAFF)
                call.respondWithProxy(controller.listDocuments(role.name))
            }

            get("/documents/{id}") {
                val role = call.getUserRole()
                call.requireRagAccess(UserRole.ADMIN, UserRole.WAREHOUSE_STAFF)
                val documentId = call.parameters["id"]?.toLongOrNull()
                if (documentId == null || documentId <= 0) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "ID tài liệu không hợp lệ.")
                    )
                    return@get
                }
                call.respondWithProxy(controller.getDocument(documentId, role.name))
            }

            post("/query") {
                val role = call.getUserRole()
                call.requireRagAccess(UserRole.ADMIN, UserRole.WAREHOUSE_STAFF)
                val request = call.receive<RagQueryRequest>()
                if (request.question.isBlank()) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Trường 'question' không được để trống.")
                    )
                    return@post
                }
                if (request.documentId != null && request.documentId <= 0) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "ID tài liệu không hợp lệ.")
                    )
                    return@post
                }
                call.respondWithProxy(
                    controller.query(
                        request = request,
                        role = role.name,
                        userId = call.getUserId().toString()
                    )
                )
            }

            post("/documents/upload") {
                call.requireRagAccess(UserRole.ADMIN)
                val userId = call.getUserId().toString()
                val multipart = call.receiveMultipart()
                var fileName: String? = null
                var fileContent: ByteArray? = null
                var allowedRoles = "ADMIN,WAREHOUSE_STAFF"
                var category = "GUIDE"
                var title: String? = null

                multipart.forEachPart { part ->
                    when (part) {
                        is PartData.FileItem -> {
                            val originalName = part.originalFileName.orEmpty()
                            fileName = originalName
                                .substringAfterLast('/')
                                .substringAfterLast('\\')
                            fileContent = part.streamProvider().use { it.readBytes() }
                        }
                        is PartData.FormItem -> when (part.name) {
                            "allowedRoles" -> allowedRoles = part.value.trim()
                            "category" -> category = part.value.trim()
                            "title" -> title = part.value.trim().takeIf(String::isNotEmpty)
                        }
                        else -> Unit
                    }
                    part.dispose()
                }

                val safeFileName = fileName
                val bytes = fileContent
                if (safeFileName.isNullOrBlank() || bytes == null || bytes.isEmpty()) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Thiếu file PDF trong trường multipart.")
                    )
                    return@post
                }
                if (!safeFileName.endsWith(".pdf", ignoreCase = true)) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Chỉ hỗ trợ file định dạng .pdf.")
                    )
                    return@post
                }
                if (!allowedRoles.split(',').all {
                        it.trim().uppercase() in setOf("ADMIN", "WAREHOUSE_STAFF")
                    } || allowedRoles.isBlank()
                ) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "allowedRoles chỉ nhận ADMIN và WAREHOUSE_STAFF.")
                    )
                    return@post
                }

                call.respondWithProxy(
                    controller.uploadDocument(
                        RagUpload(safeFileName, bytes, allowedRoles, category, title),
                        userId
                    )
                )
            }

            put("/documents/{id}/content") {
                call.requireRagAccess(UserRole.ADMIN)
                val documentId = call.parameters["id"]?.toLongOrNull()
                if (documentId == null || documentId <= 0) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "ID tài liệu không hợp lệ.")
                    )
                    return@put
                }

                val multipart = call.receiveMultipart()
                var fileName: String? = null
                var fileContent: ByteArray? = null
                var allowedRoles: String? = null
                var category: String? = null
                var title: String? = null
                multipart.forEachPart { part ->
                    when (part) {
                        is PartData.FileItem -> {
                            val originalName = part.originalFileName.orEmpty()
                            fileName = originalName
                                .substringAfterLast('/')
                                .substringAfterLast('\\')
                            fileContent = part.streamProvider().use { it.readBytes() }
                        }
                        is PartData.FormItem -> when (part.name) {
                            "allowedRoles" -> allowedRoles = part.value.trim()
                            "category" -> category = part.value.trim()
                            "title" -> title = part.value.trim().takeIf(String::isNotEmpty)
                        }
                        else -> Unit
                    }
                    part.dispose()
                }

                val safeFileName = fileName
                val bytes = fileContent
                val rolesToValidate = allowedRoles
                if (safeFileName.isNullOrBlank() || bytes == null || bytes.isEmpty()) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Thiếu file PDF trong trường multipart.")
                    )
                    return@put
                }
                if (!safeFileName.endsWith(".pdf", ignoreCase = true)) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Chỉ hỗ trợ file định dạng .pdf.")
                    )
                    return@put
                }
                if (rolesToValidate != null &&
                    (rolesToValidate.isBlank() || !rolesToValidate.split(',').all {
                        it.trim().uppercase() in setOf("ADMIN", "WAREHOUSE_STAFF")
                    })
                ) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "allowedRoles chỉ nhận ADMIN và WAREHOUSE_STAFF.")
                    )
                    return@put
                }
                call.respondWithProxy(
                    controller.replaceDocumentContent(
                        documentId,
                        RagUpload(safeFileName, bytes, allowedRoles, category, title),
                        call.getUserId().toString()
                    )
                )
            }

            patch("/documents/{id}") {
                call.requireRagAccess(UserRole.ADMIN)
                val documentId = call.parameters["id"]?.toLongOrNull()
                if (documentId == null || documentId <= 0) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "ID tài liệu không hợp lệ.")
                    )
                    return@patch
                }
                val request = call.receive<UpdateRagDocumentRequest>()
                request.allowedRoles?.let { roles ->
                    if (roles.isNotBlank() && !roles.split(',').all {
                            it.trim().uppercase() in setOf("ADMIN", "WAREHOUSE_STAFF")
                        }
                    ) {
                        call.respond(
                            HttpStatusCode.BadRequest,
                            mapOf("error" to "allowedRoles chỉ nhận ADMIN và WAREHOUSE_STAFF.")
                        )
                        return@patch
                    }
                }
                call.respondWithProxy(controller.updateDocument(documentId, request))
            }

            delete("/documents/{id}") {
                call.requireRagAccess(UserRole.ADMIN)
                val documentId = call.parameters["id"]?.toLongOrNull()
                if (documentId == null || documentId <= 0) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "ID tài liệu không hợp lệ.")
                    )
                    return@delete
                }
                val hardDelete = call.request.queryParameters["hard"]?.toBooleanStrictOrNull() ?: false
                call.respondWithProxy(controller.deleteDocument(documentId, hardDelete))
            }
        }
    }
}

private fun io.ktor.server.application.ApplicationCall.requireRagAccess(vararg allowedRoles: UserRole) {
    if (getUserRole() !in allowedRoles) {
        throw ForbiddenException("Bạn không có quyền truy cập chức năng RAG này.")
    }
    if (getUserId() <= 0) {
        throw UnauthorizedException("Token thiếu thông tin user ID hợp lệ.")
    }
}

private suspend fun io.ktor.server.application.ApplicationCall.respondWithProxy(
    response: com.sis.backend.rag.repository.RagProxyResponse
) {
    respondText(
        text = response.body,
        contentType = ContentType.Application.Json,
        status = response.status
    )
}
