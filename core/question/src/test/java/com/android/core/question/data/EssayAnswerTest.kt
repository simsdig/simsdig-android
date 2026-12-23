package com.android.core.question.data

import com.android.core.question.data.dto.AnswerResponseDto
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.QuestionType
import com.android.core.question.model.isAnswered
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * An essay on its way to the server and back (SG-754). The stored texts are what Core's `sanitizeRichHtml` returned for
 * them, and the web essays were written by the editor web uses.
 */
class EssayAnswerTest {

    private val gson = Gson()

    @Test
    fun `text with special characters is sent as text and comes back as typed`() {
        val sentFor = mapOf(
            "Jika a<b maka hasilnya positif" to "<p>Jika a&lt;b maka hasilnya positif</p>",
            "suhu < 30 & naik > 50, kata \"guru\"" to "<p>suhu &lt; 30 &amp; naik &gt; 50, kata \"guru\"</p>",
            "Tulis &lt; untuk tanda <" to "<p>Tulis &amp;lt; untuk tanda &lt;</p>",
            "Tag <p> dan </p> dipakai untuk paragraf" to "<p>Tag &lt;p&gt; dan &lt;/p&gt; dipakai untuk paragraf</p>",
            "<p>" to "<p>&lt;p&gt;</p>",
            "[gambar 1] 😀" to "<p>[gambar 1] 😀</p>",
        )

        sentFor.forEach { (typed, html) ->
            assertEquals(html, sent(AnswerResponse.Essay(typed)))
            assertEquals(typed, stored(html).text)
        }
    }

    @Test
    fun `every line is its own paragraph, and an empty line is kept`() {
        val sentFor = mapOf(
            "Baris 1\nBaris 2\n\nBaris 4" to "<p>Baris 1</p><p>Baris 2</p><p></p><p>Baris 4</p>",
            "Baris 1\n" to "<p>Baris 1</p><p></p>",
            "\n  menjorok  dua" to "<p></p><p>  menjorok  dua</p>",
        )

        sentFor.forEach { (typed, html) ->
            assertEquals(html, sent(AnswerResponse.Essay(typed)))
            assertEquals(typed, stored(html).text)
        }
    }

    @Test
    fun `an answer an app sent as plain text is shown as it was typed`() {
        assertEquals("suhu < 30 & naik", stored("suhu &lt; 30 &amp; naik").text)
        assertEquals("Baris 1\nBaris 2\n\nBaris 4", stored("Baris 1\nBaris 2\n\nBaris 4").text)
        val aboutTags = "Tag <p> dan </p> dipakai untuk paragraf"
        assertEquals(aboutTags, stored(aboutTags).text)
        assertEquals("Baris <br /> atau <p> x", stored("Baris <br /> atau <p> x").text)

        assertEquals(
            "<p>Tag &lt;p&gt; dan &lt;/p&gt; dipakai untuk paragraf.</p>",
            sent(stored(aboutTags).copy(text = "$aboutTags.")),
        )
    }

    @Test
    fun `an essay written on web is shown without tags`() {
        assertEquals("Judul\nAir H_2O dan 2^(10) miring tautan", stored(FORMATTED).text)
        assertEquals("Langkah:\n- satu\n- dua\n  1. dua a\n  2. dua b\nSelesai", stored(LISTS).text)
        assertEquals("baris a\nbaris b\n\nbaris c", stored(SOFT_BREAK).text)
        assertEquals("Lihat\n[gambar 1]\nLuas = [rumus: a < 3] cm\n[video 1]\n[gambar 2]\nakhir", stored(MEDIA).text)
        assertEquals("if a < b:\n    print(\"x\")\nkutip\n---\nz", stored(CODE).text)
    }

    @Test
    fun `an essay nobody edited is sent back unchanged, as when only its flag was tapped`() {
        (WEB_ESSAYS + listOf("", "<p></p>", "suhu &lt; 30", "Baris 1\nBaris 2")).forEach { html ->
            assertEquals(html, sent(stored(html)))
        }
    }

    @Test
    fun `typing a new line keeps everything written on web`() {
        WEB_ESSAYS.forEach { html ->
            val essay = stored(html)

            assertEquals("$html<p>Tambahan a&lt;b</p>", sent(essay.copy(text = essay.text + "\nTambahan a<b")))
            assertEquals("<p>Awal</p>$html", sent(essay.copy(text = "Awal\n" + essay.text)))
        }
    }

    @Test
    fun `only the block that was edited turns plain`() {
        val lists = stored(LISTS)
        assertEquals(
            LISTS.replace("Langkah:", "Langkah kerja:").replace("Selesai", "Selesai."),
            sent(lists.copy(text = lists.text.replace("Langkah:", "Langkah kerja:") + ".")),
        )
        assertEquals(
            "<p>Langkah:</p><p>- satu</p><p>- tiga</p><p>  1. dua a</p><p>  2. dua b</p><p>Selesai</p>",
            sent(lists.copy(text = lists.text.replace("- dua", "- tiga"))),
        )
    }

