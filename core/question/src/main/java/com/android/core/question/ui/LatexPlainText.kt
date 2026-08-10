package com.android.core.question.ui

/**
 * A best-effort reading of LaTeX source for a client with no KaTeX pass.
 *
 * The web app renders `data-latex` through KaTeX; there is no equivalent on Android without pulling
 * in a WebView or a math-typesetting dependency, so the common constructs a school exam actually
 * uses (fractions, powers, roots, greek letters, comparison operators) are rewritten into Unicode
 * and anything unrecognized is shown as its raw source. A formula is therefore always legible and
 * **never blank**, which is the property the student depends on.
 *
 * Public because the same `data-latex` spans reach any surface that renders authored HTML — LMS
 * material bodies are written in the same editor as exam questions — and each of those surfaces
 * styles its own formula chip while sharing this reading of the source.
 */
object LatexPlainText {

    private val SYMBOLS = mapOf(
        "\\alpha" to "α", "\\beta" to "β", "\\gamma" to "γ", "\\delta" to "δ", "\\epsilon" to "ε",
        "\\varepsilon" to "ε", "\\zeta" to "ζ", "\\eta" to "η", "\\theta" to "θ", "\\iota" to "ι",
        "\\kappa" to "κ", "\\lambda" to "λ", "\\mu" to "μ", "\\nu" to "ν", "\\xi" to "ξ",
        "\\pi" to "π", "\\rho" to "ρ", "\\sigma" to "σ", "\\tau" to "τ", "\\upsilon" to "υ",
        "\\phi" to "φ", "\\varphi" to "φ", "\\chi" to "χ", "\\psi" to "ψ", "\\omega" to "ω",
        "\\Gamma" to "Γ", "\\Delta" to "Δ", "\\Theta" to "Θ", "\\Lambda" to "Λ", "\\Xi" to "Ξ",
        "\\Pi" to "Π", "\\Sigma" to "Σ", "\\Phi" to "Φ", "\\Psi" to "Ψ", "\\Omega" to "Ω",
        // Longer commands come first: replacement is plain substring work, so `\cdots` must be
        // consumed before `\cdot` could eat its prefix.
        "\\times" to "×", "\\div" to "÷", "\\pm" to "±", "\\mp" to "∓",
        "\\cdots" to "⋯", "\\cdot" to "·",
        "\\leq" to "≤", "\\le" to "≤", "\\geq" to "≥", "\\ge" to "≥", "\\neq" to "≠",
        "\\approx" to "≈", "\\equiv" to "≡", "\\propto" to "∝", "\\infty" to "∞",
        "\\rightarrow" to "→", "\\to" to "→", "\\leftarrow" to "←", "\\Rightarrow" to "⇒",
        "\\sum" to "∑", "\\prod" to "∏", "\\int" to "∫", "\\partial" to "∂", "\\nabla" to "∇",
        "\\in" to "∈", "\\notin" to "∉", "\\subset" to "⊂", "\\cup" to "∪", "\\cap" to "∩",
        "\\forall" to "∀", "\\exists" to "∃", "\\angle" to "∠", "\\degree" to "°", "\\circ" to "°",
        "\\ldots" to "…", "\\dots" to "…", "\\%" to "%", "\\$" to "$",
    )

    private const val SUPERSCRIPT_SOURCE = "0123456789+-=()n i"
    private const val SUPERSCRIPT_TARGET = "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁼⁽⁾ⁿ ⁱ"
    private const val SUBSCRIPT_SOURCE = "0123456789+-=()"
    private const val SUBSCRIPT_TARGET = "₀₁₂₃₄₅₆₇₈₉₊₋₌₍₎"

    /** [latex] rewritten for display. Falls back to the trimmed source when nothing is recognized. */
    fun render(latex: String): String {
        var value = latex.trim().removeSurrounding("$$").trim().removeSurrounding("$").trim()
        if (value.isEmpty()) return latex.trim()

        value = value
            .replace(Regex("""\\(left|right)\s*"""), "")
            .replace(Regex("""\\(text|mathrm|mathbf|mathit|operatorname)\s*\{([^{}]*)}"""), "$2")
            .replace(Regex("""\\[,;:!>]"""), " ")
            .replace("\\\\", " ")

        repeat(3) { value = expandFractionsAndRoots(value) }
        SYMBOLS.forEach { (command, symbol) -> value = value.replace(command, symbol) }
        value = script(value, '^', SUPERSCRIPT_SOURCE, SUPERSCRIPT_TARGET)
        value = script(value, '_', SUBSCRIPT_SOURCE, SUBSCRIPT_TARGET)

        value = value
            .replace(Regex("""\\[a-zA-Z]+"""), "") // any command left over has no Unicode reading
            .replace("{", "")
            .replace("}", "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        return value.ifEmpty { latex.trim() }
    }

    /** One pass of `\frac{a}{b}` → `(a)/(b)` and `\sqrt{x}` → `√(x)`, innermost braces first. */
    private fun expandFractionsAndRoots(value: String): String = value
        .replace(Regex("""\\frac\s*\{([^{}]*)}\s*\{([^{}]*)}""")) { match ->
            "${wrap(match.groupValues[1])}/${wrap(match.groupValues[2])}"
        }
        .replace(Regex("""\\sqrt\s*\[([^\[\]]*)]\s*\{([^{}]*)}""")) { match ->
            "${match.groupValues[1]}√${wrap(match.groupValues[2])}"
        }
        .replace(Regex("""\\sqrt\s*\{([^{}]*)}""")) { match -> "√${wrap(match.groupValues[1])}" }

    /** Parenthesizes a fraction/root part unless it is a single token that reads fine bare. */
    private fun wrap(part: String): String {
        val trimmed = part.trim()
        return if (trimmed.length <= 1 || trimmed.all { it.isLetterOrDigit() }) trimmed else "($trimmed)"
    }

    /**
     * Rewrites `^{…}` / `^x` (or the `_` equivalent) into Unicode scripts. A group whose characters
     * are not all mappable keeps the marker and is parenthesized, so `x^{a+b}` stays readable.
     */
    private fun script(value: String, marker: Char, source: String, target: String): String {
        val pattern = Regex("""\Q$marker\E\s*(\{([^{}]*)}|[^\s{}])""")
        return pattern.replace(value) { match ->
            val body = match.groupValues[2].ifEmpty { match.groupValues[1] }
            val mapped = body.map { char ->
                val index = source.indexOf(char)
                if (index >= 0) target[index] else return@replace "$marker(${body})"
            }
            mapped.joinToString("")
        }
    }
}
