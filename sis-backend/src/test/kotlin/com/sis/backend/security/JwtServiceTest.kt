package com.sis.backend.security

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class JwtServiceTest {
    @Test
    fun `creates token with active admin claims`() {
        val token = JwtService.createAccessToken(1, "ADMIN", "ACTIVE")
        val decoded = JwtService.verifier().verify(token)

        assertEquals("1", decoded.subject)
        assertEquals("ADMIN", JwtService.role(decoded))
        assertEquals("ACTIVE", JwtService.status(decoded))
        assertNotNull(decoded.expiresAt)
    }
}
