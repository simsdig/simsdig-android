package com.android.core.question.ui

/**
 * One piece of a sanitized rich-text field coming from the question authoring UI (CR-579) — shared by
 * exams and quizzes, which speak the same Question JSON contract.
 *
 * The wire format never changed — a question stem and every `content.options[].text` is still a
 * single HTML string. What changed is what it may hold: besides inline formatting it can now carry
 * an `<img>` or an **empty** `<span data-latex="…">`. Rendering that HTML naively would show a
 * formula as nothing at all, so the string is split into nodes and each kind is rendered by the
 * composable that fits it.
 */
sealed interface RichNode {
    /** A run of HTML with only inline/text markup left in it (`<p>`, `<strong>`, lists, …). */
    data class Html(val html: String) : RichNode

    /** An `<img>` whose `src` points at storage. [alt] is the author's alt text, when present. */
    data class Image(val src: String, val alt: String?) : RichNode

    /** The LaTeX source lifted out of a `data-latex` attribute; the span's own body is always empty. */
    data class Formula(val latex: String) : RichNode
}

/** Splits sanitized question HTML into renderable [RichNode]s, and flattens it for plain-text uses. */
object QuestionRichContent {

    private val IMG = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)

    /** A KaTeX span: the LaTeX lives in the attribute, the element body is empty. */
    private val LATEX_SPAN = Regex(
        """<span\b[^>]*\bdata-latex\s*=\s*("[^"]*"|'[^']*')[^>]*>(.*?)</span>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private val TAG = Regex("""<[^>]*>""")

    /**
     * [html] as a node list, in document order. Returns an empty list when there is nothing to show;
     * callers that must not collapse (an option row) size themselves rather than relying on content.
     */
    fun parse(html: String): List<RichNode> {
        if (html.isBlank()) return emptyList()

        val specials = (IMG.findAll(html) + LATEX_SPAN.findAll(html))
            .sortedBy { it.range.first }
            .toList()

        val nodes = mutableListOf<RichNode>()
        var cursor = 0
        for (match in specials) {
            // A later match can overlap an earlier one only if the HTML is malformed; skip it.
            if (match.range.first < cursor) continue
            addHtml(nodes, html.substring(cursor, match.range.first))
            val value = match.value
            if (value.startsWith("<img", ignoreCase = true)) {
                val src = attribute(value, "src")
                if (!src.isNullOrBlank()) nodes += RichNode.Image(src, attribute(value, "alt"))
            } else {
                val latex = decodeEntities(match.groupValues[1].drop(1).dropLast(1)).trim()
                if (latex.isNotEmpty()) nodes += RichNode.Formula(latex)
            }
            cursor = match.range.last + 1
        }
        addHtml(nodes, html.substring(cursor))
        return nodes
    }

    /** [html] with every tag dropped and entities decoded — for summaries and content-emptiness checks. */
    fun plainText(html: String): String = decodeEntities(TAG.replace(html, " "))
        .replace(Regex("""\s+"""), " ")
        .trim()

    /** True when [html] holds no text, no image and no formula, i.e. rendering it would show nothing. */
    fun isEmpty(html: String): Boolean = parse(html).isEmpty()

    private fun addHtml(nodes: MutableList<RichNode>, chunk: String) {
        if (plainText(chunk).isNotEmpty()) nodes += RichNode.Html(chunk)
    }

    private fun attribute(tag: String, name: String): String? {
        val match = Regex("""\b$name\s*=\s*("[^"]*"|'[^']*')""", RegexOption.IGNORE_CASE).find(tag)
            ?: return null
        return decodeEntities(match.groupValues[1].drop(1).dropLast(1)).trim().takeIf { it.isNotEmpty() }
    }

    /**
     * The five entities an HTML sanitizer emits, decoded by hand rather than through `Html.fromHtml`:
     * a `data-latex` payload is backslash-heavy source, not prose, and must survive byte for byte.
     * `&amp;` is decoded last so `&amp;lt;` does not turn into `<`.
     */
    private fun decodeEntities(value: String): String = value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
}
