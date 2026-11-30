package com.android.core.question.ui

/**
 * Reads a formula's LaTeX as one line of plain Unicode text. Never throws: an unknown command stays as
 * written, and what cannot be parsed at all comes back as the source. Parsed by hand, not with regexes: Android compiles a pattern with ICU, which
 * rejects some the JVM accepts, so a unit test cannot catch one that crashes on a phone (SG-325).
 */
object LatexPlainText {

    fun render(latex: String): String {
        val source = latex.trim()
        if (source.isEmpty()) return source

        // Tidying sits inside the guard too: render runs during composition, where a throw closes the exam.
        return try {
            tidy(Parser(source).parseAll()).ifEmpty { source }
        } catch (_: RuntimeException) {
            source
        }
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
                    if (char in CLOSERS || char == '°' || bar == Bar.CLOSE) dropTrailingSpace()
                    out.append(char)
                    afterOpeningBar = bar == Bar.OPEN
                }
            }
        }
        return out.toString().trim()
    }

    private enum class Bar { OPEN, CLOSE, SEPARATOR }

    /**
     * Bars pair up within one bracket level, nested ones too: `| |x| - 1 |`. A bar that touches what follows
     * opens, one that touches what precedes closes; one left without a partner separates, `{x | x > 0}`.
     * A bar with space on both sides closes only before an operator or the end, `| a | + | b |`: before a
     * term it separates, `{x | x ∈ ℕ, x | 12}`.
     */
    private fun barRoles(text: String, bar: Char): Map<Int, Bar> {
        val roles = HashMap<Int, Bar>()
        fun beforeTerm(at: Int): Boolean {
            var next = at + 1
            while (next < text.length && text[next].isWhitespace()) next++
            return text.getOrNull(next)?.isLetterOrDigit() == true
        }
        fun settle(bars: List<Int>) {
            val open = ArrayList<Int>()
            for (at in bars) {
                val touchesBefore = text.getOrNull(at - 1)?.let { !it.isWhitespace() && it !in OPENERS } ?: false
                val touchesAfter = text.getOrNull(at + 1)?.let { !it.isWhitespace() && it !in CLOSERS } ?: false
                val spacedAround = text.getOrNull(at - 1)?.isWhitespace() == true &&
                    text.getOrNull(at + 1)?.isWhitespace() == true
                if (open.isNotEmpty() && (touchesBefore || !touchesAfter) && !(spacedAround && beforeTerm(at))) {
                    roles[open.removeAt(open.lastIndex)] = Bar.OPEN
                    roles[at] = Bar.CLOSE
                } else {
                    open += at
                }
            }
            open.forEach { roles[it] = Bar.SEPARATOR }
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
            var fractionEnd = -1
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
                    '\\' -> {
                        val fraction = commandAhead() in FRACTIONS
                        val text = command()
                        if (fraction) {
                            when {
                                // Fractions side by side multiply: run together, 1/23/4 reads as one number.
                                fractionEnd >= 0 && out.substring(fractionEnd).isBlank() -> {
                                    out.setLength(fractionEnd)
                                    out.append(" · ")
                                }
                                // A mixed number, 2½: run together it would read as 21/2.
                                isMixedNumber(out, text) -> out.append(' ')
                                // Any other digit multiplies it: √2 · 1/2, not √2 1/2 or √21/2.
                                out.lastOrNull()?.isDigit() == true -> out.append(" · ")
                            }
                            out.append(text)
                            fractionEnd = out.length
                        } else {
                            out.append(text)
                        }
                    }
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
            // The starred `\hspace*` or `\operatorname*` reads like the plain one.
            if ((name in CONTENT || name in LAYOUT || name == "tag") && pos < src.length && src[pos] == '*') pos++
            val nameEnd = pos
            skipSpaces()
            // `\Delta H` reads ΔH, but `\alpha + \beta` keeps the space the teacher put before the operator.
            val spacedBeforeOperator = pos > nameEnd && src.getOrNull(pos)?.let { it in SPACED_OPERATORS } == true

            return when (name) {
                in FRACTIONS -> {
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
                "mathbb", "Bbb" -> readArgument().map { BLACKBOARD[it] ?: it }.joinToString("")
                in ACCENTS -> accent(readArgument(), ACCENTS.getValue(name))
                in FUNCTIONS -> if (startsWord()) "$name " else name
                in OPERATORS -> " ${OPERATORS.getValue(name)} "
                in SYMBOLS -> SYMBOLS.getValue(name) + if (spacedBeforeOperator) " " else ""
                in SPACES -> " "
                in INVISIBLE -> ""
                in CONTENT -> readArgument()
                in LAYOUT -> {
                    readRaw()
                    if (name == "textcolor") readArgument() else " "
                }
                "overset", "underset", "stackrel" -> {
                    readArgument()
                    readArgument()
                }
                "phantom", "hphantom" -> {
                    readArgument()
                    " "
                }
                "vphantom" -> {
                    readArgument()
                    ""
                }
                "tag" -> " (${readArgument().trim()})"
                "pmod" -> " (mod ${readArgument().trim()})"
                // A reaction condition rides on the arrow: A →[Δ] B.
                "xrightarrow", "xleftarrow" -> {
                    val below = readOptional().orEmpty()
                    val label = listOf(readArgument().trim(), below).filter { it.isNotEmpty() }.joinToString(", ")
                    val arrow = if (name == "xrightarrow") "→" else "←"
                    if (label.isEmpty()) " $arrow " else " $arrow[$label] "
                }
                // The web editor's differential, `\int f(x)\differentialD x`: spaced off like the `\,` that precedes a d.
                "differentialD" -> " d"
                "capitalDifferentialD" -> " D"
                // Dropping it would show another formula without a sign that anything is missing (SG-658).
                else -> {
                    if (src.getOrNull(pos) == '{') return "\\$name{${readArgument().trim()}}"
                    // `\foo b` must not run together into `\foob`, a different command.
                    val spaced = pos > nameEnd || src.getOrNull(pos)?.isLetter() == true
                    if (spaced) "\\$name " else "\\$name"
                }
            }
        }

        /** Whether a function name needs a space before what follows: `sin x`, `sin{x}`, `sin π/2`, but `sin(x)`. */
        private fun startsWord(): Boolean {
            if (pos >= src.length) return false
            if (src[pos].isLetterOrDigit() || src[pos] == '{') return true
            if (src[pos] != '\\') return false
            val next = commandAhead()
            return next.isNotEmpty() && next != "left" && next != "right" && next !in INVISIBLE
        }

        /** The name of the command that starts at [pos], without reading it. */
        private fun commandAhead(): String {
            var end = pos + 1
            while (end < src.length && isCommandLetter(src[end])) end++
            return src.substring(pos + 1, end)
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

            val text = rows
                .map { row -> joinCells(row.filter { it.isNotEmpty() }, cases = name == "cases") }
                .filter { it.isNotBlank() }
                .joinToString("; ")
            val (open, close) = DELIMITERS[name] ?: ("" to "")
            return "$open$text$close"
        }

        /** A `cases` row reads "value, condition"; teachers often type that comma themselves: `x^2, & x \geq 0`. */
        private fun joinCells(cells: List<String>, cases: Boolean): String {
            if (!cases) return cells.joinToString(" ")
            return cells.dropLast(1).joinToString("") { "${it.trimEnd().removeSuffix(",").trimEnd()}, " } +
                cells.lastOrNull().orEmpty()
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
                else -> {
                    // A whole code point: a math letter pasted from Word, 𝐅, is two chars.
                    val end = pos + Character.charCount(src.codePointAt(pos))
                    src.substring(pos, end).also { pos = end }
                }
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
            // A spacing is a few chars; copying a longer bracket would make nested ones after `\\` quadratic.
            if (close < 0 || close - start > MAX_ROW_SPACING || !isLength(src.substring(start + 1, close))) return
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
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return ""
        // A raised circle is a degree, also before a unit: `25^{\circ\text{C}}` reads 25°C.
        if (superscript && (trimmed[0] == CIRC || trimmed[0] == '°')) return "°" + trimmed.drop(1).trim()
        if (superscript && trimmed.all { it == '′' }) return trimmed
        val text = trimmed.mapIndexed { i, char ->
            if (char != CIRC) char else if (trimmed.take(i).trimEnd().lastOrNull()?.isDigit() == true) '°' else '∘'
        }.joinToString("")

        val (source, target) = if (superscript) SUPERSCRIPT else SUBSCRIPT
        val mapped = text.filterNot { it.isWhitespace() }
            .map { char -> source.indexOf(char).takeIf { it >= 0 }?.let { target[it] } }
        if (mapped.all { it != null }) return mapped.joinToString("")

        val marker = if (superscript) '^' else '_'
        return if (text.codePointCount(0, text.length) == 1) "$marker$text" else "$marker($text)"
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

    /** Digits over digits after a number that stands alone: `2\frac{1}{2}`, but not `\sqrt{2}\frac{1}{2}`. */
    private fun isMixedNumber(out: CharSequence, fraction: String): Boolean {
        if (!fraction.all { it.isDigit() || it == '/' }) return false
        var start = out.length
        while (start > 0 && out[start - 1].isDigit()) start--
        if (start == out.length) return false
        val before = out.getOrNull(start - 1) ?: return true
        return before.isWhitespace() || before in OPENERS || before in SPACED_OPERATORS
    }

    /** By code point: between the two chars of 𝐅 the mark would split it into two broken halves. */
    private fun accent(text: String, mark: String): String = buildString {
        var at = 0
        while (at < text.length) {
            val codePoint = text.codePointAt(at)
            appendCodePoint(codePoint)
            if (!Character.isWhitespace(codePoint)) append(mark)
            at += Character.charCount(codePoint)
        }
    }

    /** The reading taught in school, C(n, k). */
    private fun binomial(n: String, k: String): String = "C(${n.trim()}, ${k.trim()})"

    /**
     * Parentheses unless the part is one term: x², 2,5, √(x+1), (a+b)². A product is not one: 1/2x reads as
     * (1/2)·x, so it is 1/(2x), likewise 1/(2(x+1)) and 1/((x+1)(x-1)).
     */
    private fun wrap(part: String): String {
        val text = part.trim()
        return if (isOneTerm(text)) text else "($text)"
    }

    private fun isOneTerm(text: String): Boolean {
        if (text.length <= 1) return true
        var at = 0
        while (at < text.length && (text[at] in ROOT_SIGNS || text[at] in SUPERSCRIPT.second)) at++
        if (at == text.length) return true
        at = when {
            text[at] in OPENERS -> (closingOf(text, at) ?: return false) + 1
            text[at].isDigit() -> {
                var end = at
                while (end < text.length && (text[end].isDigit() || text[end] == '.' || text[end] == ',')) end++
                end
            }
            text[at].isLetter() -> at + 1
            else -> return false
        }
        return text.substring(at).all {
            it in SUPERSCRIPT.second || it in SUBSCRIPT.second || it in TERM_MARKS ||
                Character.getType(it) == Character.NON_SPACING_MARK.toInt()
        }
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

    private const val MAX_DEPTH = 64
    private const val MAX_ROW_SPACING = 16

    /** `\circ` until [tidy] knows what precedes it: a degree after a number, composition otherwise. */
    private const val CIRC = '\uE000'

    /** Infix `\over` and `\choose` until their group ends, see [infix]. */
    private const val OVER = '\uE001'
    private const val CHOOSE = '\uE002'

    /** What may follow a term and still leave it one: x′, 30°, n!, and a degree still waiting for [tidy]. */
    private const val TERM_MARKS = "′°!$CIRC"

    /** Raw operators a symbol command keeps its space before. */
    private const val SPACED_OPERATORS = "=+-<>/*:"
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
        "varrho" to "ϱ", "varsigma" to "ς", "Upsilon" to "Υ", "aleph" to "ℵ",
        "bigcup" to "⋃", "bigcap" to "⋂", "bullet" to "•", "star" to "⋆", "square" to "□",
        "textdegree" to "°", "lbrack" to "[", "rbrack" to "]", "nexists" to "∄", "lnot" to "¬",
        "complement" to "∁", "checkmark" to "✓", "colon" to ":",
        "dotsc" to "…", "dotsb" to "⋯", "dotsm" to "⋯", "dotsi" to "⋯",
        "R" to "ℝ", "Reals" to "ℝ", "N" to "ℕ", "Z" to "ℤ", "Q" to "ℚ", "C" to "ℂ", "Complex" to "ℂ",
        "dagger" to "†", "ddagger" to "‡", "iiint" to "∭", "infin" to "∞", "empty" to "∅",
        "Alpha" to "Α", "Beta" to "Β", "Epsilon" to "Ε", "Zeta" to "Ζ", "Eta" to "Η", "Iota" to "Ι",
        "Kappa" to "Κ", "Mu" to "Μ", "Nu" to "Ν", "Omicron" to "Ο", "omicron" to "ο", "Rho" to "Ρ",
        "Tau" to "Τ", "Chi" to "Χ",
        "exponentialE" to "e", "imaginaryI" to "i", "imaginaryJ" to "j", "lparen" to "(", "rparen" to ")",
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
        "lt" to "<", "gt" to ">", "leqq" to "≦", "geqq" to "≧", "nleq" to "≰", "ngeq" to "≱",
        "nless" to "≮", "ngtr" to "≯", "subsetneq" to "⊊", "nsubseteq" to "⊈", "mapsto" to "↦",
        "longleftarrow" to "⟵", "longleftrightarrow" to "⟷", "Longrightarrow" to "⟹", "Longleftarrow" to "⟸",
        "Longleftrightarrow" to "⟺", "Uparrow" to "⇑", "Downarrow" to "⇓", "updownarrow" to "↕",
        "leftrightharpoons" to "⇋", "triangleq" to "≜", "doteq" to "≐", "nparallel" to "∦",
        "prec" to "≺", "succ" to "≻", "odot" to "⊙", "nmid" to "∤", "nsim" to "≁", "ncong" to "≇",
        "lesssim" to "≲", "gtrsim" to "≳", "sdot" to "⋅", "plusmn" to "±", "isin" to "∈",
        "rarr" to "→", "larr" to "←", "harr" to "↔", "uarr" to "↑", "darr" to "↓",
        "Rarr" to "⇒", "Larr" to "⇐", "Harr" to "⇔", "rArr" to "⇒", "lArr" to "⇐", "hArr" to "⇔",
        "lrArr" to "⇔", "Lrarr" to "⇔", "lrarr" to "↔",
    )

    private val FRACTIONS = setOf("frac", "dfrac", "tfrac", "cfrac")

    private val FUNCTIONS = setOf(
        "sin", "cos", "tan", "cot", "sec", "csc", "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
        "log", "ln", "lg", "exp", "lim", "max", "min", "sup", "inf", "det", "gcd", "deg", "dim", "arg",
        "coth", "sech", "csch", "arccot", "arcsec", "arccsc", "limsup", "liminf", "Pr", "ker", "hom",
    )

    private val SPACES = setOf(
        "quad", "qquad", "space", "enspace", "thinspace", "medspace", "thickspace", "nobreakspace", "newline",
    )

    /** Environments whose arguments are layout, not content: `array[t]{cc}`, `alignat{2}`. */
    private val ARGUMENT_ENVIRONMENTS = setOf("array", "subarray", "alignat", "alignat*", "alignedat", "tabular")

    /** Layout hints with no reading of their own; a space here would split `\sum\limits_{i=1}`. */
    private val INVISIBLE = setOf(
        "displaystyle", "textstyle", "scriptstyle", "limits", "nolimits",
        "big", "Big", "bigg", "Bigg", "bigl", "bigr", "Bigl", "Bigr", "biggl", "biggr", "Biggl", "Biggr",
        "middle", "hline", "nonumber", "notag", "centering", "hfill", "mathstrut", "strut", "allowbreak",
        "bigm", "Bigm", "biggm", "Biggm",
        // Old font switches and sizes, `{\rm H_2O}`: they style what follows and read as nothing.
        "rm", "bf", "it", "sf", "tt", "cal", "normalsize", "tiny", "scriptsize", "footnotesize", "small",
        "large", "Large", "LARGE", "huge", "Huge",
    )

    /** Fonts and boxes: the reading is the argument itself. */
    private val CONTENT = setOf(
        "text", "textrm", "textbf", "textit", "textsf", "texttt", "textup", "textnormal", "emph",
        "mathrm", "mathbf", "mathit", "mathsf", "mathtt", "mathcal", "mathscr", "mathfrak", "mathnormal",
        "boldsymbol", "bm", "pmb", "operatorname", "mbox", "hbox", "fbox", "boxed",
        "underbrace", "overbrace", "cancel", "bcancel", "xcancel", "ce", "pu",
        "textsc", "textsl", "mathop", "mathbin", "mathrel", "mathord", "smash",
        "overbracket", "underbracket", "sout", "ensuremath", "bold",
        "mathclap", "mathllap", "mathrlap", "clap", "llap", "rlap",
    )

    /** Commands whose first argument is a length or a colour, not content: `\color{red}`, `\hspace{1cm}`. */
    private val LAYOUT = setOf("color", "textcolor", "colorbox", "hspace", "vspace", "label")

    private val ACCENTS = mapOf(
        "vec" to "\u20D7", "overrightarrow" to "\u20D7", "hat" to "\u0302", "widehat" to "\u0302",
        "tilde" to "\u0303", "widetilde" to "\u0303", "dot" to "\u0307", "ddot" to "\u0308",
        "overline" to "\u0305", "bar" to "\u0305", "underline" to "\u0332",
        "overleftarrow" to "\u20d6", "overleftrightarrow" to "\u20e1", "mathring" to "\u030a",
        "check" to "\u030c", "breve" to "\u0306", "acute" to "\u0301", "grave" to "\u0300",
        "overparen" to "\u0311", "overgroup" to "\u0311", "underparen" to "\u032f", "undergroup" to "\u032f",
        "utilde" to "\u0330", "widecheck" to "\u030c", "Overrightarrow" to "\u20d7",
        "underleftarrow" to "\u20ee", "underrightarrow" to "\u20ef", "underleftrightarrow" to "\u034d",
        "overleftharpoon" to "\u20d0", "overrightharpoon" to "\u20d1",
    )

    private val BLACKBOARD = mapOf('R' to 'ℝ', 'N' to 'ℕ', 'Z' to 'ℤ', 'Q' to 'ℚ', 'C' to 'ℂ', 'P' to 'ℙ')

    private val DELIMITERS = mapOf(
        "pmatrix" to ("(" to ")"), "bmatrix" to ("[" to "]"), "Bmatrix" to ("{" to "}"),
        "vmatrix" to ("|" to "|"), "Vmatrix" to ("‖" to "‖"), "cases" to ("{" to "}"),
    )
}