    @Test
    fun `a line that moved an empty line still keeps the formatting below it`() {
        val html = "<p>a</p><p></p><p><strong>b</strong></p>"

        assertEquals("<p>a</p><p><strong>b</strong></p><p></p><p>c</p>", sent(stored(html).copy(text = "a\nb\n\nc")))
    }

    @Test
    fun `a picture and a formula survive an edit of their own line, and go when their label is deleted`() {
        val essay = stored(MEDIA)

        assertEquals(
            MEDIA.replace("Luas = ", "Luasnya = ").replace(" cm</p>", " cm&lt;m</p>"),
            sent(essay.copy(text = essay.text.replace("Luas", "Luasnya").replace("] cm", "] cm<m"))),
        )
        assertEquals(
            MEDIA.replace(PICTURE_1, ""),
            sent(essay.copy(text = essay.text.replace("[gambar 1]\n", ""))),
        )
    }

    @Test
    fun `text typed next to a video goes into its own paragraph`() {
        val video = MEDIA.substring(MEDIA.indexOf("<div"), MEDIA.indexOf("</div>") + "</div>".length)
        val essay = stored(MEDIA)

        val html = sent(essay.copy(text = essay.text.replace("[video 1]", "a[video 1]b")))!!

        assertEquals(MEDIA.replace(video, "<p>a</p>$video<p>b</p>"), html)
        assertEquals(essay.text.replace("[video 1]", "a\n[video 1]\nb"), stored(html).text)
    }

    @Test
    fun `an emptied essay is sent empty`() {
        assertEquals("", sent(stored(LISTS).copy(text = "")))
        assertEquals("", sent(AnswerResponse.Essay("")))
    }

    @Test
    fun `answered goes by what the student sees`() {
        assertFalse(stored("<p></p><p> </p><p></p>").isAnswered(ESSAY_QUESTION))
        assertFalse(stored("").isAnswered(ESSAY_QUESTION))
        assertTrue(stored(PICTURE_1).isAnswered(ESSAY_QUESTION))
        assertTrue(stored("<p>&lt;</p>").isAnswered(ESSAY_QUESTION))
    }

    @Test
    fun `short answer and fill in the blank stay plain text, which is what they are graded on`() {
        val typed = "a<b & \"c\""

        val short = AnswerResponse.ShortAnswer(typed)
        assertEquals(typed, QuestionMappers.toAnswerResponseDto(short).text)
        val stored = AnswerResponseDto(text = typed)
        assertEquals(short, QuestionMappers.toAnswerResponse(QuestionType.SHORT_ANSWER, stored))

        val blanks = AnswerResponse.FillBlank(mapOf("1" to typed))
        val sent = QuestionMappers.toAnswerResponseDto(blanks)
        assertEquals(typed, sent.blanks!!.single().text)
        assertEquals(blanks, QuestionMappers.toAnswerResponse(QuestionType.FILL_BLANK, sent))
    }

    private fun sent(essay: AnswerResponse.Essay): String? = QuestionMappers.toAnswerResponseDto(essay).text

    private fun stored(html: String): AnswerResponse.Essay {
        val json = gson.toJson(mapOf("text" to html))
        return QuestionMappers.toAnswerResponse(
            QuestionType.ESSAY,
            gson.fromJson(json, AnswerResponseDto::class.java),
        ) as AnswerResponse.Essay
    }

    private companion object {
        val ESSAY_QUESTION = Question(id = "q-1", order = 1, type = QuestionType.ESSAY, text = "Jelaskan")

        const val FORMATTED = "<h2>Judul</h2><p style=\"text-align:center\">Air <strong>H<sub>2</sub>O</strong> dan " +
            "2<sup>10</sup> <em>miring</em> <a target=\"_blank\" rel=\"noopener noreferrer nofollow\" " +
            "href=\"https://a.id/x?a=1&amp;b=2\">tautan</a></p>"
        const val LISTS = "<p>Langkah:</p><ul><li><p>satu</p></li><li><p>dua</p>" +
            "<ol><li><p>dua a</p></li><li><p>dua b</p></li></ol></li></ul><p>Selesai</p>"
        const val SOFT_BREAK = "<p>baris a<br />baris b</p><p></p><p>baris c</p>"
        const val PICTURE_1 = "<img src=\"https://cdn.example.com/s/1.png\" alt=\"x\" />"
        const val MEDIA = "<p>Lihat</p>$PICTURE_1" +
            "<p>Luas = <span data-latex=\"a &lt; 3\" data-type=\"inline-math\"></span> cm</p>" +
            "<div data-youtube-video><iframe width=\"640\" height=\"480\" allowfullscreen=\"true\" " +
            "src=\"https://www.youtube-nocookie.com/embed/x?rel=1\"></iframe></div>" +
            "<img src=\"https://cdn.example.com/s/2.png\" /><p>akhir</p>"
        const val CODE = "<pre><code class=\"language-py\">if a &lt; b:\n    print(\"x\")</code></pre>" +
            "<blockquote><p>kutip</p></blockquote><hr /><p>z</p>"
        val WEB_ESSAYS = listOf(FORMATTED, LISTS, SOFT_BREAK, MEDIA, CODE)
    }
}
