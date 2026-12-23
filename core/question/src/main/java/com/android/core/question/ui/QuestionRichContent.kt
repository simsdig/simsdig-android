package com.android.core.question.ui

sealed interface RichNode {
    data class Html(val html: String) : RichNode

    data class Image(val src: String, val alt: String?) : RichNode

    data class Formula(val latex: String) : RichNode
}

object QuestionRichContent {

    private val IMG = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)

    private val LATEX_SPAN = Regex(
        """<span\b[^>]*\bdata-latex\s*=\s*("[^"]*"|'[^']*')[^>]*>(.*?)</span>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private val TAG = Regex("""<[^>]*>""")

    fun parse(html: String): List<RichNode> {
        if (html.isBlank()) return emptyList()

        val specials = (IMG.findAll(html) + LATEX_SPAN.findAll(html))
            .sortedBy { it.range.first }
            .toList()

        val nodes = mutableListOf<RichNode>()
        var cursor = 0
        for (match in specials) {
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

    fun plainText(html: String): String = decodeEntities(TAG.replace(html, " "))
        .replace(Regex("""\s+"""), " ")
        .trim()

    fun isEmpty(html: String): Boolean = parse(html).isEmpty()

    private fun addHtml(nodes: MutableList<RichNode>, chunk: String) {
        if (plainText(chunk).isNotEmpty()) nodes += RichNode.Html(chunk)
    }

    internal fun attribute(tag: String, name: String): String? {
        val match = Regex("""\b$name\s*=\s*("[^"]*"|'[^']*')""", RegexOption.IGNORE_CASE).find(tag)
            ?: return null
        return decodeEntities(match.groupValues[1].drop(1).dropLast(1)).trim().takeIf { it.isNotEmpty() }
    }

    internal fun decodeEntities(value: String): String = value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
}
