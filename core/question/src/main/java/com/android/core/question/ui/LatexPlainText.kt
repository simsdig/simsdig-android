package com.android.core.question.ui

/**
 * Reads a formula's LaTeX as one line of plain Unicode text. Never throws: what it cannot read comes
 * back as the source. Parsed by hand, not with regexes: Android compiles a pattern with ICU, which
 * rejects some the JVM accepts, so a unit test cannot catch one that crashes on a phone (SG-325).
 */
object LatexPlainText {

    fun render(latex: String): String {
        val source = latex.trim()
        if (source.isEmpty()) return source

        val text = try {
            Parser(source).parseAll()
        } catch (_: RuntimeException) {
            return source
        }
        return tidy(text).ifEmpty { source }
    }

    /** `\circ` after a number is a degree sign, anywhere else composition: only the text around it can tell. */
    private fun tidy(text: String): String {
        val bars = barRoles(text, '|') + barRoles(text, '‖')
        val out = StringBuilder()
        var afterOpeningBar = false
        fun dropTrailingSpace() {
            if (out.lastOrNull() == ' ') out.setLength(out.length - 1)
        }
        text.forEachIndexed { index, char ->
            when {
                char.isWhitespace() -> {
                    val last = out.lastOrNull()
                    if (last != null && last != ' ' && last !in OPENERS && !afterOpeningBar) out.append(' ')
                }
                char == CIRC -> {
                    dropTrailingSpace()
                    if (out.lastOrNull()?.isDigit() == true) {
                        out.append('°')
                    } else {
                        if (out.isNotEmpty()) out.append(' ')
                        out.append("∘ ")
                    }
                    afterOpeningBar = false
                }
                else -> {
                    val bar = bars[index]
                    if (char in CLOSERS || bar == Bar.CLOSE) dropTrailingSpace()
                    out.append(char)
                    afterOpeningBar = bar == Bar.OPEN
                }
            }
        }
        return out.toString().trim()
    }

    private enum class Bar { OPEN, CLOSE, SEPARATOR }

    /**
     * Bars pair up within one bracket level, `|a| + |b|`. An odd count holds a separator, the bar that stands
     * apart: `{x | x > 0}`, `P(|X| > 1 | Y)`.
     */
    private fun barRoles(text: String, bar: Char): Map<Int, Bar> {
        val roles = HashMap<Int, Bar>()
        fun standsApart(at: Int): Boolean {
            val before = text.getOrNull(at - 1)
            val after = text.getOrNull(at + 1)
            return (before == null || before.isWhitespace() || before in OPENERS) &&
                (after == null || after.isWhitespace() || after in CLOSERS)
        }
        fun settle(bars: List<Int>) {
            val paired = if (bars.size % 2 == 0) bars else bars.filterNot(::standsApart)
            bars.forEach { roles[it] = Bar.SEPARATOR }
            if (paired.size % 2 == 1) return
            paired.forEachIndexed { i, at -> roles[at] = if (i % 2 == 0) Bar.OPEN else Bar.CLOSE }
        }
        val levels = mutableListOf(mutableListOf<Int>())
        text.forEachIndexed { index, char ->
            when {
                char in OPENERS -> levels += mutableListOf<Int>()
                char in CLOSERS && levels.size > 1 -> settle(levels.removeAt(levels.lastIndex))
                char == bar -> levels.last() += index
            }
        }
        levels.forEach(::settle)
        return roles
    }

    private class Parser(private val src: String, private var depth: Int = 0) {
        private var pos = 0

        /** Each bracket's partner, found once: rescanning at every `\sqrt[` would cost quadratic time. */
        private val partners = pairUp(src)

        fun parseAll(): String = parseGroup(closedByBrace = false)

        /** In a cell, stops before the `&`, `\\` or `\end` that belongs to the enclosing environment. */
        private fun parseGroup(closedByBrace: Boolean, inCell: Boolean = false): String =
            nested { infix(readGroup(closedByBrace, inCell)) }

        /** A cell also ends at a `}`: it closes the group around an environment left without its `\end`. */
        private fun readGroup(closedByBrace: Boolean, inCell: Boolean): String {
            val out = StringBuilder()
            while (pos < src.length) {
                if (inCell && (src[pos] in "&}" || src.startsWith("\\\\", pos) || src.startsWith("\\end", pos))) break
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
                    '$' -> pos++
                    else -> {
                        pos++
                        out.append(char)
                    }
                }
            }
            return out.toString()
        }

