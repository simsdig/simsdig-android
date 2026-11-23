package com.android.feature.letter.ui.request.form

import com.android.feature.letter.domain.model.request.FieldKind
import com.android.feature.letter.domain.model.request.Hours
import com.android.feature.letter.domain.model.request.RequestFieldValue
import com.android.feature.letter.domain.model.request.RevisionItem
import com.android.feature.letter.goodConductType
import com.android.feature.letter.requestField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RequestFormMapperTest {

    private val type = goodConductType().copy(
        fields = listOf(
            requestField("purpose", label = "Tujuan Surat"),
            requestField("copies", FieldKind.NUMBER, required = false),
            requestField("born", FieldKind.DATE, required = false),
            requestField("izin", FieldKind.DATE_RANGE, label = "Tanggal Izin", required = false),
            requestField("at", FieldKind.TIME, required = false),
            requestField("note", FieldKind.TEXTAREA, required = false),
        ),
    )

    @Test
    fun `answers become typed values and blank optional ones are left out`() {
        val state = RequestFormState(
            type = type,
            answers = mapOf(
                "purpose" to " Beasiswa ", "copies" to "3", "born" to "2010-05-01",
                rangeStartKey("izin") to "2026-09-01", rangeEndKey("izin") to "2026-09-03",
                "at" to "08:30", "note" to "",
            ),
        )

        assertEquals(
            mapOf(
                "purpose" to RequestFieldValue.Text("Beasiswa"),
                "copies" to RequestFieldValue.Number(3),
                "born" to RequestFieldValue.Date(LocalDate.of(2010, 5, 1)),
                "izin" to RequestFieldValue.DateRange(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 3)),
                "at" to RequestFieldValue.Time("08:30"),
            ),
            state.toFieldValues(),
        )
    }

    @Test
    fun `stored answers prefill the raw inputs and round-trip`() {
        val values = mapOf(
            "purpose" to RequestFieldValue.Text("Beasiswa"),
            "copies" to RequestFieldValue.Number(2),
            "izin" to RequestFieldValue.DateRange(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 3)),
        )

        val answers = answersFrom(type, values)

        assertEquals("2", answers["copies"])
        assertEquals("2026-09-01", answers[rangeStartKey("izin")])
        assertEquals(values, RequestFormState(type = type, answers = answers).toFieldValues())
    }

    @Test
    fun `hours go out only for a dated type that turned them on`() {
        val dated = RequestFormState(type = com.android.feature.letter.dispensationType(), useHours = true, startTime = "07:00", endTime = "09:00")
        assertEquals(Hours("07:00", "09:00"), dated.toHours())
        assertNull(dated.copy(useHours = false).toHours())
        assertNull(RequestFormState(type = type, useHours = true, startTime = "07:00", endTime = "09:00").toHours())
    }

    @Test
    fun `a blank subject falls back to the type name`() {
        assertEquals(type.name, RequestFormState(type = type, subject = " ").subjectOrDefault())
        assertEquals("Judul saya", RequestFormState(type = type, subject = " Judul saya ").subjectOrDefault())
    }

    @Test
    fun `dates are stamped at midnight Z and blank stays blank`() {
        assertEquals("2026-09-01T00:00:00.000Z", isoDate("2026-09-01"))
        assertEquals("", isoDate(""))
    }

    @Test
    fun `TU items are matched to fields and requirements by label, ignoring case and spaces`() {
        val notes = inlineRevisionNotes(
            type,
            listOf(
                RevisionItem(" tujuan surat ", "Terlalu singkat"),
                RevisionItem("KTP ORANG TUA", "Buram"),
                RevisionItem("Keperluan", "Perjelas"),
                RevisionItem("Tanda tangan", "Tidak ada di form"),
            ),
        )

        assertEquals(
            mapOf("purpose" to "Terlalu singkat", FormKeys.upload("ktp") to "Buram", FormKeys.REASON to "Perjelas"),
            notes,
        )
    }
}
