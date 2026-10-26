package com.android.core.question.ui

/**
 * Reads a formula's LaTeX as one line of plain Unicode text. Never throws: what it cannot read comes
 * back as the source. Parsed by hand, not with regexes: Android compiles a pattern with ICU, which
 * rejects some the JVM accepts, so a unit test cannot catch one that crashes on a phone (SG-325).
 */
object LatexPlainText {

    fun render(latex: String): String {
        val source = latex.trim().removeSurrounding("$$").trim().removeSurrounding("$").trim()
        if (source.isEmpty()) return latex.trim()

        val text = try {
            Parser(source).parseAll()
        } catch (_: RuntimeException) {
            return source
        }
        return tidy(text).ifEmpty { source }
    }

    private fun tidy(text: String): String {
        val out = StringBuilder()
        for (char in text) {
            if (char.isWhitespace()) {
                if (out.isNotEmpty() && out.last() != ' ' && out.last() != '(') out.append(' ')
            } else {
                if ((char == ')' || char == ']') && out.lastOrNull() == ' ') out.setLength(out.length - 1)
                out.append(char)
            }
        }
        return out.toString().trim()
    }

    private class Parser(private val src: String, private var depth: Int = 0) {
        private var pos = 0

        fun parseAll(): String = parseGroup(closedByBrace = false)

        private fun parseGroup(closedByBrace: Boolean): String {
            if (++depth > MAX_DEPTH) error("Formula nested too deep")
            val out = StringBuilder()
            while (pos < src.length) {
                when (val char = src[pos]) {
                    '}' -> {
                        pos++
                        if (closedByBrace) break
                    }
                    '{' -> {
                        pos++
                        out.append(parseGroup(closedByBrace = true))
                    }
                    '\\' -> out.append(command())
                    '^' -> {
                        pos++
                        out.append(script(readArgument(), superscript = true))
                    }
                    '_' -> {
                        pos++
                        out.append(script(readArgument(), superscript = false))
                    }
                    '~', '&' -> {
                        pos++
                        out.append(' ')
                    }
                    else -> {
                        pos++
                        out.append(char)
                    }
                }
            }
            depth--
            return out.toString()
        }

        private fun command(): String {
            if (++depth > MAX_DEPTH) error("Formula nested too deep")
            try {
                return readCommand()
            } finally {
                depth--
            }
        }

        private fun readCommand(): String {
            pos++
            if (pos >= src.length) return ""
            val first = src[pos]
            if (!first.isLetter()) {
                pos++
                return when (first) {
                    '\\', ',', ';', ':', '>', ' ' -> " "
                    '!' -> ""
                    else -> first.toString()
                }
            }

            val start = pos
            while (pos < src.length && src[pos].isLetter()) pos++
            val name = src.substring(start, pos)
            skipSpaces()

            return when (name) {
                "frac", "dfrac", "tfrac", "cfrac" -> {
                    val numerator = readArgument()
                    val denominator = readArgument()
                    "${wrap(numerator)}/${wrap(denominator)}"
                }
                "sqrt" -> {
                    val index = readOptional()
                    root(index) + wrap(readArgument())
                }
                "left", "right" -> {
                    if (pos < src.length && src[pos] == '.') pos++
                    ""
                }
                "begin" -> environment()
                "end" -> {
                    readArgument()
                    ""
                }
                "not" -> negate(readArgument())
                "mathbb" -> readArgument().map { BLACKBOARD[it] ?: it }.joinToString("")
                in ACCENTS_AFTER -> readArgument() + ACCENTS_AFTER.getValue(name)
                in ACCENTS_EACH -> readArgument().map { "$it${ACCENTS_EACH.getValue(name)}" }.joinToString("")
                in FUNCTIONS -> if (pos < src.length && (src[pos].isLetterOrDigit() || src[pos] == '\\')) "$name " else name
                in OPERATORS -> " ${OPERATORS.getValue(name)} "
                in SYMBOLS -> SYMBOLS.getValue(name)
                in SPACES -> " "
                else -> if (pos < src.length && src[pos] == '{') readArgument() else ""
            }
        }

