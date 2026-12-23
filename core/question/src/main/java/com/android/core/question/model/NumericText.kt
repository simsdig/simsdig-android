package com.android.core.question.model

import java.math.BigDecimal

/**
 * A number as a student types it. A single separator is the decimal mark, so 1.000 is 1, as on web and iOS. The same
 * separator twice groups thousands, and of both kinds the last one is the decimal mark. Any other text is no number: a
 * guess would hand in an answer the student did not write.
 */
internal object NumericText {

    private val PLAIN = Regex("""[+-]?([0-9]+[.,]?[0-9]*|[.,][0-9]+)([eE][+-]?[0-9]+)?""")
    private val GROUPED_BY_POINT = grouped(by = "[.]", decimalMark = ",")
    private val GROUPED_BY_COMMA = grouped(by = ",", decimalMark = "[.]")
    private val THREE_DIGITS_AFTER_SEPARATOR = Regex("""[.,][0-9]{3}(?![0-9])""")

    private fun grouped(by: String, decimalMark: String) =
        Regex("""[+-]?[1-9][0-9]{0,2}(($by[0-9]{3}){2,}|($by[0-9]{3})+$decimalMark[0-9]*)""")

    fun parse(text: String): Double? {
        val typed = text.trim()
        val number = when {
            PLAIN.matches(typed) -> typed.replace(',', '.')
            GROUPED_BY_POINT.matches(typed) -> typed.replace(".", "").replace(',', '.')
            GROUPED_BY_COMMA.matches(typed) -> typed.replace(",", "")
            else -> return null
        }
        // Gson refuses an infinite number, and the whole autosave with it.
        return number.toDouble().takeIf { it.isFinite() }
    }

    // Older Android versions strip nothing from a zero, which leaves 0.0.
    fun format(value: Double): String =
        BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().removeSuffix(".0")

    /** True once no further key can make [text] a number, so not yet at "-" or "1.250.". */
    fun isNotANumber(text: String): Boolean {
        val typed = text.trim()
        if (typed.isEmpty() || parse(typed) != null) return false
        val matchers = listOf(PLAIN, GROUPED_BY_POINT, GROUPED_BY_COMMA).map { it.toPattern().matcher(typed) }
        return matchers.any { it.matches() } || matchers.none { it.hitEnd() }
    }

    /** How 1.000 or 1.250.000 is read: its separator can be taken for the other kind. Null when it reads as typed. */
    fun ambiguousReading(text: String): String? {
        if (!THREE_DIGITS_AFTER_SEPARATOR.containsMatchIn(text)) return null
        return parse(text)?.let { format(it).replace('.', ',') }?.takeIf { it != text.trim() }
    }
}
