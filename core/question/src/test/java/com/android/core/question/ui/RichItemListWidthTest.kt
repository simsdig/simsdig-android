package com.android.core.question.ui

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The width the text of an item keeps in lists inside lists (SG-767). One pixel is one dp here. */
class RichItemListWidthTest {

    /** What the page leaves for a list: a lesson, a question in an exam, a chosen answer option in an exam. */
    private val pages = mapOf("lesson" to 72, "question" to 80, "answer option" to 166)

    /** The marker widths of "•", "3.", "10." and "100." at 16 sp. */
    private val markers = listOf(9, 15, 22, 32)

    @Test
    fun `the text of an item is never narrower than the minimum, at any depth`() {
        forEachPage { name, page, density ->
            val minimum = with(density) { minItemTextWidth() }
            markers.forEach { marker ->
                listOf(20, 60).forEach { levels ->
                    val widths = textWidths(page, List(levels) { marker }, density)
                    assertTrue("$name, marker $marker: $widths, minimum $minimum", widths.all { it >= minimum })
                }
            }
            val mixed = textWidths(page, List(60) { markers[it % markers.size] }, density)
            assertTrue("$name, mixed markers: $mixed, minimum $minimum", mixed.all { it >= minimum })
        }
    }

    @Test
    fun `five levels at the normal font size are indented in full on a phone`() {
        val density = Density(density = 1f, fontScale = 1f)
        pages.forEach { (name, used) ->
            listOf(9, 15, 22).forEach { marker ->
                val page = 411 - used
                val expected = (1..5).map { level -> page - level * (marker + 8) }
                assertEquals("$name, marker $marker", expected, textWidths(page, List(5) { marker }, density))
            }
        }
    }

    @Test
    fun `the minimum follows the font size`() {
        assertEquals(80, Density(density = 1f, fontScale = 1f).minItemTextWidth())
        assertEquals(240, Density(density = 3f, fontScale = 1f).minItemTextWidth())
        assertTrue(Density(density = 1f, fontScale = 2f).minItemTextWidth() >= 130)
    }

    @Test
    fun `a list on a page that is narrower than the minimum itself takes all of it`() {
        assertEquals(60, itemTextWidth(width = 60, indent = 23, minimum = 80))
    }

    private fun forEachPage(check: (name: String, page: Int, density: Density) -> Unit) =
        pages.forEach { (name, used) ->
            listOf(411, 320).forEach { screen ->
                listOf(1f, 2f).forEach { fontScale ->
                    check("$name, $screen dp, font $fontScale", screen - used, Density(density = 1f, fontScale = fontScale))
                }
            }
        }

    /** The width of the text at every level, each list standing in an item of the one before. */
    private fun textWidths(page: Int, markers: List<Int>, density: Density): List<Int> = with(density) {
        val fontSize = 16.sp.toPx() / 16.dp.toPx()
        markers.runningFold(page) { width, marker ->
            itemTextWidth(width, (marker * fontSize).toInt() + 8.dp.roundToPx(), minItemTextWidth())
        }.drop(1)
    }
}
