package com.sis.backend.service

import com.sis.backend.dto.LoginRequest
import com.sis.backend.dto.RefreshTokenRequest
import com.sis.backend.entity.RefreshToken
import com.sis.backend.entity.User
import com.sis.backend.exception.ForbiddenException
import com.sis.backend.repository.RefreshTokenRepository
import com.sis.backend.repository.UserRepository
import com.sis.backend.security.JwtService
import com.sis.backend.security.PasswordService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import java.time.LocalDateTime

class AuthServiceInactiveAccountTest {
    private val userRepository = mockk<UserRepository>()
    private val refreshTokenRepository = mockk<RefreshTokenRepository>()
    private val jwtService = mockk<JwtService>()
    private val authService = AuthService(
        userRepository,
        refreshTokenRepository,
        jwtService
    )

    @Test
    fun `inactive account with correct password is rejected before token creation`() {
        val password = "Password123"
        val inactiveUser = User(
            user_id = 7,
            email = "inactive@example.com",
            password_hash = PasswordService.hashPassword(password),
            full_name = "Inactive User",
            role = "ADMIN",
            status = "INACTIVE"
        )
        every { userRepository.findByEmail(inactiveUser.email) } returns inactiveUser

        val exception = assertFailsWith<ForbiddenException> {
            authService.login(LoginRequest(inactiveUser.email, password))
        }

        assertEquals(
            "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên.",
            exception.message
        )
        verify(exactly = 0) { jwtService.generateAccessToken(any(), any(), any()) }
        verify(exactly = 0) { jwtService.generateRefreshToken(any()) }
        verify(exactly = 0) { refreshTokenRepository.save(any()) }
        verify(exactly = 0) { userRepository.updateLastLogin(any()) }
    }

    @Test
    fun `refresh token for inactive account is rejected before new token creation`() {
        val refreshToken = RefreshToken(
            token_id = 11,
            user_id = 7,
            refresh_token = "refresh-token",
            expires_at = LocalDateTime.now().plusDays(1)
        )
        val inactiveUser = User(
            user_id = 7,
            email = "inactive@example.com",
            password_hash = "hash",
            role = "ADMIN",
            status = "INACTIVE"
        )
        every { jwtService.verifyRefreshToken("refresh-token") } returns 7
        every { refreshTokenRepository.findByToken("refresh-token") } returns refreshToken
        every { userRepository.findById(7) } returns inactiveUser

        val exception = assertFailsWith<ForbiddenException> {
            authService.refreshAccessToken(RefreshTokenRequest("refresh-token"))
        }

        assertEquals(
            "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên.",
            exception.message
        )
        verify(exactly = 0) { jwtService.generateAccessToken(any(), any(), any()) }
        verify(exactly = 0) { jwtService.generateRefreshToken(any()) }
        verify(exactly = 0) { refreshTokenRepository.save(any()) }
        verify(exactly = 0) { refreshTokenRepository.revoke(any()) }
    }
}
