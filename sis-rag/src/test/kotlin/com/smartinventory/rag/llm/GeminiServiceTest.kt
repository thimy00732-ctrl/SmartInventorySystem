package com.smartinventory.rag.llm

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class GeminiServiceTest {
    @Test
    fun `non-success Gemini response is an upstream failure`() {
        val service = serviceFor(
            status = HttpStatusCode.ServiceUnavailable,
            body = """{"error":{"message":"unavailable"}}"""
        )

        try {
            val exception = assertThrows(GeminiUpstreamException::class.java) {
                runBlocking { service.embedText("câu hỏi", "RETRIEVAL_QUERY") }
            }
            assertEquals(
                "Gemini API trả về trạng thái HTTP 503.",
                exception.message
            )
        } finally {
            service.close()
        }
    }

    @Test
    fun `empty model response is not returned as a successful answer`() {
        val service = serviceFor(
            status = HttpStatusCode.OK,
            body = """{"candidates":[]}"""
        )

        try {
            val exception = assertThrows(GeminiUpstreamException::class.java) {
                runBlocking {
                    service.generateGroundedAnswer(
                        question = "Quy trình nhập hàng?",
                        contextChunks = listOf(
                            RetrievedChunk(
                                chunkId = 1,
                                documentId = 1,
                                fileName = "huong-dan.pdf",
                                pageNumber = 2,
                                content = "Kiểm đếm số lượng hàng."
                            )
                        )
                    )
                }
            }
            assertEquals("Gemini không trả về nội dung câu trả lời.", exception.message)
        } finally {
            service.close()
        }
    }

    @Test
    fun `no evidence returns grounded fallback without calling Gemini`() {
        var requestCount = 0
        val service = serviceFor(
            status = HttpStatusCode.OK,
            body = """{}"""
        ) {
            requestCount++
        }

        try {
            val answer = runBlocking {
                service.generateGroundedAnswer(
                    question = "Chính sách này là gì?",
                    contextChunks = emptyList()
                )
            }

            assertEquals(
                "Không tìm thấy thông tin phù hợp trong tài liệu kho được cấp quyền để trả lời câu hỏi này.",
                answer
            )
            assertEquals(0, requestCount)
        } finally {
            service.close()
        }
    }

    private fun serviceFor(
        status: HttpStatusCode,
        body: String,
        onRequest: () -> Unit = {}
    ): GeminiService {
        val client = HttpClient(MockEngine {
            onRequest()
            respond(
                content = body,
                status = status,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }
        return GeminiService(
            GeminiConfig(
                apiKey = "test-key",
                embeddingModel = "models/test-embedding",
                chatModel = "models/test-chat"
            ),
            client
        )
    }
}
