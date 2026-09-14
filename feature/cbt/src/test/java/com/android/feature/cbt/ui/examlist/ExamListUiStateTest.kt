package com.android.feature.cbt.ui.examlist

import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.exam
import com.android.feature.cbt.examAttemptSummary
import com.android.feature.cbt.ui.components.ExamColors
import com.android.feature.cbt.ui.components.ExamListSection
import com.android.feature.cbt.ui.components.examListSection
import com.android.feature.cbt.ui.components.examStatusVisual
import com.android.feature.cbt.ui.components.listSection
import com.android.feature.cbt.ui.components.statusVisual
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * The roster's triage: which pill an exam wears, which bucket it lands in, and in what order.
 *
 * The rule is that the student's own attempt overrides the exam's `displayStatus` — a student who
 * already started an ONGOING exam should see their attempt's state, not "sedang berlangsung". The
 * one exception is IN_PROGRESS on a FINISHED exam: the backend never auto-transitions a stuck
 * attempt once the window closes, it only stops accepting answers, so that pair means the student
 * ran out of time rather than that work is still going on. Both the pill and the bucket carve out
 * exactly that pair, and this file is what keeps them carving out the *same* pair.
 */
class ExamListUiStateTest {

    private val morning = LocalDateTime.of(2026, 7, 21, 8, 0)
    private val noon = LocalDateTime.of(2026, 7, 21, 12, 0)
    private val evening = LocalDateTime.of(2026, 7, 21, 18, 0)

    // ---- the pill ------------------------------------------------------------------------------

    @Test
    fun `an exam with no attempt wears its own status`() {
        assertEquals("Belum tersedia", examStatusVisual(ExamDisplayStatus.NOT_STARTED, null).label)
        assertEquals("Terjadwal", examStatusVisual(ExamDisplayStatus.SCHEDULED, null).label)
        assertEquals("Belum dikerjakan", examStatusVisual(ExamDisplayStatus.ONGOING, null).label)
        assertEquals("Berakhir", examStatusVisual(ExamDisplayStatus.FINISHED, null).label)
    }

    @Test
    fun `an attempt of the student's own overrides the exam's status`() {
        assertEquals(
            "Sedang dikerjakan",
            examStatusVisual(ExamDisplayStatus.ONGOING, ExamAttemptStatus.IN_PROGRESS).label,
        )
        assertEquals(
            "Menunggu penilaian",
            examStatusVisual(ExamDisplayStatus.ONGOING, ExamAttemptStatus.SUBMITTED).label,
        )
        assertEquals(
            "Selesai dinilai",
            examStatusVisual(ExamDisplayStatus.ONGOING, ExamAttemptStatus.GRADED).label,
        )
        assertEquals("Terkunci", examStatusVisual(ExamDisplayStatus.ONGOING, ExamAttemptStatus.LOCKED).label)
    }

    @Test
    fun `an unsubmitted attempt on a finished exam reads as time having run out`() {
        val expired = examStatusVisual(ExamDisplayStatus.FINISHED, ExamAttemptStatus.IN_PROGRESS)

        assertEquals("Waktu habis", expired.label)
        assertEquals(ExamColors.Warning, expired.color)
    }

    @Test
    fun `the other three attempt statuses read the same whether or not the window closed`() {
        listOf(ExamAttemptStatus.SUBMITTED, ExamAttemptStatus.GRADED, ExamAttemptStatus.LOCKED)
            .forEach { status ->
                assertEquals(
                    status.name,
                    examStatusVisual(ExamDisplayStatus.ONGOING, status).label,
                    examStatusVisual(ExamDisplayStatus.FINISHED, status).label,
                )
            }
    }

    @Test
    fun `the exam's own pill goes through the same primitive`() {
        val card = exam(
            displayStatus = ExamDisplayStatus.FINISHED,
            attempt = examAttemptSummary(status = ExamAttemptStatus.IN_PROGRESS),
        )

        assertEquals(
            examStatusVisual(ExamDisplayStatus.FINISHED, ExamAttemptStatus.IN_PROGRESS).label,
            card.statusVisual().label,
        )
    }

    // ---- the bucket ----------------------------------------------------------------------------

