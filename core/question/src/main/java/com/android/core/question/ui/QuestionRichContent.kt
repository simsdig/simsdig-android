package com.android.core.question.ui

sealed interface RichNode {
    data class Html(val html: String) : RichNode

    data class Image(val src: String, val alt: String?) : RichNode

    data class Formula(val latex: String) : RichNode

    data class ItemList(val items: List<Item>) : RichNode

    /** [marker] is "3." or a bullet, and empty for a list written directly inside another one. */
    data class Item(val marker: String, val content: List<RichNode>)
}

object QuestionRichContent {

    private val IMG = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)

    private val LATEX_SPAN = Regex(
        """<span\b[^>]*\bdata-latex\s*=\s*("[^"]*"|'[^']*')[^>]*>(.*?)</span>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private val TAG = Regex("""<[^>]*>""")

    private val LIST_TAG = Regex("""<(/?)(ul|ol|li)\b[^>]*>""", RegexOption.IGNORE_CASE)

    private val CODE_BLOCK = Regex(
        """<pre\b[^>]*>(.*?)</pre>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private val CODE_TAG = Regex("""</?code\b[^>]*>""", RegexOption.IGNORE_CASE)

    private val KEPT_SPACES = Regex("""^ +| {2,}""", RegexOption.MULTILINE)

    // `<u>&nbsp;&nbsp;</u>`, the line an author leaves for the answer.
    private val UNDERLINED_BLANK = Regex(
        """<u\b[^>]*>(?:(?!</u>).)*?(?:&nbsp;|\u00A0)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    fun parse(html: String): List<RichNode> {
        val nodes = mutableListOf<RichNode>()
        var rest = html
        while (true) {
            val (range, items) = firstList(rest) ?: break
            addRun(nodes, rest.substring(0, range.first))
            if (items.any { it.content.isNotEmpty() }) nodes += RichNode.ItemList(items)
            rest = rest.substring(range.last + 1)
        }
        addRun(nodes, rest)
        return nodes
    }

    /**
     * Android's own HTML reader shows every list with bullets (SG-767), so lists are taken out before it. Null without
     * a list, and when its tags do not pair up or text stands between its items: that is left to the reader whole.
     */
    private fun firstList(html: String): Pair<IntRange, List<RichNode.Item>>? {
        val open = ArrayDeque<MatchResult>()
        val items = mutableListOf<RichNode.Item>()
        var number = 1
        var itemEnd = 0
        for (tag in LIST_TAG.findAll(html)) {
            val name = tag.groupValues[2].lowercase()
            if (open.size == 1 && html.substring(itemEnd, tag.range.first).isNotBlank()) return null
            if (tag.groupValues[1].isEmpty()) {
                if (open.isEmpty()) {
                    if (name == "li") return null
                    number = attribute(tag.value, "start")?.toIntOrNull() ?: 1
                    itemEnd = tag.range.last + 1
                }
                open.addLast(tag)
                continue
            }
            val start = open.removeLastOrNull() ?: return null
            if (!start.groupValues[2].equals(name, ignoreCase = true)) return null
            if (open.isEmpty()) return start.range.first..tag.range.last to items
            if (open.size > 1) continue
            itemEnd = tag.range.last + 1
            items += if (name == "li") {
                val isNumbered = open.first().groupValues[2].equals("ol", ignoreCase = true)
                val content = html.substring(start.range.last + 1, tag.range.first)
                RichNode.Item(if (isNumbered) "${number++}." else "•", parse(content))
            } else {
                RichNode.Item("", parse(html.substring(start.range.first, itemEnd)))
            }
        }
        return null
    }

    private fun addRun(nodes: MutableList<RichNode>, html: String) {
        val specials = (IMG.findAll(html) + LATEX_SPAN.findAll(html))
            .sortedBy { it.range.first }
            .toList()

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
    }

    fun plainText(html: String): String = decodeEntities(TAG.replace(html, " "))
        .replace(Regex("""\s+"""), " ")
        .trim()

    fun isEmpty(html: String): Boolean = parse(html).isEmpty()

    /**
     * The reader ends a paragraph in a line break, which would leave an empty line in and above a list. Only ordinary
     * white space goes: non-breaking spaces at the end can be an underlined blank to fill in.
     */
    fun withoutLastBreak(text: CharSequence): CharSequence = text.trimEnd(' ', '\n', '\r', '\t')

    private fun addHtml(nodes: MutableList<RichNode>, chunk: String) {
        if (plainText(chunk).isEmpty() && !UNDERLINED_BLANK.containsMatchIn(chunk)) return
        nodes += RichNode.Html(CODE_BLOCK.replace(chunk) { codeLines(it.groupValues[1]) })
    }

    /** The reader folds line breaks and spaces, which a code block is made of, and knows `tt` but not `pre`. */
    private fun codeLines(code: String): String {
        val lines = CODE_TAG.replace(code, "").replace("\r\n", "\n").trim('\n').replace("\t", "    ")
        val kept = KEPT_SPACES.replace(lines) { "&nbsp;".repeat(it.value.length) }
        return "<p><tt>${kept.replace("\n", "<br>")}</tt></p>"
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
