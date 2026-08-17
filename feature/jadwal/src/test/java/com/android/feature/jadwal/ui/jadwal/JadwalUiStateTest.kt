package com.android.feature.jadwal.ui.jadwal

import com.android.feature.jadwal.scheduleEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screen's content is decided here. Nothing is filtered server-side after the first read: the
 * day tabs, the class pill and the rows underneath are all derived from one list held in state, so
 * these are the assertions that say what a reader actually sees.
 */
class JadwalUiStateTest {

    private val week = listOf(
        scheduleEntry(id = "senin-1", dayOfWeek = 1, order = 1, classId = "class-1", className = "XII IPA 1"),
        scheduleEntry(id = "senin-2", dayOfWeek = 1, order = 2, classId = "class-2", className = "XII IPA 2"),
        scheduleEntry(id = "senin-3", dayOfWeek = 1, order = 3, classId = "class-1", className = "XII IPA 1"),
        scheduleEntry(id = "selasa-1", dayOfWeek = 2, order = 1, classId = "class-1", className = "XII IPA 1"),
    )

    // ---- day tabs ----

    /**
     * One tab per day that has lessons, Senin-first with Minggu last. Minggu is 0 server-side, so
     * sorting on the raw integer would put it in front and open the timetable on it.
     */
    @Test
    fun `the day tabs are the days that have lessons, Senin first and Minggu last`() {
        val state = JadwalUiState(
            allEntries = listOf(
                scheduleEntry(id = "a", dayOfWeek = 3),
                scheduleEntry(id = "b", dayOfWeek = 0),
                scheduleEntry(id = "c", dayOfWeek = 1),
                scheduleEntry(id = "d", dayOfWeek = 3),
                scheduleEntry(id = "e", dayOfWeek = 6),
            ),
        )

        assertEquals(listOf(1, 3, 6, 0), state.availableDays)
    }

    @Test
    fun `a timetable with no rows has no tabs`() {
        assertEquals(emptyList<Int>(), JadwalUiState().availableDays)
    }

    // ---- the class filter ----

    @Test
    fun `the class list is one entry per class, sorted by name`() {
        val state = JadwalUiState(allEntries = week)

        assertEquals(
            listOf(ClassOption("class-1", "XII IPA 1"), ClassOption("class-2", "XII IPA 2")),
            state.classes,
        )
    }

    /**
     * A student's timetable is a single rombel, so the pill would offer "Semua Kelas" and the one
     * class they are already looking at — a control that cannot change anything.
     */
    @Test
    fun `the filter appears only when there is something to switch between`() {
        assertFalse(JadwalUiState().showClassFilter)
        assertFalse(JadwalUiState(allEntries = listOf(scheduleEntry())).showClassFilter)
        assertTrue(JadwalUiState(allEntries = week).showClassFilter)
    }

    @Test
    fun `the selected class is named from the data, and an unknown id names nothing`() {
        assertEquals("XII IPA 2", JadwalUiState(allEntries = week, selectedClassId = "class-2").selectedClassName)
        assertNull("Semua Kelas has no name of its own", JadwalUiState(allEntries = week).selectedClassName)
        assertNull(JadwalUiState(allEntries = week, selectedClassId = "class-9").selectedClassName)
    }

    // ---- the rows ----

    @Test
    fun `only the selected day's lessons are shown, in slot order`() {
        val state = JadwalUiState(allEntries = week, selectedDay = 1)

        assertEquals(listOf("senin-1", "senin-2", "senin-3"), state.visibleEntries.map { it.id })
    }

    @Test
    fun `a class filter narrows the day further`() {
        val state = JadwalUiState(allEntries = week, selectedDay = 1, selectedClassId = "class-1")

        assertEquals(listOf("senin-1", "senin-3"), state.visibleEntries.map { it.id })
    }

    /** Clearing the filter is "Semua Kelas", not "no class" — the day comes back whole. */
    @Test
    fun `clearing the class filter brings the whole day back`() {
        val filtered = JadwalUiState(allEntries = week, selectedDay = 1, selectedClassId = "class-2")
        assertEquals(listOf("senin-2"), filtered.visibleEntries.map { it.id })

        assertEquals(
            listOf("senin-1", "senin-2", "senin-3"),
            filtered.copy(selectedClassId = null).visibleEntries.map { it.id },
        )
    }

    /** Before the first read lands there is no day to show, so no rows either. */
    @Test
    fun `no selected day shows no rows rather than all of them`() {
        assertEquals(emptyList<Any>(), JadwalUiState(allEntries = week).visibleEntries)
    }

    // ---- the empty and error states ----

    @Test
    fun `an empty timetable is only empty once the reading is over`() {
        assertTrue(JadwalUiState().isEmpty)
        assertFalse(JadwalUiState(isLoading = true).isEmpty)
        assertFalse(JadwalUiState(error = "Masalah koneksi internet").isEmpty)
        assertFalse(JadwalUiState(allEntries = week, selectedDay = 1).isEmpty)
    }

    /** A free day is a different thing from an empty timetable, and reads differently on screen. */
    @Test
    fun `a day with no lessons is a free day, not an empty timetable`() {
        val freeDay = JadwalUiState(allEntries = week, selectedDay = 1, selectedClassId = "class-9")

        assertTrue(freeDay.isDayEmpty)
        assertFalse(freeDay.isEmpty)
        assertFalse(JadwalUiState(allEntries = week, selectedDay = 1).isDayEmpty)
        assertFalse("nothing has been read yet", JadwalUiState(isLoading = true).isDayEmpty)
    }

    /**
     * An error with rows already on screen is a failed refresh — the toast says so and the timetable
     * stays. The full-screen error is for when there is nothing else to show.
     */
    @Test
    fun `the error state takes the screen only when there is nothing on it`() {
        assertTrue(JadwalUiState(error = "Masalah koneksi internet").showError)
        assertFalse(JadwalUiState(error = "Masalah koneksi internet", allEntries = week, selectedDay = 1).showError)
        assertFalse(JadwalUiState(error = "Masalah koneksi internet", isLoading = true).showError)
        assertFalse(JadwalUiState().showError)
    }
}
