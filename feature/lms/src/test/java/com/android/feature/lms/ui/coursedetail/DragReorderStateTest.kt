package com.android.feature.lms.ui.coursedetail

import com.android.feature.lms.material
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val ROW = 100

/** The rows are their own keys here, each [ROW] high, so a drag by one [ROW] is one place. */
class DragReorderStateTest {

    private val state = stateOf("A", "B", "C")

    private fun stateOf(vararg rows: String) = DragReorderState(rows.toList()) { it }.apply {
        rows.forEach { measured(it, ROW) }
    }

    /** A whole gesture by [places] rows. The new order comes back from the caller, as it does on screen. */
    private fun drag(row: String, places: Int): List<String>? {
        state.start(row)
        repeat(abs(places)) { state.drag(row, if (places > 0) ROW.toFloat() else -ROW.toFloat()) }
        return state.drop(row)?.also { state.sync(it) }
    }

    @Test
    fun `a row dragged a second time starts from the order on screen`() {
        assertEquals(listOf("B", "A", "C"), drag("A", 1))
        assertEquals(listOf("B", "C", "A"), drag("C", -1))
        assertEquals(listOf("B", "A", "C"), drag("A", -1))

        assertEquals(listOf("B", "A", "C"), state.order)
    }

    @Test
    fun `many drags in a row each report exactly what is on screen`() {
        val expected = mutableListOf("A", "B", "C")
        val gestures = listOf("A" to 2, "C" to -1, "B" to 1, "A" to -2, "C" to 1, "B" to -1, "A" to 1, "C" to -2)

        gestures.forEach { (row, places) ->
            val target = (expected.indexOf(row) + places).coerceIn(0, 2)
            val before = expected.toList()
            expected.remove(row)
            expected.add(target, row)

            assertEquals("$row by $places", expected.takeIf { it != before }, drag(row, places))
            assertEquals("$row by $places", expected, state.order)
        }
    }

    @Test
    fun `a row that went to another topic does not come back with the next drag`() {
        drag("B", 1)
        state.sync(listOf("A", "C"))

        assertEquals(listOf("C", "A"), drag("A", 1))
    }

    /** The column of topics: its keys stay the same when an item moves from one topic to another (SG-760). */
    @Test
    fun `a row with new content under the same key is shown anew`() {
        val before = listOf(section("bab-1", "X", "Y"), section("bab-2", "Z"))
        val after = listOf(section("bab-1", "Y"), section("bab-2", "X", "Z"))
        val topics = DragReorderState(before) { it.id }

        topics.sync(after)

        assertEquals(after, topics.order)
    }

    @Test
    fun `an order the caller takes back after a failed save is taken back on screen`() {
        drag("A", 1)

        state.sync(listOf("A", "B", "C"))

        assertEquals(listOf("A", "B", "C"), state.order)
    }

    /** The caller may answer a drop late: its old list, still the same one, must not flash up in between. */
    @Test
    fun `a dropped row stays while the caller still passes the old list`() {
        state.start("A")
        state.drag("A", ROW.toFloat())
        state.drop("A")

        state.sync(listOf("A", "B", "C"))

        assertEquals(listOf("B", "A", "C"), state.order)
    }

    @Test
    fun `a row that is not in the list cannot be dragged`() {
        state.measured("gone", ROW)
        state.start("gone")

        assertEquals(DragStep.NONE, state.drag("gone", ROW.toFloat()))
        assertNull(state.drop("gone"))
        assertEquals(listOf("A", "B", "C"), state.order)
    }

    @Test
    fun `a refresh during a drag waits for the end and keeps the drag`() {
        state.start("A")
        state.drag("A", ROW.toFloat())

        state.sync(listOf("New", "A", "B", "C"))

        assertEquals(listOf("B", "A", "C"), state.order)
        assertEquals("A", state.draggedKey)
        assertEquals(DragStep.SWAPPED, state.drag("A", ROW.toFloat()))
        assertEquals(listOf("New", "B", "C", "A"), state.drop("A"))
    }

    @Test
    fun `a row dropped behind one that a refresh removed goes behind the one before it`() {
        state.start("A")
        repeat(2) { state.drag("A", ROW.toFloat()) }

        state.sync(listOf("A", "B", "D"))

        assertEquals(listOf("B", "A", "D"), state.drop("A"))
    }

