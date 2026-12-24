package com.android.core.question.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lists and code blocks of a question, in the HTML the web editor stores (SG-767). */
class QuestionRichListTest {

    @Test
    fun `a numbered list keeps its numbers between the text before and after it`() {
        assertShown(
            "<p>Pernyataan:</p><ol><li><p>satu</p></li><li><p>dua</p></li></ol><p>Yang benar?</p>",
            "Pernyataan:",
            "1. satu",
            "2. dua",
            "Yang benar?",
        )
    }

    @Test
    fun `a bulleted list keeps its bullets`() {
        assertShown("<ul><li><p>a</p></li><li><p>b</p></li></ul>", "• a", "• b")
    }

    @Test
    fun `a list starts at the number the author chose and counts on past 9`() {
        assertShown("""<ol start="9"><li><p>a</p></li><li><p>b</p></li></ol>""", "9. a", "10. b")

        val hundred = QuestionRichContent.parse("<ol>" + "<li><p>baris</p></li>".repeat(100) + "</ol>").single()
        assertEquals((1..100).map { "$it." }, (hundred as RichNode.ItemList).items.map { it.marker })
    }

    @Test
    fun `a list inside a list keeps its own numbers or bullets, and the outer one counts on`() {
        assertShown(
            "<ul><li><p>a</p><ol><li><p>a1</p></li><li><p>a2</p></li></ol></li><li><p>b</p></li></ul>",
            "• a",
            "   1. a1",
            "   2. a2",
            "• b",
        )
        assertShown(
            "<ol><li><p>a</p><ul><li><p>x</p></li></ul></li><li><p>b</p><ol><li><p>b1</p></li></ol></li></ol>",
            "1. a",
            "   • x",
            "2. b",
            "   1. b1",
        )
    }

    @Test
    fun `a list written directly inside another one takes no number of the outer one`() {
        assertShown(
            "<ol><li>a</li><ol><li>a1</li></ol><li>b</li></ol>",
            "1. a",
            "   1. a1",
            "2. b",
        )
    }

    @Test
    fun `two lists each count from the start`() {
        assertShown(
            "<ol><li><p>a</p></li><li><p>b</p></li></ol><p>lalu</p><ol><li><p>c</p></li></ol>",
            "1. a",
            "2. b",
            "lalu",
            "1. c",
        )
    }

    @Test
    fun `a list in a quote or in a table cell keeps its numbers and the text around it`() {
        assertShown(
            "<blockquote><p>k</p><ol><li><p>a</p></li></ol><p>z</p></blockquote>",
            "k",
            "1. a",
            "z",
        )
        assertShown(
            "<table><tbody><tr><td><p>kiri</p><ol><li><p>a</p></li><li><p>b</p></li></ol></td>" +
                "<td><p>kanan</p></td></tr></tbody></table>",
            "kiri",
            "1. a",
            "2. b",
            "kanan",
        )
    }

    @Test
    fun `an item with two paragraphs is one item, and an empty one keeps its number`() {
        assertShown(
            "<ol><li><p>a</p><p>lanjutan</p></li><li><p></p></li><li><p>c</p></li></ol>",
            "1. a lanjutan",
            "2. ",
            "3. c",
        )
    }

    @Test
    fun `a list of nothing but empty items renders nothing`() {
        assertTrue(QuestionRichContent.isEmpty("<ol><li><p></p></li><li></li></ol>"))
    }

    @Test
    fun `the line break after an item goes, an underlined blank at its end stays`() {
        assertEquals("satu", QuestionRichContent.withoutLastBreak("satu\n").toString())
        assertEquals("satu", QuestionRichContent.withoutLastBreak("satu \n\t\n").toString())
        assertEquals("adalah $BLANK", QuestionRichContent.withoutLastBreak("adalah $BLANK\n").toString())
        assertEquals("adalah $BLANK", QuestionRichContent.withoutLastBreak("adalah $BLANK \n").toString())
    }

