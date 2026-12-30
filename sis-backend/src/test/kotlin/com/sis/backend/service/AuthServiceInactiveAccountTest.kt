package com.sis.backend.service

import com.sis.backend.dto.LoginRequest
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
}
