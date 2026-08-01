package com.android.feature.cbt.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one guarantee that matters: a formula is legible, and never renders as nothing. */
class LatexPlainTextTest {

    @Test
    fun `fraction becomes a slash form`() {
        assertEquals("1/2", LatexPlainText.render("\\frac{1}{2}"))
        assertEquals("(a+b)/2", LatexPlainText.render("\\frac{a+b}{2}"))
    }

    @Test
    fun `powers and indices use unicode scripts`() {
        assertEquals("x²", LatexPlainText.render("x^2"))
        assertEquals("H₂O", LatexPlainText.render("H_2O"))
    }

    @Test
    fun `an unmappable exponent stays readable instead of being dropped`() {
        assertEquals("x^(a+b)", LatexPlainText.render("x^{a+b}"))
    }

    @Test
    fun `symbols and roots are transliterated`() {
        assertEquals("√(x+1)", LatexPlainText.render("\\sqrt{x+1}"))
        assertEquals("π × r²", LatexPlainText.render("\\pi \\times r^2"))
        assertEquals("a ≤ b", LatexPlainText.render("a \\leq b"))
    }

    @Test
    fun `dollar delimiters are stripped`() {
        assertEquals("E=mc²", LatexPlainText.render("\$\$E=mc^2\$\$"))
    }

    @Test
    fun `unknown source is never rendered blank`() {
        val exotic = "\\begin{matrix}"

        assertTrue(LatexPlainText.render(exotic).isNotBlank())
        assertEquals("", "".let { LatexPlainText.render(it) })
    }
}