    @Test
    fun `an exam with no attempt is bucketed by its own status`() {
        assertEquals(ExamListSection.SCHEDULED, examListSection(ExamDisplayStatus.NOT_STARTED, null))
        assertEquals(ExamListSection.SCHEDULED, examListSection(ExamDisplayStatus.SCHEDULED, null))
        assertEquals(ExamListSection.ACTION_NEEDED, examListSection(ExamDisplayStatus.ONGOING, null))
        assertEquals(ExamListSection.DONE, examListSection(ExamDisplayStatus.FINISHED, null))
    }

    @Test
    fun `an in-progress attempt needs action, unless the window already closed`() {
        assertEquals(
            ExamListSection.ACTION_NEEDED,
            examListSection(ExamDisplayStatus.ONGOING, ExamAttemptStatus.IN_PROGRESS),
        )
        assertEquals(
            "the same pair the pill carves out",
            ExamListSection.DONE,
            examListSection(ExamDisplayStatus.FINISHED, ExamAttemptStatus.IN_PROGRESS),
        )
    }

    @Test
    fun `a finished attempt is done whatever the exam says`() {
        listOf(ExamAttemptStatus.SUBMITTED, ExamAttemptStatus.GRADED, ExamAttemptStatus.LOCKED)
            .forEach { status ->
                ExamDisplayStatus.entries.forEach { displayStatus ->
                    assertEquals(
                        "$status on $displayStatus",
                        ExamListSection.DONE,
                        examListSection(displayStatus, status),
                    )
                }
            }
    }

    @Test
    fun `the exam's own bucket goes through the same primitive`() {
        val card = exam(displayStatus = ExamDisplayStatus.SCHEDULED, attempt = null)

        assertEquals(ExamListSection.SCHEDULED, card.listSection())
    }

    // ---- grouping and ordering ---------------------------------------------------------------------

    @Test
    fun `buckets come out action-needed first and empty ones are dropped`() {
        val state = ExamListUiState(
            exams = listOf(
                exam(id = "done", displayStatus = ExamDisplayStatus.FINISHED),
                exam(id = "todo", displayStatus = ExamDisplayStatus.ONGOING),
            ),
        )

        assertEquals(
            listOf(ExamListSection.ACTION_NEEDED, ExamListSection.DONE),
            state.groupedExams.map { it.first },
        )
        assertEquals(listOf("todo"), state.groupedExams.first().second.map { it.id })
    }

    @Test
    fun `what needs doing is ordered by what closes soonest`() {
        val state = ExamListUiState(
            exams = listOf(
                exam(id = "late", displayStatus = ExamDisplayStatus.ONGOING, dueAt = evening),
                exam(id = "soon", displayStatus = ExamDisplayStatus.ONGOING, dueAt = noon),
            ),
        )

        assertEquals(listOf("soon", "late"), state.groupedExams.single().second.map { it.id })
    }

    @Test
    fun `what is coming up is ordered by what opens next`() {
        val state = ExamListUiState(
            exams = listOf(
                exam(id = "later", displayStatus = ExamDisplayStatus.SCHEDULED, openAt = evening),
                exam(id = "next", displayStatus = ExamDisplayStatus.SCHEDULED, openAt = morning),
            ),
        )

        assertEquals(listOf("next", "later"), state.groupedExams.single().second.map { it.id })
    }

    @Test
    fun `what is finished is ordered by what was handed in most recently`() {
        val state = ExamListUiState(
            exams = listOf(
                exam(
                    id = "older",
                    displayStatus = ExamDisplayStatus.FINISHED,
                    attempt = examAttemptSummary(status = ExamAttemptStatus.GRADED, submittedAt = morning),
                ),
                exam(
                    id = "newer",
                    displayStatus = ExamDisplayStatus.FINISHED,
                    attempt = examAttemptSummary(status = ExamAttemptStatus.GRADED, submittedAt = evening),
                ),
            ),
        )

        assertEquals(listOf("newer", "older"), state.groupedExams.single().second.map { it.id })
    }

    /** An unscheduled exam has no clock to sort by, so it goes last in either direction. */
    @Test
    fun `an unscheduled exam sorts to the end of whichever bucket it lands in`() {
        val actionNeeded = ExamListUiState(
            exams = listOf(
                exam(id = "untimed", displayStatus = ExamDisplayStatus.ONGOING, dueAt = null, isScheduled = false),
                exam(id = "timed", displayStatus = ExamDisplayStatus.ONGOING, dueAt = evening),
            ),
        )
        assertEquals(listOf("timed", "untimed"), actionNeeded.groupedExams.single().second.map { it.id })

        val scheduled = ExamListUiState(
            exams = listOf(
                exam(id = "untimed", displayStatus = ExamDisplayStatus.SCHEDULED, openAt = null, isScheduled = false),
                exam(id = "timed", displayStatus = ExamDisplayStatus.SCHEDULED, openAt = evening),
            ),
        )
        assertEquals(listOf("timed", "untimed"), scheduled.groupedExams.single().second.map { it.id })
    }

