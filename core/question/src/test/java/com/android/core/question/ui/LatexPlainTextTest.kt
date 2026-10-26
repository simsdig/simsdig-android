package com.android.core.question.ui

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
    fun `a nested fraction keeps its grouping`() {
        assertEquals("(1/x)/√(x²+1)", LatexPlainText.render("\\frac{\\frac{1}{x}}{\\sqrt{x^{2}+1}}"))
    }

    @Test
    fun `powers and indices use unicode scripts`() {
        assertEquals("x²", LatexPlainText.render("x^2"))
        assertEquals("H₂O", LatexPlainText.render("H_2O"))
        assertEquals("10⁻³", LatexPlainText.render("10^{-3}"))
        assertEquals("∫₀¹ x dx", LatexPlainText.render("\\int_0^1 x\\,dx"))
    }

    @Test
    fun `an unmappable exponent stays readable instead of being dropped`() {
        assertEquals("x^(a+b)", LatexPlainText.render("x^{a+b}"))
        assertEquals("e^(iπ) + 1 = 0", LatexPlainText.render("e^{i\\pi} + 1 = 0"))
    }

    @Test
    fun `symbols and roots are transliterated`() {
        assertEquals("√(x+1)", LatexPlainText.render("\\sqrt{x+1}"))
        assertEquals("∛27", LatexPlainText.render("\\sqrt[3]{27}"))
        assertEquals("π × r²", LatexPlainText.render("\\pi \\times r^2"))
        assertEquals("a ≤ b", LatexPlainText.render("a \\leq b"))
        assertEquals("a ≠ b", LatexPlainText.render("a \\not= b"))
    }

    @Test
    fun `function names stay next to their argument`() {
        assertEquals("lim_(x → 0) (sin x)/x", LatexPlainText.render("\\lim_{x \\to 0} \\frac{\\sin x}{x}"))
        assertEquals("sin(x)", LatexPlainText.render("\\sin(x)"))
    }

    @Test
    fun `a degree sign reads as one`() {
        assertEquals("45°", LatexPlainText.render("45^\\circ"))
        assertEquals("f ∘ g", LatexPlainText.render("f \\circ g"))
    }

    @Test
    fun `escaped braces and text blocks keep their content`() {
        assertEquals("{1,2,3}", LatexPlainText.render("\\{1,2,3\\}"))
        assertEquals("ΔH = -286 kJ/mol", LatexPlainText.render("\\Delta H = -286 \\text{ kJ/mol}"))
        assertEquals("(1/2)²", LatexPlainText.render("\\left( \\frac{1}{2} \\right)^2"))
        assertEquals("50%", LatexPlainText.render("50\\%"))
    }

    @Test
    fun `a matrix reads row by row`() {
        assertEquals("[1 2; 3 4]", LatexPlainText.render("\\begin{bmatrix} 1 & 2 \\\\ 3 & 4 \\end{bmatrix}"))
        assertEquals("(a b; c d)", LatexPlainText.render("\\begin{pmatrix} a & b \\\\ c & d \\end{pmatrix}"))
    }

    @Test
    fun `accents mark their letters`() {
        assertEquals("v⃗", LatexPlainText.render("\\vec{v}"))
        assertEquals("A̅B̅", LatexPlainText.render("\\overline{AB}"))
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

    @Test
    fun `malformed or hostile source never throws`() {
        val inputs = listOf(
            "x^", "x_", "x^{", "{", "}", "\\", "\\frac{a}{", "\\sqrt[", "\\sqrt[3", "\\begin{bmatrix} 1 &",
            "\\left(", "\\not", "\\mathbb", "a^{b^{c}}", "x^{}", "$", "$$",
            "{".repeat(5_000), "\\not".repeat(5_000), "\\frac".repeat(5_000) + "12",
        )

        inputs.forEach { latex -> assertTrue(latex.take(20), LatexPlainText.render(latex).isNotBlank()) }
    }
}
