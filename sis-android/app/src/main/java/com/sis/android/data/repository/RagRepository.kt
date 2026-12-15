package com.sis.android.data.repository

import com.sis.android.data.model.RagQueryRequest
import com.sis.android.data.model.RagQueryResponse
import com.sis.android.data.model.RagChatSession
import com.sis.android.data.model.RagChatSessionHistory
import com.sis.android.data.model.CreateRagChatSessionRequest
import com.sis.android.data.model.RenameRagChatSessionRequest
import com.sis.android.data.model.RagDocument
import com.sis.android.data.model.RagDocumentDetail
import com.sis.android.data.model.UpdateRagDocumentRequest
import com.sis.android.data.remote.ApiService
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject
import retrofit2.Response

class RagRepository(
    private val apiService: ApiService
) {
    suspend fun query(request: RagQueryRequest): RagQueryResponse {
        val response = apiService.queryRag(request)
        if (!response.isSuccessful) {
            throw IllegalStateException(
                responseError(response, "Không thể gửi câu hỏi đến trợ lý AI.")
            )
        }
        return response.body()
            ?: throw IllegalStateException("Trợ lý AI trả về dữ liệu không hợp lệ.")
    }

    suspend fun getChatSessions(): List<RagChatSession> =
        requireSuccessful(
            apiService.getRagChatSessions(),
            "Không thể tải lịch sử trò chuyện."
        )

    suspend fun createChatSession(title: String? = null): RagChatSession =
        requireSuccessful(
            apiService.createRagChatSession(CreateRagChatSessionRequest(title)),
            "Không thể tạo phiên chat mới."
        )

    suspend fun getChatSession(sessionId: String): RagChatSessionHistory =
        requireSuccessful(
            apiService.getRagChatSession(sessionId),
            "Không thể tải nội dung phiên chat."
        )

    suspend fun renameChatSession(sessionId: String, title: String): RagChatSession =
        requireSuccessful(
            apiService.renameRagChatSession(
                sessionId,
                RenameRagChatSessionRequest(title)
            ),
            "Không thể đổi tên phiên chat."
        )

    suspend fun deleteChatSession(sessionId: String) {
        requireSuccessful(
            apiService.deleteRagChatSession(sessionId),
            "Không thể xóa phiên chat."
        )
    }

    suspend fun deleteAllChatSessions() {
        requireSuccessful(
            apiService.deleteAllRagChatSessions(),
            "Không thể xóa lịch sử trò chuyện."
        )
    }

    suspend fun getDocuments(): List<RagDocument> =
        requireSuccessful(apiService.getRagDocuments(), "Không thể tải danh sách tài liệu.")

    suspend fun getDocument(documentId: Long): RagDocumentDetail =
        requireSuccessful(apiService.getRagDocument(documentId), "Không thể tải thông tin tài liệu.")

    suspend fun uploadDocument(
        fileName: String,
        content: ByteArray,
        title: String,
        category: String,
        allowedRoles: String
    ) {
        requireSuccessful(
            apiService.uploadRagDocument(
                file = pdfPart(fileName, content),
                allowedRoles = allowedRoles.toTextPart(),
                category = category.toTextPart(),
                title = title.toTextPart()
            ),
            "Không thể tải tài liệu lên."
        )
    }

    suspend fun replaceDocumentContent(
        documentId: Long,
        fileName: String,
        content: ByteArray,
        title: String,
        category: String,
        allowedRoles: String
    ) {
        requireSuccessful(
            apiService.replaceRagDocumentContent(
                documentId = documentId,
                file = pdfPart(fileName, content),
                allowedRoles = allowedRoles.toTextPart(),
                category = category.toTextPart(),
                title = title.toTextPart()
            ),
            "Không thể thay nội dung tài liệu."
        )
    }

    suspend fun updateDocument(
        documentId: Long,
        request: UpdateRagDocumentRequest
    ) {
        requireSuccessful(
            apiService.updateRagDocument(documentId, request),
            "Không thể cập nhật metadata."
        )
    }

    suspend fun setDocumentActive(documentId: Long, active: Boolean) {
        updateDocument(documentId, UpdateRagDocumentRequest(isActive = active))
    }

    suspend fun deleteDocumentPermanently(documentId: Long) {
        requireSuccessful(
            apiService.deleteRagDocument(documentId, hardDelete = true),
            "Không thể xóa tài liệu vĩnh viễn."
        )
    }

    private fun pdfPart(fileName: String, content: ByteArray): MultipartBody.Part =
        MultipartBody.Part.createFormData(
            "file",
            fileName,
            content.toRequestBody("application/pdf".toMediaType())
        )

    private fun String.toTextPart() =
        toRequestBody("text/plain".toMediaType())

    private fun <T> requireSuccessful(
        response: Response<T>,
        fallbackMessage: String
    ): T {
        if (!response.isSuccessful) {
            throw IllegalStateException(
                responseError(response, fallbackMessage)
            )
        }
        return response.body() ?: throw IllegalStateException(fallbackMessage)
    }

    private fun responseError(response: Response<*>, fallbackMessage: String): String {
        val details = response.errorBody()?.string()?.takeIf(String::isNotBlank)
            ?: return "$fallbackMessage (HTTP ${response.code()})."
        val payload = try {
            JSONObject(details)
        } catch (_: JSONException) {
            null
        }
        val message = payload?.optString("message")?.takeIf(String::isNotBlank)
            ?: payload?.optString("error")?.takeIf(String::isNotBlank)
        return message ?: details
    }
}
