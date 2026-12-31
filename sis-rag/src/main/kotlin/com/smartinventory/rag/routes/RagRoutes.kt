package com.smartinventory.rag.routes

import com.smartinventory.rag.repository.RagRepository
import com.smartinventory.rag.llm.GeminiServiceException
import com.smartinventory.rag.llm.GeminiTimeoutException
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.http.content.streamProvider
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.logging.Logger

private val logger = Logger.getLogger("com.smartinventory.rag.routes.RagRoutes")

@Serializable
data class RagQueryRequest(
    val question: String,
    val role: String? = "WAREHOUSE_STAFF",
    val sessionId: String? = null,
    val topK: Int = 5,
    val userId: String? = "anonymous",
    val documentId: Long? = null
)

@Serializable
data class UpdateDocumentRequest(
    val title: String? = null,
    val category: String? = null,
    val allowedRoles: String? = null,
    val isActive: Boolean? = null
)

@Serializable
data class CreateChatSessionRequest(
    val title: String? = null
)

@Serializable
data class RenameChatSessionRequest(
    val title: String
)

@Serializable
data class ApiErrorResponse(
    val error: String
)

private data class UploadedPdf(
    val file: File,
    val fileName: String,
    val title: String?,
    val allowedRoles: String,
    val uploadedBy: String,
    val category: String
)

