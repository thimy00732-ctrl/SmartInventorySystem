package com.sis.backend.routes

import org.junit.jupiter.api.assertThrows
import kotlin.test.Test
import kotlin.test.assertEquals

class ReportPaginationParameterTest {
    @Test
    fun `uses defaults only when pagination parameters are absent`() {
        assertEquals(1, parsePaginationParameter(null, "page", 1))
        assertEquals(10, parsePaginationParameter(null, "size", 10))
    }

    @Test
    fun `rejects malformed pagination parameters instead of using defaults`() {
        val exception = assertThrows<IllegalArgumentException> {
            parsePaginationParameter("first", "page", 1)
        }

        assertEquals("page phải là số nguyên.", exception.message)
    }
}