    @Test
    fun `a finished exam never handed in falls back to when it closed`() {
        val state = ExamListUiState(
            exams = listOf(
                exam(id = "never-opened", displayStatus = ExamDisplayStatus.FINISHED, dueAt = morning, attempt = null),
                exam(
                    id = "handed-in",
                    displayStatus = ExamDisplayStatus.FINISHED,
                    dueAt = morning,
                    attempt = examAttemptSummary(status = ExamAttemptStatus.GRADED, submittedAt = evening),
                ),
                exam(
                    id = "no-dates-at-all",
                    displayStatus = ExamDisplayStatus.FINISHED,
                    dueAt = null,
                    attempt = null,
                ),
            ),
        )

        assertEquals(
            listOf("handed-in", "never-opened", "no-dates-at-all"),
            state.groupedExams.single().second.map { it.id },
        )
    }

    // ---- the search box ------------------------------------------------------------------------

    @Test
    fun `the search matches the title, the subject and the teacher, ignoring case`() {
        val state = ExamListUiState(
            exams = listOf(
                exam(id = "by-title", title = "Ulangan Fisika", subjectName = "IPA", ownerName = "Budi"),
                exam(id = "by-subject", title = "Latihan", subjectName = "Fisika Dasar", ownerName = "Budi"),
                exam(id = "by-owner", title = "Latihan", subjectName = "IPA", ownerName = "Fisikawan Andi"),
                exam(id = "no-match", title = "Latihan", subjectName = "IPA", ownerName = "Budi"),
            ),
        )

        val hits = state.copy(query = "fIsIkA").groupedExams.flatMap { it.second }.map { it.id }

        assertEquals(setOf("by-title", "by-subject", "by-owner"), hits.toSet())
    }

    @Test
    fun `a query padded with spaces still matches`() {
        val state = ExamListUiState(exams = listOf(exam(title = "Ulangan Fisika")), query = "  fisika  ")

        assertEquals(1, state.groupedExams.flatMap { it.second }.size)
    }

    @Test
    fun `bucket headers are dropped while searching, since the hits are one short list`() {
        val state = ExamListUiState(exams = listOf(exam()))

        assertTrue(state.showSectionHeaders)
        assertFalse(state.copy(query = "fisika").showSectionHeaders)
    }

    // ---- the three dead ends -------------------------------------------------------------------

    @Test
    fun `an empty roster is the empty state`() {
        val empty = ExamListUiState(exams = emptyList())

        assertTrue(empty.isEmpty)
        assertFalse(empty.showError)
        assertFalse(empty.showNoMatches)
    }

    @Test
    fun `nothing claims a dead end while the first load is still running`() {
        val loading = ExamListUiState(isLoading = true)

        assertFalse(loading.isEmpty)
        assertFalse(loading.showError)
        assertFalse(loading.showNoMatches)
    }

    @Test
    fun `an error with nothing on screen is the full error state`() {
        val failed = ExamListUiState(error = "Masalah koneksi internet", exams = emptyList())

        assertTrue(failed.showError)
        assertFalse("an error is not an empty roster", failed.isEmpty)
    }

    @Test
    fun `an error over rows already on screen is not a full error state`() {
        val failed = ExamListUiState(error = "Masalah koneksi internet", exams = listOf(exam()))

        assertFalse(failed.showError)
        assertFalse(failed.isEmpty)
    }

    /** A different dead end from an empty roster, and one the student can fix themselves. */
    @Test
    fun `a search that hides everything is its own dead end`() {
        val state = ExamListUiState(exams = listOf(exam(title = "Ulangan Fisika")), query = "kimia")

        assertTrue(state.showNoMatches)
        assertFalse(state.isEmpty)
        assertFalse(state.showError)
    }

    @Test
    fun `a search that finds something is no dead end at all`() {
        val state = ExamListUiState(exams = listOf(exam(title = "Ulangan Fisika")), query = "fisika")

        assertFalse(state.showNoMatches)
    }
}