fun Route.ragRoutes(
    ragRepository: RagRepository,
    uploadDir: File = File("uploads")
) {
    require(uploadDir.exists() || uploadDir.mkdirs()) {
        "Không thể tạo thư mục lưu PDF: ${uploadDir.absolutePath}"
    }
    require(uploadDir.isDirectory && uploadDir.canWrite()) {
        "Thư mục lưu PDF không tồn tại hoặc không có quyền ghi: ${uploadDir.absolutePath}"
    }

    route("/api/rag") {
        get("/sessions") {
            val userId = call.request.queryParameters["userId"]?.trim()
                ?.takeIf(String::isNotBlank)
            if (userId == null) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("Thiếu userId hợp lệ."))
                return@get
            }
            call.respond(HttpStatusCode.OK, ragRepository.listChatSessions(userId))
        }

        post("/sessions") {
            val userId = call.request.queryParameters["userId"]?.trim()
                ?.takeIf(String::isNotBlank)
            if (userId == null) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("Thiếu userId hợp lệ."))
                return@post
            }
            val request = call.receive<CreateChatSessionRequest>()
            if (request.title != null &&
                (request.title.isBlank() || request.title.trim().length > 80)
            ) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("Tên phiên chat phải có từ 1 đến 80 ký tự.")
                )
                return@post
            }
            val role = call.request.queryParameters["role"] ?: "WAREHOUSE_STAFF"
            call.respond(
                HttpStatusCode.Created,
                ragRepository.createChatSession(userId, role, request.title)
            )
        }

        get("/sessions/{id}") {
            val sessionId = call.parameters["id"]?.toLongOrNull()?.takeIf { it > 0 }
            val userId = call.request.queryParameters["userId"]?.trim()
                ?.takeIf(String::isNotBlank)
            if (sessionId == null || userId == null) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("Phiên chat không hợp lệ."))
                return@get
            }
            val history = ragRepository.getChatSession(sessionId.toString(), userId)
            if (history == null) {
                call.respond(HttpStatusCode.NotFound, ApiErrorResponse("Không tìm thấy phiên chat."))
                return@get
            }
            call.respond(HttpStatusCode.OK, history)
        }

        patch("/sessions/{id}") {
            val sessionId = call.parameters["id"]?.toLongOrNull()?.takeIf { it > 0 }
            val userId = call.request.queryParameters["userId"]?.trim()
                ?.takeIf(String::isNotBlank)
            if (sessionId == null || userId == null) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("Phiên chat không hợp lệ."))
                return@patch
            }
            val request = call.receive<RenameChatSessionRequest>()
            if (request.title.isBlank() || request.title.trim().length > 80) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("Tên phiên chat phải có từ 1 đến 80 ký tự.")
                )
                return@patch
            }
            val renamed = ragRepository.renameChatSession(
                sessionId = sessionId.toString(),
                userId = userId,
                title = request.title
            )
            if (renamed == null) {
                call.respond(HttpStatusCode.NotFound, ApiErrorResponse("Không tìm thấy phiên chat."))
                return@patch
            }
            call.respond(HttpStatusCode.OK, renamed)
        }

        delete("/sessions") {
            val userId = call.request.queryParameters["userId"]?.trim()
                ?.takeIf(String::isNotBlank)
            if (userId == null) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("Thiếu userId hợp lệ."))
                return@delete
            }
            val deletedCount = ragRepository.deleteAllChatSessions(userId)
            call.respond(HttpStatusCode.OK, mapOf("deletedCount" to deletedCount))
        }

        delete("/sessions/{id}") {
            val sessionId = call.parameters["id"]?.toLongOrNull()?.takeIf { it > 0 }
            val userId = call.request.queryParameters["userId"]?.trim()
                ?.takeIf(String::isNotBlank)
            if (sessionId == null || userId == null) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("Phiên chat không hợp lệ."))
                return@delete
            }
            if (!ragRepository.deleteChatSession(sessionId.toString(), userId)) {
                call.respond(HttpStatusCode.NotFound, ApiErrorResponse("Không tìm thấy phiên chat."))
                return@delete
            }
            call.respond(HttpStatusCode.OK, mapOf("deleted" to true))
        }

        get("/documents") {
            val role = call.request.queryParameters["role"] ?: "WAREHOUSE_STAFF"
            call.respond(HttpStatusCode.OK, ragRepository.listDocuments(role))
        }

        get("/documents/{id}") {
            val docId = call.parameters["id"]?.toLongOrNull()
            if (docId == null || docId <= 0) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("ID tài liệu không hợp lệ."))
                return@get
            }
            val includeChunks = call.request.queryParameters["includeChunks"]?.toBooleanStrictOrNull() ?: true
            val role = call.request.queryParameters["role"] ?: "WAREHOUSE_STAFF"
            val detail = ragRepository.getDocumentDetail(
                docId = docId,
                includeChunks = includeChunks,
                role = role
            )
            if (detail == null) {
                call.respond(HttpStatusCode.NotFound, ApiErrorResponse("Không tìm thấy tài liệu."))
                return@get
            }
            call.respond(HttpStatusCode.OK, detail)
        }

        post("/documents/upload") {
            val upload = call.receivePdfUpload(uploadDir) ?: return@post
            try {
                val result = ragRepository.ingestPdf(
                    pdfFile = upload.file,
                    allowedRoles = upload.allowedRoles,
                    uploadedBy = upload.uploadedBy,
                    category = upload.category,
                    titleOverride = upload.title,
                    displayFileName = upload.fileName
                )
                val statusCode = ingestionStatusCode(result.errorCode, result.status)
                call.respond(statusCode, result)
            } finally {
                ragRepository.cleanupUnreferencedUpload(upload.file)
            }
        }

        put("/documents/{id}/content") {
            val docId = call.parameters["id"]?.toLongOrNull()
            if (docId == null || docId <= 0) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("ID tài liệu không hợp lệ."))
                return@put
            }
            val existing = ragRepository.getDocumentDetail(docId, includeChunks = false)
            if (existing == null) {
                call.respond(HttpStatusCode.NotFound, ApiErrorResponse("Không tìm thấy tài liệu."))
                return@put
            }

            val upload = call.receivePdfUpload(
                uploadDir = uploadDir,
                defaultAllowedRoles = allowedRolesCsv(existing.allowedRoles),
                defaultTitle = existing.title,
                defaultCategory = existing.category
            ) ?: return@put
            try {
                val result = ragRepository.ingestPdf(
                    pdfFile = upload.file,
                    allowedRoles = upload.allowedRoles,
                    uploadedBy = upload.uploadedBy,
                    category = upload.category,
                    titleOverride = upload.title,
                    displayFileName = upload.fileName,
                    replaceDocumentId = docId
                )
                val statusCode = ingestionStatusCode(result.errorCode, result.status)
                call.respond(statusCode, result)
            } finally {
                ragRepository.cleanupUnreferencedUpload(upload.file)
            }
        }

        patch("/documents/{id}") {
            val docId = call.parameters["id"]?.toLongOrNull()
            if (docId == null || docId <= 0) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("ID tài liệu không hợp lệ."))
                return@patch
            }
            val req = call.receive<UpdateDocumentRequest>()
            val updated = ragRepository.updateDocumentMetadata(
                docId = docId,
                title = req.title,
                category = req.category,
                allowedRoles = req.allowedRoles,
                isActive = req.isActive
            )
            if (updated == null) {
                call.respond(HttpStatusCode.NotFound, ApiErrorResponse("Không tìm thấy tài liệu."))
                return@patch
            }
            call.respond(HttpStatusCode.OK, updated)
        }

        delete("/documents/{id}") {
            val docId = call.parameters["id"]?.toLongOrNull()
            if (docId == null || docId <= 0) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("ID tài liệu không hợp lệ."))
                return@delete
            }
            val hardDelete = call.request.queryParameters["hard"]?.toBooleanStrictOrNull() ?: false

            if (!hardDelete) {
                val deactivated = ragRepository.setDocumentActive(docId = docId, active = false)
                if (deactivated == null) {
                    call.respond(HttpStatusCode.NotFound, ApiErrorResponse("Không tìm thấy tài liệu."))
                    return@delete
                }
                call.respond(HttpStatusCode.OK, deactivated)
                return@delete
            }

            val deleted = try {
                ragRepository.deleteDocument(docId = docId)
            } catch (exception: IOException) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ApiErrorResponse(exception.message ?: "Không thể xóa file PDF gốc.")
                )
                return@delete
            }
            if (!deleted) {
                call.respond(HttpStatusCode.NotFound, ApiErrorResponse("Không tìm thấy tài liệu."))
                return@delete
            }
            call.respond(HttpStatusCode.OK, mapOf("deleted" to "true"))
        }

        post("/query") {
            val req = call.receive<RagQueryRequest>()
            if (req.question.isBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("Trường 'question' không được để trống.")
                )
                return@post
            }
            if (req.documentId != null && req.documentId <= 0) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("ID tài liệu không hợp lệ.")
                )
                return@post
            }

            try {
                val result = ragRepository.queryRag(
                    question = req.question,
                    role = req.role,
                    sessionId = req.sessionId,
                    topK = req.topK,
                    userId = req.userId?.takeIf { it.isNotBlank() } ?: "anonymous",
                    documentId = req.documentId
                )
                call.respond(HttpStatusCode.OK, result)
            } catch (exception: GeminiTimeoutException) {
                logger.warning("Gemini query timed out.")
                call.respond(
                    HttpStatusCode.GatewayTimeout,
                    ApiErrorResponse("Dịch vụ Gemini không phản hồi đúng hạn. Vui lòng thử lại.")
                )
            } catch (exception: GeminiServiceException) {
                logger.warning(
                    "Gemini query failed (${exception.javaClass.simpleName})."
                )
                call.respond(
                    HttpStatusCode.BadGateway,
                    ApiErrorResponse("Dịch vụ Gemini hiện không thể xử lý yêu cầu. Vui lòng thử lại.")
                )
            } catch (exception: Exception) {
                logger.warning("RAG query failed: ${exception.message}")
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ApiErrorResponse("Truy vấn RAG thất bại: ${exception.message ?: "Lỗi nội bộ."}")
                )
            }
        }
    }
}

