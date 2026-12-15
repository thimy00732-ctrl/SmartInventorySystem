package com.smartinventory.rag.llm

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CancellationException
import java.io.Closeable

data class RetrievedChunk(
    val chunkId: Long,
    val documentId: Long,
    val fileName: String,
    val pageNumber: Int,
    val content: String,
    val distance: Float? = null
)

data class ConversationTurn(
    val question: String,
    val answer: String
)

data class GeminiConfig(
    val apiKey: String,
    val baseUrl: String = "https://generativelanguage.googleapis.com/v1beta",
    val embeddingModel: String = "models/gemini-embedding-001",
    val chatModel: String = "models/gemini-2.5-flash",
    val embeddingDimension: Int = 768
) {
    companion object {
        fun fromEnv(): GeminiConfig {
            val apiKey = System.getenv("GEMINI_API_KEY")
                ?.takeIf { it.isNotBlank() }
                ?: error("Thiếu biến môi trường GEMINI_API_KEY")

            val baseUrl = (System.getenv("GEMINI_BASE_URL")
                ?.takeIf { it.isNotBlank() }
                ?: "https://generativelanguage.googleapis.com/v1beta")
                .trimEnd('/')

            val embeddingModel = normalizeModelName(
                System.getenv("GEMINI_EMBEDDING_MODEL")?.takeIf { it.isNotBlank() }
                    ?: "gemini-embedding-001"
            )
            val chatModel = normalizeModelName(
                System.getenv("GEMINI_CHAT_MODEL")?.takeIf { it.isNotBlank() }
                    ?: System.getenv("GEMINI_LLM_MODEL")?.takeIf { it.isNotBlank() }
                    ?: "gemini-2.5-flash"
            )
            val dimension = System.getenv("RAG_EMBEDDING_DIMENSION")
                ?.toIntOrNull()
                ?.coerceAtLeast(1)
                ?: 768

            return GeminiConfig(
                apiKey = apiKey,
                baseUrl = baseUrl,
                embeddingModel = embeddingModel,
                chatModel = chatModel,
                embeddingDimension = dimension
            )
        }

        private fun normalizeModelName(raw: String): String {
            val trimmed = raw.trim()
            return if (trimmed.startsWith("models/")) trimmed else "models/$trimmed"
        }
    }
}

open class GeminiServiceException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)

class GeminiTimeoutException(cause: Throwable) :
    GeminiServiceException("Gemini không phản hồi trong thời gian cho phép.", cause)

class GeminiUpstreamException(message: String, cause: Throwable? = null) :
    GeminiServiceException(message, cause)