        /** Matrix-like environments, one line: cells by a space, rows by "; ". */
        private fun environment(): String {
            val name = readRaw()
            if (name == "array") readRaw()
            val end = "\\end{$name}"
            val endAt = src.indexOf(end, pos).let { if (it < 0) src.length else it }
            val body = src.substring(pos, endAt)
            pos = (endAt + end.length).coerceAtMost(src.length)

            val cellSeparator = when (name) {
                "cases" -> ", "
                "align", "align*", "aligned", "gather", "gathered", "split", "eqnarray" -> ""
                else -> " "
            }
            val rows = body.split("\\\\")
                .map { row -> row.split('&').joinToString(cellSeparator) { Parser(it, depth).parseAll().trim() } }
                .filter { it.isNotBlank() }
                .joinToString("; ")
            val (open, close) = DELIMITERS[name] ?: ("" to "")
            return "$open$rows$close"
        }

        private fun readArgument(): String {
            skipSpaces()
            if (pos >= src.length) return ""
            return when (src[pos]) {
                '{' -> {
                    pos++
                    parseGroup(closedByBrace = true)
                }
                '\\' -> command()
                '}' -> ""
                else -> src[pos++].toString()
            }
        }

        private fun readRaw(): String {
            skipSpaces()
            if (pos >= src.length || src[pos] != '{') return ""
            val close = src.indexOf('}', pos).let { if (it < 0) src.length else it }
            val raw = src.substring(pos + 1, close)
            pos = (close + 1).coerceAtMost(src.length)
            return raw.trim()
        }

        private fun readOptional(): String? {
            skipSpaces()
            if (pos >= src.length || src[pos] != '[') return null
            var nesting = 0
            val start = pos + 1
            while (pos < src.length) {
                when (src[pos]) {
                    '[' -> nesting++
                    ']' -> if (--nesting == 0) break
                }
                pos++
            }
            val inside = src.substring(start, pos.coerceAtMost(src.length))
            pos = (pos + 1).coerceAtMost(src.length)
            return Parser(inside, depth).parseAll().trim()
        }

        private fun skipSpaces() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }

    private fun script(body: String, superscript: Boolean): String {
        val text = body.trim()
        if (text.isEmpty()) return ""
        if (superscript && (text == "∘" || text == "°")) return "°"
        if (superscript && text.all { it == '′' }) return text

        val (source, target) = if (superscript) SUPERSCRIPT else SUBSCRIPT
        val mapped = text.map { char -> source.indexOf(char).takeIf { it >= 0 }?.let { target[it] } }
        if (mapped.all { it != null }) return mapped.joinToString("")

        val marker = if (superscript) '^' else '_'
        return if (text.length == 1) "$marker$text" else "$marker($text)"
    }

    private fun root(index: String?): String = when (val degree = index?.trim().orEmpty()) {
        "", "2" -> "√"
        "3" -> "∛"
        "4" -> "∜"
        else -> script(degree, superscript = true).takeIf { !it.startsWith('^') }?.let { "$it√" } ?: "($degree)√"
    }

    private fun negate(symbol: String): String = when (symbol.trim()) {
        "=" -> "≠"
        "∈" -> "∉"
        "⊂" -> "⊄"
        "⊆" -> "⊈"
        "≡" -> "≢"
        else -> "${symbol.trim()}̸"
    }

    /** Parentheses only when the part has an operator outside its own brackets: (a+b)/c, but x²/2. */
    private fun wrap(part: String): String {
        val text = part.trim()
        if (text.length <= 1) return text
        var nesting = 0
        for (char in text) {
            when {
                char == '(' || char == '[' -> nesting++
                char == ')' || char == ']' -> nesting--
                nesting == 0 && !isAtomic(char) -> return "($text)"
            }
        }
        return text
    }

    private fun isAtomic(char: Char): Boolean =
        char.isLetterOrDigit() || char in ATOMIC_MARKS || char in SUPERSCRIPT.second || char in SUBSCRIPT.second ||
            Character.getType(char) == Character.NON_SPACING_MARK.toInt()

    private const val MAX_DEPTH = 64

    private const val ATOMIC_MARKS = ".,°′√∛∜!"

