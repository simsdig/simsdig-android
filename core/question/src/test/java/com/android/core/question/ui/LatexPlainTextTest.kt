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
    fun `a product under a fraction or root keeps its parentheses`() {
        assertEquals("1/((x+1)(x-1))", LatexPlainText.render("\\frac{1}{(x+1)(x-1)}"))
        assertEquals("1/(2(x+1))", LatexPlainText.render("\\frac{1}{2(x+1)}"))
        assertEquals("√(x(x+1))", LatexPlainText.render("\\sqrt{x(x+1)}"))
        assertEquals("1/(x+1)²", LatexPlainText.render("\\frac{1}{(x+1)^2}"))
        assertEquals("1/(x+1)", LatexPlainText.render("\\frac{1}{(x+1)}"))
        assertEquals("1/(2x)", LatexPlainText.render("\\frac{1}{2x}"))
        assertEquals("a/(bc)", LatexPlainText.render("\\frac{a}{bc}"))
        assertEquals("1/2,5", LatexPlainText.render("\\frac{1}{2,5}"))
    }

    @Test
    fun `a fraction after a number or another fraction is not run together`() {
        assertEquals("2 1/2", LatexPlainText.render("2\\frac{1}{2}"))
        assertEquals("1/2 · 3/4", LatexPlainText.render("\\frac{1}{2}\\frac{3}{4}"))
        assertEquals("1/2 · 3/4", LatexPlainText.render("\\frac{1}{2} \\frac{3}{4}"))
        assertEquals("1/2 + 3/4", LatexPlainText.render("\\frac{1}{2} + \\frac{3}{4}"))
        assertEquals("90°/2", LatexPlainText.render("\\frac{90\\circ}{2}"))
        assertEquals("√2 · 1/2", LatexPlainText.render("\\sqrt{2}\\frac{1}{2}"))
        assertEquals("2 · x/3", LatexPlainText.render("2\\frac{x}{3}"))
        assertEquals("x = 3 1/4", LatexPlainText.render("x = 3\\frac{1}{4}"))
    }

    @Test
    fun `a symbol keeps its space before an operator`() {
        assertEquals("α + β = γ", LatexPlainText.render("\\alpha + \\beta = \\gamma"))
        assertEquals("θ = 30°", LatexPlainText.render("\\theta = 30^\\circ"))
        assertEquals("Δ = b² - 4ac", LatexPlainText.render("\\Delta = b^2 - 4ac"))
        assertEquals("α=β", LatexPlainText.render("\\alpha=\\beta"))
        assertEquals("πr²", LatexPlainText.render("\\pi r^2"))
    }

    @Test
    fun `commonly typed commands read instead of falling back to the source`() {
        assertEquals("x ∈ ℝ", LatexPlainText.render("x \\in \\R"))
        assertEquals("x = 1 (1)", LatexPlainText.render("x = 1 \\tag{1}"))
        assertEquals("H₂O", LatexPlainText.render("{\\rm H_2O}"))
        assertEquals("x", LatexPlainText.render("\\Large x"))
        assertEquals("A →[Δ] B", LatexPlainText.render("A \\xrightarrow{\\Delta} B"))
        assertEquals("A → B", LatexPlainText.render("A \\xrightarrow{} B"))
        assertEquals("a ≡ b (mod 3)", LatexPlainText.render("a \\equiv b \\pmod{3}"))
        assertEquals("30°C", LatexPlainText.render("30\\textdegree C"))
        assertEquals("[0, 1]", LatexPlainText.render("\\lbrack 0, 1 \\rbrack"))
        assertEquals("a b", LatexPlainText.render("a\\space b"))
        assertEquals("x", LatexPlainText.render("x\\vphantom{y}"))
        assertEquals(
            "A⃡B⃡ ∥ C⃡D⃡",
            LatexPlainText.render("\\overleftrightarrow{AB} \\parallel \\overleftrightarrow{CD}"),
        )
        assertEquals("coth x", LatexPlainText.render("\\coth x"))
        assertEquals("ker f", LatexPlainText.render("\\ker f"))
        assertEquals("a → b", LatexPlainText.render("a \\rarr b"))
        assertEquals("A†", LatexPlainText.render("A\\dagger"))
    }

    @Test
    fun `a math letter pasted from Word keeps both of its chars`() {
        assertEquals("\uD835\uDC05\u20D7", LatexPlainText.render("\\vec{\uD835\uDC05}"))
        assertEquals("\uD835\uDC05\u20D7", LatexPlainText.render("\\vec \uD835\uDC05"))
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
    fun `spaces inside an exponent keep it in unicode`() {
        assertEquals("2ⁿ⁻¹", LatexPlainText.render("2^{n - 1}"))
        assertEquals("xⁿ⁺¹", LatexPlainText.render("x^{n + 1}"))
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
        assertEquals("sin(x)", LatexPlainText.render("\\sin\\left(x\\right)"))
        assertEquals("max{a,b}", LatexPlainText.render("\\max\\{a,b\\}"))
        assertEquals("sin θ", LatexPlainText.render("\\sin\\theta"))
        assertEquals("sin π/2", LatexPlainText.render("\\sin\\frac{\\pi}{2}"))
        assertEquals("cos √x", LatexPlainText.render("\\cos \\sqrt{x}"))
        assertEquals("sin x", LatexPlainText.render("\\sin{x}"))
        assertEquals("log x", LatexPlainText.render("\\log{x}"))
    }

    @Test
    fun `the web editor's own macros read`() {
        assertEquals("∫f(x) dx", LatexPlainText.render("\\int f(x)\\differentialD x"))
        assertEquals("∫f(x) dx", LatexPlainText.render("\\int f(x)\\,\\differentialD x"))
        assertEquals("∫₀¹ x dx", LatexPlainText.render("\\int_0^1 x\\differentialD x"))
        assertEquals(
            LatexPlainText.render("\\frac{dy}{dx}"),
            LatexPlainText.render("\\frac{\\differentialD y}{\\differentialD x}"),
        )
        assertEquals("(dx)", LatexPlainText.render("(\\differentialD x)"))
        assertEquals("Dy", LatexPlainText.render("\\capitalDifferentialD y"))
        assertEquals("e²", LatexPlainText.render("\\exponentialE^{2}"))
        assertEquals("e^(iπ) + 1 = 0", LatexPlainText.render("\\exponentialE^{\\imaginaryI\\pi} + 1 = 0"))
        assertEquals("3 + 2j", LatexPlainText.render("3 + 2\\imaginaryJ"))
        assertEquals("p ⇔ q", LatexPlainText.render("p \\lrArr q"))
        assertEquals("p ⇔ q", LatexPlainText.render("p \\Lrarr q"))
        assertEquals("a ↔ b", LatexPlainText.render("a \\lrarr b"))
    }

    /** Valid KaTeX the web shows: once dropped and read through their argument, they must not turn into source. */
    @Test
    fun `KaTeX decorations and wrappers read their argument`() {
        assertEquals("ȂB̑", LatexPlainText.render("\\overparen{AB}"))
        assertEquals("ȂB̑", LatexPlainText.render("\\overgroup{AB}"))
        assertEquals("A̯B̯", LatexPlainText.render("\\underparen{AB}"))
        assertEquals("x̰", LatexPlainText.render("\\utilde{x}"))
        assertEquals("x̌", LatexPlainText.render("\\widecheck{x}"))
        assertEquals("F⃗", LatexPlainText.render("\\Overrightarrow{F}"))
        assertEquals("A⃯B⃯", LatexPlainText.render("\\underrightarrow{AB}"))
        assertEquals("v⃑", LatexPlainText.render("\\overrightharpoon{v}"))
        assertEquals("a + b", LatexPlainText.render("\\overbracket{a + b}"))
        assertEquals("x", LatexPlainText.render("\\sout{x}"))
        assertEquals("x²", LatexPlainText.render("\\ensuremath{x^2}"))
        assertEquals("i = 1", LatexPlainText.render("\\mathclap{i = 1}"))
        assertEquals("ℝ", LatexPlainText.render("\\Bbb{R}"))
        assertEquals("v", LatexPlainText.render("\\bold{v}"))
        assertEquals("(a, b]", LatexPlainText.render("\\lparen a, b \\rbrack"))
        assertEquals("f(x)", LatexPlainText.render("f\\lparen x\\rparen"))
    }

    @Test
    fun `layout commands drop their arguments and an unknown command shows as written`() {
        assertEquals("a < b", LatexPlainText.render("a \\lt b"))
        assertEquals("p ⟹ q", LatexPlainText.render("p \\Longrightarrow q"))
        assertEquals("x", LatexPlainText.render("\\color{red}{x}"))
        assertEquals("x", LatexPlainText.render("\\textcolor{red}{x}"))
        assertEquals("x y", LatexPlainText.render("x\\hspace{1cm}y"))
        assertEquals("x y", LatexPlainText.render("x\\hspace*{1cm}y"))
        assertEquals("a \\foo b", LatexPlainText.render("a \\foo b"))
        assertEquals("a + \\foo{AB}", LatexPlainText.render("a + \\foo{AB}"))
        assertEquals("(\\foo)", LatexPlainText.render("(\\foo)"))
        assertEquals("a \\foo = b", LatexPlainText.render("a \\foo = b"))
        assertEquals("\\foo{}b", LatexPlainText.render("\\foo{}b"))
        assertEquals("\\foo{a}²", LatexPlainText.render("\\foo{a}^2"))
        assertEquals("\\foo+1", LatexPlainText.render("\\foo+1"))
        assertEquals("x", LatexPlainText.render("\\colorbox{yellow}{x}"))
        assertEquals("\\foo", LatexPlainText.render("\\foo"))
    }

    @Test
    fun `less common commands still read`() {
        assertEquals("a ≥ b", LatexPlainText.render("a \\geqslant b"))
        assertEquals("|x|", LatexPlainText.render("\\lvert x \\rvert"))
        assertEquals("C(n, k)", LatexPlainText.render("\\binom{n}{k}"))
        assertEquals("C(n, k)", LatexPlainText.render("{n \\choose k}"))
        assertEquals("a/b", LatexPlainText.render("{a \\over b}"))
        assertEquals("‖v⃗‖", LatexPlainText.render("\\left\\| \\vec{v} \\right\\|"))
        assertEquals("2 × π", LatexPlainText.render("2\\timesπ"))
        assertEquals("αβ", LatexPlainText.render("\\alphaβ"))
        assertEquals("(a+1)/b + c", LatexPlainText.render("{a+1 \\over b} + c"))
    }

    @Test
    fun `layout hints do not split an operator from its limits`() {
        assertEquals("∑_(i=1)ⁿ i", LatexPlainText.render("\\sum\\limits_{i=1}^n i"))
        assertEquals("lim_(x → ∞)", LatexPlainText.render("\\lim\\limits_{x\\to\\infty}"))
        assertEquals("∑_(k=0)ⁿ k", LatexPlainText.render("\\displaystyle\\sum_{k=0}^{n} k"))
    }

    @Test
    fun `a degree sign reads as one`() {
        assertEquals("45°", LatexPlainText.render("45^\\circ"))
        assertEquals("60°", LatexPlainText.render("60\\circ"))
        assertEquals("f ∘ g", LatexPlainText.render("f \\circ g"))
        assertEquals("25°C", LatexPlainText.render("25^{\\circ\\text{C}}"))
        assertEquals("30°", LatexPlainText.render("30\\,^\\circ"))
        assertEquals("T_∘", LatexPlainText.render("T_\\circ"))
    }

    @Test
    fun `a negated relation keeps its spacing`() {
        assertEquals("a ∉ B", LatexPlainText.render("a \\not\\in B"))
        assertEquals("a ⊄ B", LatexPlainText.render("a \\not\\subset B"))
        assertEquals("a ∉ B", LatexPlainText.render("a \\notin B"))
    }

    @Test
    fun `escaped braces and text blocks keep their content`() {
        assertEquals("{1,2,3}", LatexPlainText.render("\\{1,2,3\\}"))
        assertEquals("ΔH = -286 kJ/mol", LatexPlainText.render("\\Delta H = -286 \\text{ kJ/mol}"))
        assertEquals("(1/2)²", LatexPlainText.render("\\left( \\frac{1}{2} \\right)^2"))
        assertEquals("50%", LatexPlainText.render("50\\%"))
    }

    @Test
    fun `every bracket hugs its content`() {
        assertEquals("[a, b]", LatexPlainText.render("\\left[ a, b \\right]"))
        assertEquals("{x}", LatexPlainText.render("\\left\\{ x \\right\\}"))
        assertEquals("|x|", LatexPlainText.render("\\left| x \\right|"))
        assertEquals("|a| + |b|", LatexPlainText.render("| a | + | b |"))
    }

    @Test
    fun `a single bar is a separator, not half of an absolute value`() {
        assertEquals("{x | x > 0}", LatexPlainText.render("\\{x | x > 0\\}"))
        assertEquals("P(A | B)", LatexPlainText.render("P(A | B)"))
        assertEquals("(|x| + 1)", LatexPlainText.render("( | x | + 1 )"))
        assertEquals("P(|X| > 1 | Y)", LatexPlainText.render("P(|X| > 1 | Y)"))
        assertEquals("||x| - 1|", LatexPlainText.render("| |x| - 1 |"))
        assertEquals("{x | x ∈ ℕ, x | 12}", LatexPlainText.render("\\{x | x \\in \\mathbb{N}, x | 12\\}"))
        assertEquals("a | b dan b | c", LatexPlainText.render("a | b \\text{ dan } b | c"))
    }

    @Test
    fun `a matrix reads row by row`() {
        assertEquals("[1 2; 3 4]", LatexPlainText.render("\\begin{bmatrix} 1 & 2 \\\\ 3 & 4 \\end{bmatrix}"))
        assertEquals("(a b; c d)", LatexPlainText.render("\\begin{pmatrix} a & b \\\\ c & d \\end{pmatrix}"))
        assertEquals("|1 2; 3 4|", LatexPlainText.render("\\begin{vmatrix} 1 & 2 \\\\ 3 & 4 \\end{vmatrix}"))
    }

    @Test
    fun `a nested environment stays inside its cell`() {
        assertEquals(
            "((1 2) 3)",
            LatexPlainText.render("\\begin{pmatrix} \\begin{pmatrix} 1 & 2 \\end{pmatrix} & 3 \\end{pmatrix}"),
        )
        assertEquals(
            "(a {1; 2}; c d)",
            LatexPlainText.render("\\begin{pmatrix} a & \\begin{cases} 1 \\\\ 2 \\end{cases} \\\\ c & d \\end{pmatrix}"),
        )
    }

    @Test
    fun `an escaped ampersand is text and row spacing is dropped`() {
        assertEquals(
            "{1, jika x & y}",
            LatexPlainText.render("\\begin{cases} 1 & \\text{jika } x \\& y \\end{cases}"),
        )
        assertEquals("a = b; c = d", LatexPlainText.render("\\begin{align} a &= b \\\\[2pt] c &= d \\end{align}"))
    }

    @Test
    fun `a comma typed before the condition is not doubled`() {
        assertEquals(
            "f(x)={x², x ≥ 0; -x, x < 0}",
            LatexPlainText.render("f(x)=\\begin{cases} x^2, & x \\geq 0 \\\\ -x, & x < 0 \\end{cases}"),
        )
    }

    @Test
    fun `a row that opens with a bracket keeps it`() {
        assertEquals(
            "{1; [0,1) lainnya}",
            LatexPlainText.render("\\begin{cases} 1 \\\\ [0,1) \\text{ lainnya} \\end{cases}"),
        )
        assertEquals("[1; [a, b]]", LatexPlainText.render("\\begin{bmatrix} 1 \\\\ [a, b] \\end{bmatrix}"))
    }

    @Test
    fun `environment arguments are layout, not content`() {
        assertEquals("1 2", LatexPlainText.render("\\begin{array}[t]{cc} 1 & 2 \\end{array}"))
        assertEquals("a = b", LatexPlainText.render("\\begin{alignat}{2} a &= b \\end{alignat}"))
        assertEquals("1 2", LatexPlainText.render("\\begin{array}{@{}cc@{}} 1 & 2 \\end{array}"))
    }

    @Test
    fun `an environment left open ends with its group`() {
        assertEquals("a/2", LatexPlainText.render("\\frac{\\begin{matrix} a }{2}"))
    }

    @Test
    fun `accents mark every letter they cover`() {
        assertEquals("v⃗", LatexPlainText.render("\\vec{v}"))
        assertEquals("A⃗B⃗", LatexPlainText.render("\\vec{AB}"))
        assertEquals("A⃗B⃗", LatexPlainText.render("\\overrightarrow{AB}"))
        assertEquals("A̅B̅", LatexPlainText.render("\\overline{AB}"))
    }

    @Test
    fun `math delimiters are stripped`() {
        assertEquals("E=mc²", LatexPlainText.render("\$\$E=mc^2\$\$"))
        assertEquals("x²", LatexPlainText.render("\\(x^2\\)"))
        assertEquals("a+b", LatexPlainText.render("\\[a+b\\]"))
        assertEquals("a + b", LatexPlainText.render("\\(a\\) + \\(b\\)"))
        assertEquals("a + b", LatexPlainText.render("\$a\$ + \$b\$"))
        assertEquals("$5", LatexPlainText.render("\\$5"))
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
            "\\over", "{\\choose}", "a \\\\ [", "\\begin{array}[", "\\begin{cases} a }", "| | |",
            "{".repeat(5_000), "\\not".repeat(5_000), "\\frac".repeat(5_000) + "12",
        )

        inputs.forEach { latex -> assertTrue(latex.take(20), LatexPlainText.render(latex).isNotBlank()) }
    }

    /**
     * At 100k a linear parse takes well under a second even cold, and a rescan at every `\sqrt[` takes
     * over a minute, so a busy build machine cannot trip the limit and a regression cannot pass it.
     */
    @Test(timeout = 20_000)
    fun `unclosed brackets do not rescan the whole formula`() {
        val inputs = listOf(
            "\\sqrt[".repeat(100_000) + "x",
            "[".repeat(100_000) + "]",
            "\\begin{matrix} a \\\\ [".repeat(25_000),
            "\\begin{".repeat(100_000),
            "\\\\[".repeat(100_000) + "]".repeat(100_000),
        )

        inputs.forEach { latex -> assertTrue(LatexPlainText.render(latex).isNotBlank()) }
    }
}