class GeminiService(
    private val config: GeminiConfig = GeminiConfig.fromEnv(),
    private val httpClient: HttpClient = defaultHttpClient()
) : Closeable {

    companion object {
        fun defaultHttpClient(): HttpClient = HttpClient(CIO) {
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        encodeDefaults = true
                    }
                )
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 60_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 60_000
            }
        }
    }

    suspend fun embedText(
        text: String,
        taskType: String = "RETRIEVAL_DOCUMENT"
    ): FloatArray {
        require(text.isNotBlank()) { "Nội dung cần tạo embedding không được rỗng" }

        val url = "${config.baseUrl}/${config.embeddingModel}:embedContent?key=${config.apiKey}"
        val response = postForModel<EmbedContentRequest, EmbedContentResponse>(
            url = url,
            request = EmbedContentRequest(
                model = config.embeddingModel,
                content = GeminiContent(parts = listOf(GeminiPart(text = text))),
                taskType = taskType,
                outputDimensionality = config.embeddingDimension
            )
        )

        val values = response.embedding?.values
            ?.takeIf { it.isNotEmpty() }
            ?: throw GeminiUpstreamException("Gemini Embedding trả về vector rỗng.")

        if (values.size != config.embeddingDimension) {
            throw GeminiUpstreamException(
                "Kích thước embedding từ Gemini không khớp cấu hình."
            )
        }

        return values.toFloatArray()
    }

    suspend fun generateGroundedAnswer(
        question: String,
        contextChunks: List<RetrievedChunk>,
        conversationHistory: List<ConversationTurn> = emptyList()
    ): String {
        require(question.isNotBlank()) { "Câu hỏi không được rỗng" }

        if (contextChunks.isEmpty()) {
            return "Không tìm thấy thông tin phù hợp trong tài liệu kho được cấp quyền để trả lời câu hỏi này."
        }

        val contextBlock = buildString {
            contextChunks.forEachIndexed { idx, chunk ->
                appendLine("[Nguồn ${idx + 1} | Tài liệu: ${chunk.fileName} | Trang: ${chunk.pageNumber}]")
                appendLine(chunk.content)
                appendLine()
            }
        }.trim()
        val historyBlock = conversationHistory.takeLast(4).joinToString("\n\n") { turn ->
            "Người dùng: ${turn.question}\nTrợ lý: ${turn.answer}"
        }

        val systemPrompt = """
            Bạn là trợ lý tra cứu tài liệu hệ thống quản lý kho (Smart Inventory System).
            Quy tắc bắt buộc:
            1. Chỉ dùng NGỮ CẢNH để xác nhận sự kiện, số liệu, quy trình và quy định.
            2. LỊCH SỬ HỘI THOẠI chỉ dùng để hiểu đại từ hoặc câu hỏi nối tiếp; không dùng nó làm bằng chứng thay cho tài liệu.
            3. Không tự suy diễn, không thêm kiến thức bên ngoài, không đoán số lượng, mã hàng, quy trình hay quy định.
            4. Nếu ngữ cảnh không trực tiếp hỗ trợ câu trả lời, nói rõ tài liệu hiện có chưa cung cấp đủ thông tin; không cố đoán.
            5. Nếu tài liệu mâu thuẫn, nêu rõ điểm mâu thuẫn thay vì tự chọn một đáp án.
            6. Mọi kết luận thực tế phải có trích dẫn [Nguồn N] khớp với ngữ cảnh; không lặp tên file hoặc số trang vì giao diện hiển thị riêng.
            7. Dùng Markdown dễ đọc: tiêu đề ##/### khi có nhiều mục, danh sách cho các bước và in đậm thuật ngữ quan trọng; không tạo tiêu đề cho câu trả lời ngắn.
            8. Giữ nguyên chính xác số liệu, đơn vị, ký tự đặc biệt và ký hiệu toán học trong tài liệu.
        """.trimIndent()

        val userPrompt = """
            LỊCH SỬ HỘI THOẠI GẦN ĐÂY (nếu có):
            ${historyBlock.ifBlank { "(Không có)" }}

            NGỮ CẢNH:
            $contextBlock

            CÂU HỎI:
            $question
        """.trimIndent()

        val url = "${config.baseUrl}/${config.chatModel}:generateContent?key=${config.apiKey}"
        val response = postForModel<GenerateContentRequest, GenerateContentResponse>(
            url = url,
            request = GenerateContentRequest(
                systemInstruction = GeminiContent(
                    parts = listOf(GeminiPart(text = systemPrompt))
                ),
                contents = listOf(
                    GeminiContent(
                        role = "user",
                        parts = listOf(GeminiPart(text = userPrompt))
                    )
                ),
                generationConfig = GenerationConfig(
                    temperature = 0.2,
                    maxOutputTokens = 1024
                )
            )
        )

        val candidate = response.candidates.firstOrNull()
        val answerText = candidate
            ?.content
            ?.parts
            ?.mapNotNull { it.text?.takeIf(String::isNotBlank) }
            ?.joinToString("\n")
            ?.trim()

        if (answerText.isNullOrEmpty()) {
            throw GeminiUpstreamException(
                "Gemini không trả về nội dung câu trả lời."
            )
        }

        return answerText
    }

    private suspend inline fun <reified Request : Any, reified Response : Any> postForModel(
        url: String,
        request: Request
    ): Response {
        try {
            val response = httpClient.post(url) {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            if (response.status.value !in 200..299) {
                throw GeminiUpstreamException(
                    "Gemini API trả về trạng thái HTTP ${response.status.value}."
                )
            }
            return response.body()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: HttpRequestTimeoutException) {
            throw GeminiTimeoutException(exception)
        } catch (exception: GeminiServiceException) {
            throw exception
        } catch (exception: Exception) {
            throw GeminiUpstreamException(
                "Không thể kết nối hoặc đọc phản hồi từ Gemini.",
                exception
            )
        }
    }

    override fun close() {
        httpClient.close()
    }
}