package com.android.feature.roombooking.ui.create

import com.android.feature.roombooking.room
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `canSubmit` — the single predicate the "Ajukan" button is enabled on.
 *
 * It is a completeness check, not a validity one: it wants a room and five non-blank fields, and it
 * does not look at the `*Error` fields at all. So a form `submit()` has already rejected — a date in
 * the past, an end time before the start — keeps its button enabled and can be tapped again, which
 * is exactly what re-runs the validation and re-shows the messages. Pinned as behaviour, not filed
 * as an oversight: this ticket changes no production code.
 */
class RoomBookingCreateUiStateTest {

    private fun filled(
        submitting: Boolean = false,
        startDate: String = "2026-08-03",
        startTime: String = "08:00",
        endDate: String = "2026-08-03",
        endTime: String = "10:00",
        purpose: String = "Rapat OSIS",
    ) = RoomBookingCreateUiState(
        rooms = listOf(room()),
        selectedRoom = room(),
        startDate = startDate,
        startTime = startTime,
        endDate = endDate,
        endTime = endTime,
        purpose = purpose,
        submitting = submitting,
    )

    @Test
    fun `a complete form offers the button`() {
        assertTrue(filled().canSubmit)
    }

    @Test
    fun `a fresh form does not`() {
        assertFalse(RoomBookingCreateUiState().canSubmit)
    }

    @Test
    fun `no room means no button, even with every field typed`() {
        assertFalse(filled().copy(selectedRoom = null).canSubmit)
    }

    @Test
    fun `each of the five fields is required on its own`() {
        assertFalse("start date", filled(startDate = "").canSubmit)
        assertFalse("start time", filled(startTime = "").canSubmit)
        assertFalse("end date", filled(endDate = "").canSubmit)
        assertFalse("end time", filled(endTime = "").canSubmit)
        assertFalse("purpose", filled(purpose = "").canSubmit)
    }

    /** Blank is blank: a purpose of spaces is refused here as well as in `submit()`. */
    @Test
    fun `whitespace does not count as filled in`() {
        assertFalse(filled(purpose = "    ").canSubmit)
        assertFalse(filled(startDate = "  ").canSubmit)
    }

    @Test
    fun `a request already in flight takes the button away`() {
        assertFalse(filled(submitting = true).canSubmit)
    }

    /**
     * The messages `submit()` writes have no effect on the button. That is what lets a reader fix one
     * field and tap again, and it is also why every validation rule has to be re-checked inside
     * `submit()` rather than trusted to the button.
     */
    @Test
    fun `a form covered in validation messages still offers the button`() {
        val rejected = filled().copy(
            roomError = "Pilih ruangan",
            startDateError = "Tanggal mulai sudah lewat",
            startTimeError = "Waktu mulai sudah lewat",
            endDateError = "Tidak boleh sebelum tanggal mulai",
            endTimeError = "Harus setelah jam mulai",
            purposeError = "Isi keperluan peminjaman",
        )

        assertTrue(rejected.canSubmit)
    }

    /** Nor does a failed room load, as long as one room did make it into the dropdown. */
    @Test
    fun `a load error left over from a retry does not disable the button`() {
        assertTrue(filled().copy(loadError = "Masalah koneksi internet").canSubmit)
    }
}