        private fun command(): String = nested { readCommand() }

        /** Every recursive path goes through here: a StackOverflowError is not caught by [render]. */
        private inline fun <T> nested(read: () -> T): T {
            if (++depth > MAX_DEPTH) error("Formula nested too deep")
            try {
                return read()
            } finally {
                depth--
            }
        }

        private fun readCommand(): String {
            pos++
            if (pos >= src.length) return ""
            val first = src[pos]
            if (!isCommandLetter(first)) {
                pos++
                return when (first) {
                    '\\' -> {
                        skipRowSpacing()
                        " "
                    }
                    ',', ';', ':', '>', ' ' -> " "
                    '!', '(', ')', '[', ']' -> ""
                    '|' -> "‖"
                    else -> first.toString()
                }
            }

            val start = pos
            while (pos < src.length && isCommandLetter(src[pos])) pos++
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
                "binom", "dbinom", "tbinom" -> {
                    val n = readArgument()
                    binomial(n, readArgument())
                }
                "over" -> OVER.toString()
                "choose" -> CHOOSE.toString()
                "circ" -> CIRC.toString()
                "not" -> negate(readArgument())
                "mathbb" -> readArgument().map { BLACKBOARD[it] ?: it }.joinToString("")
                in ACCENTS -> readArgument().map { if (it.isWhitespace()) "$it" else "$it${ACCENTS.getValue(name)}" }
                    .joinToString("")
                in FUNCTIONS -> if (startsWord()) "$name " else name
                in OPERATORS -> " ${OPERATORS.getValue(name)} "
                in SYMBOLS -> SYMBOLS.getValue(name)
                in SPACES -> " "
                in INVISIBLE -> ""
                else -> if (pos < src.length && src[pos] == '{') readArgument() else ""
            }
        }

        /** Whether a function name needs a space before what follows: `sin x`, `sin θ`, `sin π/2`, but `sin(x)`. */
        private fun startsWord(): Boolean {
            if (pos >= src.length) return false
            if (src[pos].isLetterOrDigit()) return true
            if (src[pos] != '\\') return false
            var end = pos + 1
            while (end < src.length && isCommandLetter(src[end])) end++
            val next = src.substring(pos + 1, end)
            return next.isNotEmpty() && next != "left" && next != "right" && next !in INVISIBLE
        }

        /** Matrix-like environments, one line: cells by a space, rows by "; ". */
        private fun environment(): String {
            val name = readRaw()
            if (name in ARGUMENT_ENVIRONMENTS) {
                readOptional()
                readRaw()
            }

            val rows = mutableListOf<List<String>>()
            var cells = mutableListOf<String>()
            while (true) {
                cells += parseGroup(closedByBrace = false, inCell = true).trim()
                when {
                    pos >= src.length -> break
                    src[pos] == '&' -> pos++
                    src.startsWith("\\\\", pos) -> {
                        pos += 2
                        skipRowSpacing()
                        rows += cells
                        cells = mutableListOf()
                    }
                    src.startsWith("\\end", pos) -> {
                        pos += "\\end".length
                        readRaw()
                        break
                    }
                    else -> break
                }
            }
            rows += cells

            val cellSeparator = if (name == "cases") ", " else " "
            val text = rows
                .map { row -> row.filter { it.isNotEmpty() }.joinToString(cellSeparator) }
                .filter { it.isNotBlank() }
                .joinToString("; ")
            val (open, close) = DELIMITERS[name] ?: ("" to "")
            return "$open$text$close"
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
            val close = partners[pos].let { if (it < 0) src.length else it }
            val raw = src.substring(pos + 1, close)
            pos = (close + 1).coerceAtMost(src.length)
            return raw.trim()
        }

        private fun readOptional(): String? {
            skipSpaces()
            if (pos >= src.length || src[pos] != '[') return null
            val end = partners[pos]
            // An unclosed bracket is text, not the rest of the formula.
            if (end < 0) return null
            val inside = src.substring(pos + 1, end)
            pos = end + 1
            return Parser(inside, depth).parseAll().trim()
        }

        /** `\\[2pt]` only spaces the rows; a row that opens with a bracket, `\\ [0, 1)`, is content. */
        private fun skipRowSpacing() {
            var start = pos
            while (start < src.length && src[start].isWhitespace()) start++
            if (start >= src.length || src[start] != '[') return
            val close = partners[start]
            if (close < 0 || !isLength(src.substring(start + 1, close))) return
            pos = close + 1
        }

        private fun isLength(text: String): Boolean {
            val signless = text.trim().trimStart('-', '+')
            val number = signless.takeWhile { it.isDigit() || it == '.' }
            val unit = signless.drop(number.length).trim()
            return number.any { it.isDigit() } && unit.isNotEmpty() && unit.all { it.isLetter() }
        }

        private fun skipSpaces() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }

    private fun script(body: String, superscript: Boolean): String {
        val text = body.trim()
        if (text.isEmpty()) return ""
        if (superscript && (text == CIRC.toString() || text == "°")) return "°"
        if (superscript && text.all { it == '′' }) return text

        val (source, target) = if (superscript) SUPERSCRIPT else SUBSCRIPT
        val mapped = text.filterNot { it.isWhitespace() }
            .map { char -> source.indexOf(char).takeIf { it >= 0 }?.let { target[it] } }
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

    /** Keeps the spaces of a negated operator: `a \not\in B` reads like `a \notin B`. */
    private fun negate(symbol: String): String {
        val core = symbol.trim()
        val negated = when (core) {
            "=" -> "≠"
            "∈" -> "∉"
            "⊂" -> "⊄"
            "⊆" -> "⊈"
            "≡" -> "≢"
            else -> "$core\u0338"
        }
        return if (core != symbol) " $negated " else negated
    }

    /** `{a \over b}` splits its whole group: the left side is everything read before it. */
    private fun infix(group: String): String {
        val at = group.indexOfFirst { it == OVER || it == CHOOSE }
        if (at < 0) return group
        val left = group.substring(0, at)
        val right = group.substring(at + 1).filterNot { it == OVER || it == CHOOSE }
        return if (group[at] == OVER) "${wrap(left)}/${wrap(right)}" else binomial(left, right)
    }

    /** The reading taught in school, C(n, k). */
    private fun binomial(n: String, k: String): String = "C(${n.trim()}, ${k.trim()})"

    /** Parentheses unless the part is one term: x², √(x+1), (a+b)², but not a+b, 2(x+1) or (x+1)(x-1). */
    private fun wrap(part: String): String {
        val text = part.trim()
        return if (isOneTerm(text)) text else "($text)"
    }

    private fun isOneTerm(text: String): Boolean {
        if (text.length <= 1) return true
        val start = text.indexOfFirst { it !in ROOT_SIGNS && it !in SUPERSCRIPT.second }
        if (start < 0 || text[start] !in OPENERS) return text.all(::isAtomic)
        val close = closingOf(text, start) ?: return false
        return text.substring(close + 1).all { it in SUPERSCRIPT.second || it in SUBSCRIPT.second || it == '′' }
    }

    private fun closingOf(text: String, open: Int): Int? {
        var nesting = 0
        for (i in open until text.length) {
            when (text[i]) {
                in OPENERS -> nesting++
                in CLOSERS -> if (--nesting == 0) return i
            }
        }
        return null
    }

    /** `[ ]` and `{ }` pairs by index, -1 when unclosed; an escaped one such as `\{` or `\]` is not a pair. */
    private fun pairUp(src: String): IntArray {
        val partner = IntArray(src.length) { -1 }
        val squares = ArrayList<Int>()
        val braces = ArrayList<Int>()
        var i = 0
        while (i < src.length) {
            when (src[i]) {
                '\\' -> i++
                '[' -> squares += i
                ']' -> if (squares.isNotEmpty()) partner[squares.removeAt(squares.lastIndex)] = i
                '{' -> braces += i
                '}' -> if (braces.isNotEmpty()) partner[braces.removeAt(braces.lastIndex)] = i
            }
            i++
        }
        return partner
    }

    /** LaTeX names commands in ASCII only: `2\timesπ` is `\times` then π. */
    private fun isCommandLetter(char: Char): Boolean = char in 'a'..'z' || char in 'A'..'Z'

    private fun isAtomic(char: Char): Boolean =
        char.isLetterOrDigit() || char in ATOMIC_MARKS || char in SUPERSCRIPT.second || char in SUBSCRIPT.second ||
            Character.getType(char) == Character.NON_SPACING_MARK.toInt()

    private const val MAX_DEPTH = 64

    /** `\circ` until [tidy] knows what precedes it: a degree after a number, composition otherwise. */
    private const val CIRC = '\uE000'

    /** Infix `\over` and `\choose` until their group ends, see [infix]. */
    private const val OVER = '\uE001'
    private const val CHOOSE = '\uE002'

    private const val ATOMIC_MARKS = ".,°′√∛∜!"
    private const val ROOT_SIGNS = "√∛∜"
    private const val OPENERS = "([{"
    private const val CLOSERS = ")]}"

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
        "lvert" to "|", "rvert" to "|", "lVert" to "‖", "rVert" to "‖",
    )

    private val OPERATORS = mapOf(
        "times" to "×", "div" to "÷", "pm" to "±", "mp" to "∓", "cdot" to "·", "ast" to "∗",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥", "neq" to "≠", "ne" to "≠",
        "leqslant" to "≤", "geqslant" to "≥",
        "approx" to "≈", "equiv" to "≡", "sim" to "∼", "simeq" to "≃", "cong" to "≅", "propto" to "∝",
        "ll" to "≪", "gg" to "≫", "perp" to "⊥", "parallel" to "∥", "mid" to "∣",
        "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "gets" to "←", "leftrightarrow" to "↔",
        "longrightarrow" to "⟶", "rightleftharpoons" to "⇌", "uparrow" to "↑", "downarrow" to "↓",
        "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔", "implies" to "⟹", "iff" to "⟺",
        "in" to "∈", "notin" to "∉", "ni" to "∋", "subset" to "⊂", "subseteq" to "⊆", "supset" to "⊃",
        "supseteq" to "⊇", "cup" to "∪", "cap" to "∩", "setminus" to "∖",
        "land" to "∧", "wedge" to "∧", "lor" to "∨", "vee" to "∨", "oplus" to "⊕", "otimes" to "⊗",
        "therefore" to "∴", "because" to "∵", "mod" to "mod", "bmod" to "mod",
    )

    private val FUNCTIONS = setOf(
        "sin", "cos", "tan", "cot", "sec", "csc", "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
        "log", "ln", "lg", "exp", "lim", "max", "min", "sup", "inf", "det", "gcd", "deg", "dim", "arg",
    )

    private val SPACES = setOf("quad", "qquad")

    /** Environments whose arguments are layout, not content: `array[t]{cc}`, `alignat{2}`. */
    private val ARGUMENT_ENVIRONMENTS = setOf("array", "subarray", "alignat", "alignat*", "alignedat", "tabular")

    /** Layout hints with no reading of their own; a space here would split `\sum\limits_{i=1}`. */
    private val INVISIBLE = setOf(
        "displaystyle", "textstyle", "scriptstyle", "limits", "nolimits",
        "big", "Big", "bigg", "Bigg", "bigl", "bigr", "Bigl", "Bigr", "biggl", "biggr", "Biggl", "Biggr",
    )

    private val ACCENTS = mapOf(
        "vec" to "\u20D7", "overrightarrow" to "\u20D7", "hat" to "\u0302", "widehat" to "\u0302",
        "tilde" to "\u0303", "widetilde" to "\u0303", "dot" to "\u0307", "ddot" to "\u0308",
        "overline" to "\u0305", "bar" to "\u0305", "underline" to "\u0332",
    )

    private val BLACKBOARD = mapOf('R' to 'ℝ', 'N' to 'ℕ', 'Z' to 'ℤ', 'Q' to 'ℚ', 'C' to 'ℂ', 'P' to 'ℙ')

    private val DELIMITERS = mapOf(
        "pmatrix" to ("(" to ")"), "bmatrix" to ("[" to "]"), "Bmatrix" to ("{" to "}"),
        "vmatrix" to ("|" to "|"), "Vmatrix" to ("‖" to "‖"), "cases" to ("{" to "}"),
    )
}