private fun ingestionStatusCode(errorCode: String?, status: String): HttpStatusCode =
    when {
        status != "FAILED" -> HttpStatusCode.OK
        errorCode == "GEMINI_TIMEOUT" -> HttpStatusCode.GatewayTimeout
        errorCode == "EMBEDDING_FAILED" -> HttpStatusCode.BadGateway
        errorCode == "INDEXING_FAILED" -> HttpStatusCode.InternalServerError
        else -> HttpStatusCode.UnprocessableEntity
    }

private suspend fun io.ktor.server.application.ApplicationCall.receivePdfUpload(
    uploadDir: File,
    defaultAllowedRoles: String = "ADMIN,WAREHOUSE_STAFF",
    defaultTitle: String? = null,
    defaultCategory: String = "GUIDE"
): UploadedPdf? {
    var fileName: String? = null
    var title = defaultTitle
    var allowedRoles = defaultAllowedRoles
    var uploadedBy = "SYSTEM"
    var category = defaultCategory
    var savedFile: File? = null

    receiveMultipart().forEachPart { part ->
        when (part) {
            is PartData.FileItem -> {
                val originalName = part.originalFileName.orEmpty()
                fileName = originalName.substringAfterLast('/').substringAfterLast('\\')
                if (!fileName.isNullOrBlank()) {
                    val target = File(uploadDir, "${UUID.randomUUID()}_$fileName")
                    part.streamProvider().use { input ->
                        target.outputStream().buffered().use { output -> input.copyTo(output) }
                    }
                    savedFile = target
                }
            }
            is PartData.FormItem -> {
                val value = part.value.trim()
                when (part.name) {
                    "allowedRoles", "role" -> if (value.isNotEmpty()) allowedRoles = value
                    "uploadedBy" -> if (value.isNotEmpty()) uploadedBy = value
                    "category" -> if (value.isNotEmpty()) category = value
                    "title" -> if (value.isNotEmpty()) title = value
                }
            }
            else -> Unit
        }
        part.dispose()
    }

    val safeName = fileName
    val file = savedFile
    val error = when {
        safeName.isNullOrBlank() || file == null || !file.exists() ->
            "Thiếu file PDF trong trường multipart."
        file.length() == 0L ->
            "File PDF không có dữ liệu."
        !safeName.endsWith(".pdf", ignoreCase = true) ->
            "Chỉ hỗ trợ file định dạng .pdf."
        allowedRoles.isBlank() || !allowedRoles.split(',').all {
            it.trim().uppercase() in setOf("ADMIN", "WAREHOUSE_STAFF")
        } -> "allowedRoles chỉ nhận ADMIN và WAREHOUSE_STAFF."
        else -> null
    }
    if (error != null) {
        file?.delete()
        respond(HttpStatusCode.BadRequest, ApiErrorResponse(error))
        return null
    }

    return UploadedPdf(
        file = requireNotNull(file),
        fileName = requireNotNull(safeName),
        title = title,
        allowedRoles = allowedRoles,
        uploadedBy = uploadedBy,
        category = category
    )
}

private fun allowedRolesCsv(allowedRoles: String?): String =
    listOf("ADMIN", "WAREHOUSE_STAFF")
        .filter { allowedRoles?.contains("\"$it\"") == true }
        .joinToString(",")
        .ifBlank { "ADMIN" }