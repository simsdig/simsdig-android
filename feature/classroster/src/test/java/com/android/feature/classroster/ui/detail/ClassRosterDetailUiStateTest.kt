package com.android.feature.classroster.ui.detail

import com.android.feature.classroster.availableStudent
import com.android.feature.classroster.classDetail
import com.android.feature.classroster.rosterStudent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three states the roster body can be in are decided here, not in the Composable, and two of
 * them look alike from the outside: a class that genuinely has no students, and a class that failed
 * to load. Getting them confused shows an admin "belum ada siswa" over a permission refusal.
 */
class ClassRosterDetailUiStateTest {

    @Test
    fun `nothing is empty or in error while the first read is still running`() {
        val state = ClassRosterDetailUiState(loading = true)

        assertFalse(state.isEmpty)
        assertFalse(state.showError)
    }

    @Test
    fun `a class that loaded with no students is empty, not in error`() {
        val state = ClassRosterDetailUiState(classDetail = classDetail(students = emptyList()))

        assertTrue(state.isEmpty)
        assertFalse(state.showError)
        assertEquals(emptyList<Any>(), state.students)
    }

    @Test
    fun `a class that never loaded is in error, not empty`() {
        val state = ClassRosterDetailUiState(error = "Anda tidak memiliki akses (E-100005)")

        assertTrue(state.showError)
        assertFalse(state.isEmpty)
    }

    /**
     * A failed refresh keeps the roster that is already on screen; replacing it with a full-screen
     * error would throw away rows the admin can still act on.
     */
    @Test
    fun `a failed refresh over a loaded class is not a full-screen error`() {
        val state = ClassRosterDetailUiState(
            classDetail = classDetail(students = listOf(rosterStudent("s1"))),
            error = "Masalah koneksi internet",
        )

        assertFalse(state.showError)
        assertFalse(state.isEmpty)
        assertEquals(listOf("s1"), state.students.map { it.id })
    }

    @Test
    fun `hasSelection follows the roster selection alone`() {
        assertFalse(ClassRosterDetailUiState().hasSelection)
        assertTrue(ClassRosterDetailUiState(selectedStudentIds = setOf("s1")).hasSelection)
        assertFalse(
            "the assign sheet's own ticks must not arm the move and unassign actions",
            ClassRosterDetailUiState(selectedAvailableStudentIds = setOf("a1")).hasSelection,
        )
    }

    // ---- the assign sheet's client-side filter ----

    private val sheet = ClassRosterDetailUiState(
        availableStudents = listOf(
            availableStudent("a1", name = "Budi Santoso", nisn = "0051111111", nipd = "1201"),
            availableStudent("a2", name = "Citra Dewi", nisn = "0052222222", nipd = "1202"),
            availableStudent("a3", name = "budiman", nisn = "0053333333", nipd = "1203"),
        ),
    )

    @Test
    fun `an empty query shows everything that was fetched`() {
        assertEquals(3, sheet.visibleAvailableStudents.size)
        assertEquals(3, sheet.copy(availableStudentsQuery = "   ").visibleAvailableStudents.size)
    }

    @Test
    fun `the name match ignores case and matches anywhere in the name`() {
        assertEquals(
            listOf("a1", "a3"),
            sheet.copy(availableStudentsQuery = "BUDI").visibleAvailableStudents.map { it.id },
        )
        assertEquals(
            listOf("a2"),
            sheet.copy(availableStudentsQuery = "dewi").visibleAvailableStudents.map { it.id },
        )
    }

    /** The server's own `search` matches names only, which is the reason this filter exists at all. */
    @Test
    fun `NISN and NIPD are searchable even though the server cannot search them`() {
        assertEquals(listOf("a2"), sheet.copy(availableStudentsQuery = "0052222222").visibleAvailableStudents.map { it.id })
        assertEquals(listOf("a3"), sheet.copy(availableStudentsQuery = "1203").visibleAvailableStudents.map { it.id })
    }

    @Test
    fun `surrounding whitespace is trimmed off the query`() {
        assertEquals(listOf("a2"), sheet.copy(availableStudentsQuery = "  Citra  ").visibleAvailableStudents.map { it.id })
    }

    @Test
    fun `a query that matches nobody yields an empty list rather than the full one`() {
        assertEquals(emptyList<Any>(), sheet.copy(availableStudentsQuery = "Zulkarnain").visibleAvailableStudents)
    }
}