    private val SUPERSCRIPT = "0123456789+-=()ni" to "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁼⁽⁾ⁿⁱ"
    private val SUBSCRIPT = "0123456789+-=()" to "₀₁₂₃₄₅₆₇₈₉₊₋₌₍₎"

    private val SYMBOLS = mapOf(
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "epsilon" to "ε",
        "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η", "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι",
        "kappa" to "κ", "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
        "pi" to "π", "rho" to "ρ", "sigma" to "σ", "tau" to "τ", "upsilon" to "υ",
        "phi" to "φ", "varphi" to "φ", "chi" to "χ", "psi" to "ψ", "omega" to "ω",
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ", "Xi" to "Ξ",
        "Pi" to "Π", "Sigma" to "Σ", "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
        "infty" to "∞", "sum" to "∑", "prod" to "∏", "int" to "∫", "iint" to "∬", "oint" to "∮",
        "partial" to "∂", "nabla" to "∇", "forall" to "∀", "exists" to "∃", "neg" to "¬",
        "angle" to "∠", "triangle" to "△", "degree" to "°", "prime" to "′",
        "emptyset" to "∅", "varnothing" to "∅", "hbar" to "ℏ", "ell" to "ℓ",
        "ldots" to "…", "dots" to "…", "cdots" to "⋯", "vdots" to "⋮", "ddots" to "⋱",
        "langle" to "⟨", "rangle" to "⟩", "lfloor" to "⌊", "rfloor" to "⌋", "lceil" to "⌈", "rceil" to "⌉",
        "lbrace" to "{", "rbrace" to "}", "vert" to "|", "Vert" to "‖", "backslash" to "\\",
    )

    private val OPERATORS = mapOf(
        "times" to "×", "div" to "÷", "pm" to "±", "mp" to "∓", "cdot" to "·", "ast" to "∗", "circ" to "∘",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥", "neq" to "≠", "ne" to "≠",
        "approx" to "≈", "equiv" to "≡", "sim" to "∼", "simeq" to "≃", "cong" to "≅", "propto" to "∝",
        "ll" to "≪", "gg" to "≫", "perp" to "⊥", "parallel" to "∥", "mid" to "∣",
        "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "gets" to "←", "leftrightarrow" to "↔",
        "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔", "implies" to "⟹", "iff" to "⟺",
        "in" to "∈", "notin" to "∉", "ni" to "∋", "subset" to "⊂", "subseteq" to "⊆", "supset" to "⊃",
        "supseteq" to "⊇", "cup" to "∪", "cap" to "∩", "setminus" to "∖",
        "land" to "∧", "wedge" to "∧", "lor" to "∨", "vee" to "∨", "oplus" to "⊕", "otimes" to "⊗",
        "mod" to "mod", "bmod" to "mod",
    )

    private val FUNCTIONS = setOf(
        "sin", "cos", "tan", "cot", "sec", "csc", "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
        "log", "ln", "lg", "exp", "lim", "max", "min", "sup", "inf", "det", "gcd", "deg", "dim", "arg",
    )

    private val SPACES = setOf("quad", "qquad", "displaystyle", "textstyle", "limits", "nolimits",
        "big", "Big", "bigg", "Bigg", "bigl", "bigr", "Bigl", "Bigr")

    private val ACCENTS_AFTER = mapOf(
        "vec" to "⃗", "overrightarrow" to "⃗", "hat" to "̂", "widehat" to "̂",
        "tilde" to "̃", "widetilde" to "̃", "dot" to "̇", "ddot" to "̈",
    )

    private val ACCENTS_EACH = mapOf("overline" to "̅", "bar" to "̅", "underline" to "̲")

    private val BLACKBOARD = mapOf('R' to 'ℝ', 'N' to 'ℕ', 'Z' to 'ℤ', 'Q' to 'ℚ', 'C' to 'ℂ', 'P' to 'ℙ')

    private val DELIMITERS = mapOf(
        "pmatrix" to ("(" to ")"), "bmatrix" to ("[" to "]"), "Bmatrix" to ("{" to "}"),
        "vmatrix" to ("|" to "|"), "Vmatrix" to ("‖" to "‖"), "cases" to ("{ " to ""),
    )
}
