package com.android.feature.cbt.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Covers the CR-579 option shapes: formatting, an image, a KaTeX span, and combinations. */
class ExamRichContentTest {

    @Test
    fun `plain formatting stays a single html node`() {
        val nodes = ExamRichContent.parse("<p>Jawaban <strong>pertama</strong></p>")

        assertEquals(1, nodes.size)
        assertTrue(nodes[0] is ExamRichNode.Html)
    }

    @Test
    fun `image only option yields an image node and is not empty`() {
        val html = """<p><img src="https://cdn.example.com/exams/a.png" alt="Grafik"></p>"""

        val nodes = ExamRichContent.parse(html)

        assertEquals(listOf(ExamRichNode.Image("https://cdn.example.com/exams/a.png", "Grafik")), nodes)
        assertTrue(!ExamRichContent.isEmpty(html))
    }

    @Test
    fun `empty katex span still produces a formula node carrying the latex`() {
        val nodes = ExamRichContent.parse("""<span data-latex="\frac{1}{2}" class="katex"></span>""")

        assertEquals(listOf(ExamRichNode.Formula("\\frac{1}{2}")), nodes)
    }

    @Test
    fun `entities inside the latex attribute are decoded`() {
        val nodes = ExamRichContent.parse("""<span data-latex="a &lt; b &amp;&amp; c"></span>""")

        assertEquals(listOf(ExamRichNode.Formula("a < b && c")), nodes)
    }

    @Test
    fun `text image and formula keep their document order`() {
        val html = """
            <p>Hitung</p><img src="x.png"><span data-latex="x^2"></span><p>dari grafik</p>
        """.trimIndent()

        val kinds = ExamRichContent.parse(html).map { it::class.simpleName }

        assertEquals(listOf("Html", "Image", "Formula", "Html"), kinds)
    }

    @Test
    fun `whitespace only markup renders nothing`() {
        assertTrue(ExamRichContent.isEmpty("<p></p>"))
        assertTrue(ExamRichContent.isEmpty("<p>&nbsp;</p>"))
        assertTrue(ExamRichContent.isEmpty(""))
    }

    @Test
    fun `an img without a src is dropped rather than rendered broken`() {
        assertTrue(ExamRichContent.parse("<img alt=\"kosong\">").isEmpty())
    }

    @Test
    fun `plainText strips tags and collapses whitespace`() {
        assertEquals("Ibu kota Jawa Barat", ExamRichContent.plainText("<p>Ibu   kota</p><p>Jawa Barat</p>"))
    }
}
