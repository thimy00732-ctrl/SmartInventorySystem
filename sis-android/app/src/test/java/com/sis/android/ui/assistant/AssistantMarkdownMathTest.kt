package com.sis.android.ui.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class AssistantMarkdownMathTest {
    @Test
    fun `normalizes common LaTeX without throwing on brace expressions`() {
        val result = normalizeMathNotation(
            """\frac{3}{4} + \sqrt{x} + x^{2} + a_{1} + \alpha"""
        )

        assertEquals("3⁄4 + √(x) + x² + a₁ + α", result)
    }
}
