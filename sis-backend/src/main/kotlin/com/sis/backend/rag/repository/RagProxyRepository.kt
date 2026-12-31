package com.sis.backend.rag.repository

import com.sis.backend.exception.UpstreamUnavailableException
import com.sis.backend.rag.dto.RagForwardQueryRequest
import com.sis.backend.rag.dto.RagUpload
import com.sis.backend.rag.dto.CreateRagChatSessionRequest
import com.sis.backend.rag.dto.RenameRagChatSessionRequest
import com.sis.backend.rag.dto.UpdateRagDocumentRequest
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.put
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.forms.append
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import java.io.IOException

data class RagProxyResponse(
    val status: HttpStatusCode,
    val body: String
)

class RagProxyRepository(
    private val httpClient: HttpClient,
    private val baseUrl: String
) {
    suspend fun listDocuments(role: String): RagProxyResponse = proxy {
        httpClient.get("$baseUrl/api/rag/documents") {
            parameter("role", role)
        }
    }

    suspend fun getDocument(documentId: Long, role: String): RagProxyResponse = proxy {
        httpClient.get("$baseUrl/api/rag/documents/$documentId") {
            parameter("role", role)
        }
    }

    suspend fun query(request: RagForwardQueryRequest): RagProxyResponse = proxy {
        httpClient.post("$baseUrl/api/rag/query") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    suspend fun listChatSessions(userId: String): RagProxyResponse = proxy {
        httpClient.get("$baseUrl/api/rag/sessions") {
            parameter("userId", userId)
        }
    }

    suspend fun getChatSession(sessionId: String, userId: String): RagProxyResponse = proxy {
        httpClient.get("$baseUrl/api/rag/sessions/$sessionId") {
            parameter("userId", userId)
        }
    }

    suspend fun createChatSession(
        request: CreateRagChatSessionRequest,
        userId: String,
        role: String
    ): RagProxyResponse = proxy {
        httpClient.post("$baseUrl/api/rag/sessions") {
            parameter("userId", userId)
            parameter("role", role)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    suspend fun renameChatSession(
        sessionId: String,
        userId: String,
        request: RenameRagChatSessionRequest
    ): RagProxyResponse = proxy {
        httpClient.patch("$baseUrl/api/rag/sessions/$sessionId") {
            parameter("userId", userId)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    suspend fun deleteChatSession(sessionId: String, userId: String): RagProxyResponse = proxy {
        httpClient.delete("$baseUrl/api/rag/sessions/$sessionId") {
            parameter("userId", userId)
        }
    }

    suspend fun deleteAllChatSessions(userId: String): RagProxyResponse = proxy {
        httpClient.delete("$baseUrl/api/rag/sessions") {
            parameter("userId", userId)
        }
    }

    suspend fun uploadDocument(upload: RagUpload, userId: String): RagProxyResponse = proxy {
        httpClient.submitFormWithBinaryData(
            url = "$baseUrl/api/rag/documents/upload",
            formData = formData {
                append(
                    "file",
                    upload.content,
                    Headers.build {
                        append(HttpHeaders.ContentType, ContentType.Application.Pdf.toString())
                        append(
                            HttpHeaders.ContentDisposition,
                            "filename=\"${upload.fileName.replace("\"", "")}\""
                        )
                    }
                )
                append("allowedRoles", upload.allowedRoles ?: "ADMIN,WAREHOUSE_STAFF")
                append("uploadedBy", userId)
                append("category", upload.category ?: "GUIDE")
                upload.title?.let { append("title", it) }
            }
        )
    }

    suspend fun replaceDocumentContent(
        documentId: Long,
        upload: RagUpload,
        userId: String
    ): RagProxyResponse = proxy {
        httpClient.submitFormWithBinaryData(
            url = "$baseUrl/api/rag/documents/$documentId/content",
            formData = formData {
                append(
                    "file",
                    upload.content,
                    Headers.build {
                        append(HttpHeaders.ContentType, ContentType.Application.Pdf.toString())
                        append(
                            HttpHeaders.ContentDisposition,
                            "filename=\"${upload.fileName.replace("\"", "")}\""
                        )
                    }
                )
                append("uploadedBy", userId)
                upload.allowedRoles?.let { append("allowedRoles", it) }
                upload.category?.let { append("category", it) }
                upload.title?.let { append("title", it) }
            }
        )
    }

    suspend fun updateDocument(
        documentId: Long,
        request: UpdateRagDocumentRequest
    ): RagProxyResponse = proxy {
        httpClient.patch("$baseUrl/api/rag/documents/$documentId") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    suspend fun deleteDocument(
        documentId: Long,
        hardDelete: Boolean
    ): RagProxyResponse = proxy {
        httpClient.delete("$baseUrl/api/rag/documents/$documentId") {
            parameter("hard", hardDelete)
        }
    }

    private suspend fun proxy(request: suspend () -> HttpResponse): RagProxyResponse {
        try {
            val response = request()
            return RagProxyResponse(response.status, response.bodyAsText())
        } catch (exception: IOException) {
            throw UpstreamUnavailableException(
                "Dịch vụ trợ lý AI hiện không khả dụng. Vui lòng thử lại sau.",
                exception
            )
        } catch (exception: HttpRequestTimeoutException) {
            throw UpstreamUnavailableException(
                "Dịch vụ trợ lý AI phản hồi quá thời gian. Vui lòng thử lại sau.",
                exception
            )
        }
    }
}