    @Test
    fun `a row that a refresh removed while it was dragged saves nothing`() {
        state.start("A")
        state.drag("A", ROW.toFloat())
        state.sync(listOf("B", "C"))

        assertNull(state.drop("A"))
        assertEquals(listOf("B", "C"), state.order)
    }

    @Test
    fun `a row put back where it was saves nothing`() {
        state.start("A")
        state.drag("A", ROW.toFloat())
        state.drag("A", -ROW.toFloat())

        assertNull(state.drop("A"))
    }

    @Test
    fun `a lift without a move saves nothing`() {
        state.start("B")

        assertNull(state.drop("B"))
        assertEquals(listOf("A", "B", "C"), state.order)
    }

    @Test
    fun `a lift without a move saves nothing when a refresh brings a new row to the top`() {
        state.start("A")
        state.sync(listOf("New", "A", "B", "C"))

        assertNull(state.drop("A"))
        assertEquals(listOf("New", "A", "B", "C"), state.order)
    }

    @Test
    fun `a lift without a move saves nothing when a failed save is taken back meanwhile`() {
        drag("A", 1)
        state.start("B")
        state.sync(listOf("A", "B", "C"))

        assertNull(state.drop("B"))
        assertEquals(listOf("A", "B", "C"), state.order)
    }

    @Test
    fun `a row put back where it was saves nothing when a refresh came meanwhile`() {
        state.start("A")
        state.drag("A", ROW.toFloat())
        state.sync(listOf("New", "A", "B", "C"))
        state.drag("A", -ROW.toFloat())

        assertNull(state.drop("A"))
        assertEquals(listOf("New", "A", "B", "C"), state.order)
    }

    @Test
    fun `a swap takes the height of the row it passed off the offset`() {
        state.measured("B", 40)
        state.start("A")

        assertEquals(DragStep.NONE, state.drag("A", 50f))
        assertEquals(DragStep.SWAPPED, state.drag("A", 1f))
        assertEquals(11f, state.dragOffset)
    }

    @Test
    fun `past the bottom edge the row is handed off once`() {
        state.start("C")

        assertEquals(DragStep.PAST_BOTTOM, state.drag("C", ROW.toFloat()))
        assertEquals("C", state.handOff("C"))
        assertEquals(DragStep.NONE, state.drag("C", ROW.toFloat()))
        assertNull(state.handOff("C"))
        assertNull("the caller saved the move already", state.drop("C"))
    }

    @Test
    fun `past the top edge the row is handed off too`() {
        state.start("A")

        assertEquals(DragStep.PAST_TOP, state.drag("A", -ROW.toFloat()))
        assertEquals("A", state.handOff("A"))
    }

    @Test
    fun `past an edge without a topic beyond it the drag goes on`() {
        state.start("C")
        state.drag("C", ROW.toFloat())

        state.drag("C", -ROW.toFloat())
        assertEquals(DragStep.SWAPPED, state.drag("C", -ROW.toFloat()))
        assertEquals(listOf("A", "C", "B"), state.drop("C"))
    }

    @Test
    fun `a cancelled drag puts the row back`() {
        state.start("A")
        state.drag("A", ROW.toFloat())

        state.cancel("A")

        assertEquals(listOf("A", "B", "C"), state.order)
        assertNull(state.draggedKey)
    }

    @Test
    fun `a drop the caller did not keep goes back on screen`() {
        state.start("A")
        state.drag("A", ROW.toFloat())
        state.drop("A")

        state.settle()

        assertEquals(listOf("A", "B", "C"), state.order)
    }

    @Test
    fun `a second finger on another row takes over and the first one saves nothing`() {
        state.start("A")
        state.drag("A", ROW.toFloat())
        state.start("C")

        assertEquals(DragStep.NONE, state.drag("A", ROW.toFloat()))
        assertNull(state.drop("A"))
        assertEquals("C", state.draggedKey)
        assertNull("only the row that was dropped moved", state.drop("C"))
        assertEquals(listOf("A", "B", "C"), state.order)
    }

    private fun section(id: String, vararg materials: String) =
        ClassworkSection(id, id, materials.map { ClassworkItem.MaterialWork(material(it, topicId = id)) })
}
