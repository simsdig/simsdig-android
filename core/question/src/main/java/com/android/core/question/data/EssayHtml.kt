package com.android.core.question.data

import com.android.core.question.ui.LatexPlainText
import com.android.core.question.ui.QuestionRichContent

/**
 * An essay is HTML on the server and on web, and plain lines in the app's field. Sent as typed, the server's
 * sanitizer reads `a<b` as a tag and drops the rest of the answer.
 */
internal object EssayHtml {

    /** The stored essay as lines. A list item starts with "- " or "1. ", a picture reads `[gambar 1]`. */
    fun read(html: String): String = StoredEssay(html).text

    /**
     * [text] as HTML, a paragraph per line, which is what web's editor writes. A block of [storedHtml] whose lines
     * are all still there keeps its HTML, and so does a picture, formula or video whose label is still there.
     */
    fun write(text: String, storedHtml: String): String {
        val stored = StoredEssay(storedHtml)
        if (text == stored.text) return storedHtml
        if (text.isEmpty()) return ""

        val lines = text.split('\n')
        val html = StringBuilder()
        var next = 0
        fun writeLinesUntil(end: Int) {
            while (next < end) html.append(paragraph(lines[next++], stored.embeds))
        }
        // A plain paragraph is written back the same either way, and looking for an empty one could skip the rest.
        for ((blockText, blockHtml) in stored.blocks.filter { (text, html) -> html != paragraph(text) }) {
            val block = blockText.split('\n')
            val start = (next..lines.size - block.size).find { lines.subList(it, it + block.size) == block } ?: continue
            writeLinesUntil(start)
            html.append(blockHtml)
            next = start + block.size
        }
        writeLinesUntil(lines.size)
        return html.toString()
    }

    private fun paragraph(line: String, embeds: Map<String, String> = emptyMap()): String =
        embeds.entries.fold("<p>${escape(line)}</p>") { html, (label, embed) -> html.replace(escape(label), embed) }
            .replace("<p></p><div", "<div").replace("</div><p></p>", "</div>")

    private fun escape(text: String): String = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}

private class StoredEssay(html: String) {

    /** The text and the HTML of each top-level element. */
    val blocks = mutableListOf<Pair<String, String>>()

    /** What stands for a picture, formula or video in the text, with its HTML. */
    val embeds = mutableMapOf<String, String>()

    private val openTags = ArrayDeque<String>()
    private val itemNumbers = ArrayDeque<Int>()
    private val block = StringBuilder()
    private var needsNewLine = false
    private var scriptStart = 0

    // Web's editor leaves nothing outside a block. Text there was sent as typed by an app, where a tag is what the
    // student wrote.
    val text: String = if (readBlocks(html)) {
        blocks.joinToString("\n") { it.first }
    } else {
        blocks.clear()
        embeds.clear()
        QuestionRichContent.decodeEntities(html)
    }

    private fun readBlocks(html: String): Boolean {
        var start = 0
        for (token in TOKEN.findAll(html)) {
            if (!read(token.value)) return false
            if (openTags.isNotEmpty()) continue
            blocks += block.toString() to html.substring(start, token.range.last + 1)
            start = token.range.last + 1
            block.setLength(0)
            needsNewLine = false
        }
        return openTags.isEmpty()
    }

    /** False when [token] cannot stand here in what web's editor writes. */
    private fun read(token: String): Boolean {
        val isTag = token.startsWith("<")
        val isClosing = token.startsWith("</")
        val name = if (isTag) token.trimStart('<', '/').takeWhile { it.isLetterOrDigit() } else ""
        when {
            openTags.isEmpty() && (isClosing || name !in BLOCKS) -> return false
            !isTag -> append(QuestionRichContent.decodeEntities(token))
            name == "br" -> append("\n")
            name == "hr" -> append("---", onNewLine = true)
            name == "img" -> append(numbered("gambar", token), onNewLine = openTags.lastOrNull() != "p")
            // A <div> inside a <p> breaks the paragraph in two and leaves the rest of its line outside.
            "data-youtube-video" in token -> append(numbered("video", "</p>$token<p>"), onNewLine = true)
            "data-latex" in token -> append(formula(token))
            // Without a mark 2¹⁰ would read, and be saved after an edit, as 210. Web writes H_2O and 2^(10) too.
            name in SCRIPTS && !isClosing -> scriptStart = block.append(SCRIPTS[name]).length
            name in SCRIPTS -> if (block.length - scriptStart > 1) block.insert(scriptStart, '(').append(')')
            name in BLOCKS && !isClosing -> open(name)
            name in BLOCKS -> return close(name)
        }
        return true
    }

    private fun open(name: String) {
        var marker = ""
        if (name == "li") {
            val number = (itemNumbers.removeLastOrNull() ?: 0) + 1
            itemNumbers.addLast(number)
            marker = "  ".repeat(itemNumbers.size - 1) + if (openTags.lastOrNull() == "ol") "$number. " else "- "
        }
        append(marker, onNewLine = true)
        needsNewLine = false
        openTags.addLast(name)
        if (name in LISTS) itemNumbers.addLast(0)
    }

    private fun close(name: String): Boolean {
        needsNewLine = true
        if (name in LISTS) itemNumbers.removeLastOrNull()
        return openTags.removeLast() == name
    }

    private fun append(content: String, onNewLine: Boolean = false) {
        if (onNewLine && needsNewLine) block.append('\n')
        block.append(content)
        needsNewLine = true
    }

    private fun numbered(kind: String, embed: String): String =
        "[$kind ${embeds.keys.count { it.startsWith("[$kind ") } + 1}]".also { embeds[it] = embed }

    private fun formula(embed: String): String {
        val latex = QuestionRichContent.attribute(embed, "data-latex").orEmpty()
        return "[rumus: ${LatexPlainText.render(latex)}]".replace('\n', ' ').also { embeds.getOrPut(it) { embed } }
    }

    private companion object {
        /** A formula, a video, any other tag, or the text between two tags. */
        val TOKEN = Regex(
            """<span\b[^>]*\bdata-latex[^>]*>[^<]*</span>|<div\b[^>]*\bdata-youtube-video[\s\S]*?</div>""" +
                """|<[^>]*>|[^<]+|<""",
        )
        val LISTS = setOf("ul", "ol")
        val SCRIPTS = mapOf("sub" to '_', "sup" to '^')
        val BLOCKS = LISTS + (1..6).map { "h$it" } + setOf("p", "li", "blockquote", "pre", "div", "hr", "img")
    }
}
