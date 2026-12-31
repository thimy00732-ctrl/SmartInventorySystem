package com.sis.backend.routes

import com.sis.backend.exception.ForbiddenException
import com.sis.backend.service.AuthService
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuthRoutesInactiveAccountTest {
    @Test
    fun `login inactive account returns 403 with locked account message`() = testApplication {
        val authService = mockk<AuthService>()
        every { authService.login(any()) } throws ForbiddenException(
            "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên."
        )

        application {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            routing {
                authRoutes(
                    dataSource = mockk(relaxed = true),
                    authServiceOverride = authService
                )
            }
        }

        val response = client.post("/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(
                """{"email":"inactive@example.com","password":"Password123"}"""
            )
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertTrue(
            response.bodyAsText().contains(
                "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên."
            )
        )
    }
}