    @Test
    fun `an item or a paragraph between lists that is only an underlined blank stays`() {
        listOf("<p><u>&nbsp;&nbsp;</u></p>", "<p><u>$BLANK</u></p>", "<p><u><strong>&nbsp;</strong></u></p>")
            .forEach { blank ->
                val nodes = QuestionRichContent.parse("<ol><li>$blank</li><li>b</li></ol>$blank<ol><li>c</li></ol>")
                assertEquals(blank, listOf(RichNode.Html(blank)), (nodes[0] as RichNode.ItemList).items[0].content)
                assertEquals(blank, RichNode.Html(blank), nodes[1])
            }
        assertTrue(QuestionRichContent.isEmpty("<p><u></u>&nbsp;</p><ul><li><p>&nbsp;</p></li></ul>"))
    }

    @Test
    fun `formulas and pictures inside an item work, and the numbers after them stay right`() {
        assertShown(
            """<ol><li><p>Luas <span data-latex="x^2" data-type="inline-math"></span> cm</p></li>""" +
                """<li><p>lihat</p><img src="https://a.id/1.png" /></li><li><p>c</p></li></ol>""",
            "1. Luas",
            "   {x^2}",
            "   cm",
            "2. lihat",
            "   [https://a.id/1.png]",
            "3. c",
        )
    }

    @Test
    fun `tags are read in any case and with line breaks between them`() {
        assertShown("<OL START='3'>\n  <LI class=\"x\">a</LI>\n  <LI>b</LI>\n</OL>", "3. a", "4. b")
    }

    @Test
    fun `a list whose tags do not pair up, or with text between its items, loses nothing`() {
        listOf("<ol><li>a<li>b</ol>", "<li>a</li><p>b</p>", "<ol><li>a</li>teks<li>b</li></ol>", "<p>a</p></ol>")
            .forEach { html -> assertEquals(html, listOf(RichNode.Html(html)), QuestionRichContent.parse(html)) }
    }

    @Test
    fun `a code block keeps its lines and spaces, also inside an item`() {
        assertEquals(
            listOf(
                RichNode.Html(
                    "<p><tt>for i in x:<br>&nbsp;&nbsp;&nbsp;&nbsp;print(i)<br><br>&nbsp;a&nbsp;&nbsp;b &lt; c</tt></p>",
                ),
            ),
            QuestionRichContent.parse("<pre><code>for i in x:\n    print(i)\n\n a  b &lt; c\n</code></pre>"),
        )
        assertEquals(
            listOf(
                RichNode.ItemList(
                    listOf(RichNode.Item("1.", listOf(RichNode.Html("<p>kode</p><p><tt>a<br>&nbsp;b</tt></p>")))),
                ),
            ),
            QuestionRichContent.parse("<ol><li><p>kode</p><pre><code class='py'>a\n b</code></pre></li></ol>"),
        )
    }

    private fun assertShown(html: String, vararg lines: String) =
        assertEquals(html, lines.toList(), shown(QuestionRichContent.parse(html)))

    /** One line per node, an item's first node behind its marker and the rest indented below it. */
    private fun shown(nodes: List<RichNode>): List<String> = nodes.flatMap { node ->
        when (node) {
            is RichNode.Html -> listOf(QuestionRichContent.plainText(node.html))
            is RichNode.Image -> listOf("[${node.src}]")
            is RichNode.Formula -> listOf("{${node.latex}}")
            is RichNode.ItemList -> node.items.flatMap { item ->
                val lines = shown(item.content)
                if (item.marker.isEmpty()) {
                    lines.map { "   $it" }
                } else {
                    listOf("${item.marker} ${lines.firstOrNull().orEmpty()}") + lines.drop(1).map { "   $it" }
                }
            }
        }
    }

    private companion object {
        const val BLANK = "\u00A0\u00A0\u00A0\u00A0"
    }
}
