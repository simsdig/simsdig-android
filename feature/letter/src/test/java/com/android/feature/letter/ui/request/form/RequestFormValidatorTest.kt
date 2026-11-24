package com.android.feature.letter.ui.request.form

import com.android.core.common.FieldError
import com.android.feature.letter.alumniType
import com.android.feature.letter.dispensationType
import com.android.feature.letter.domain.model.request.FieldKind
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.goodConductType
import com.android.feature.letter.requestField
import com.android.feature.letter.reviewType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestFormValidatorTest {

    private fun typeWith(vararg fields: com.android.feature.letter.domain.model.request.RequestField) =
        goodConductType().copy(fields = fields.toList(), uploadRequirements = emptyList())

    private fun state(
        type: RequestType? = goodConductType(),
        reason: String = "Melamar beasiswa",
        answers: Map<String, String> = mapOf("purpose" to "Beasiswa"),
        attachments: List<FormAttachment> = listOf(FormAttachment("ktp.pdf", "k1", "DOCUMENT", "ktp")),
    ) = RequestFormState(type = type, reason = reason, answers = answers, attachments = attachments)

    private fun errorsOf(state: RequestFormState) = RequestFormValidator.validate(state)

    @Test
    fun `a REVIEW type needs at least one attachment even with no upload requirement`() {
        val none = state(type = reviewType(), answers = emptyMap(), attachments = emptyList())
        assertEquals("Lampiran wajib diunggah", errorsOf(none)[FormKeys.ATTACHMENTS])

        val withFile = none.copy(attachments = listOf(FormAttachment("a.pdf", "k1", "DOCUMENT")))
        assertTrue(errorsOf(withFile).isEmpty())
    }

    @Test
    fun `only a type with a legacy kind or an older letter names people`() {
        assertTrue(RequestFormState(type = null).namesPeople)
        assertTrue(RequestFormState(type = dispensationType()).namesPeople)
        assertTrue(RequestFormState(type = reviewType()).namesPeople)
        assertTrue(!RequestFormState(type = goodConductType()).namesPeople)
    }

    @Test
    fun `a complete form has no errors`() {
        assertTrue(errorsOf(state()).isEmpty())
    }

    @Test
    fun `reason is required and at most 1000 characters`() {
        assertEquals("Keperluan wajib diisi", errorsOf(state(reason = "  "))[FormKeys.REASON])
        assertNull(errorsOf(state(reason = "a".repeat(1000)))[FormKeys.REASON])
        assertEquals("Keperluan maksimal 1000 karakter", errorsOf(state(reason = "a".repeat(1001)))[FormKeys.REASON])
    }

    @Test
    fun `subject is optional on a typed request but 3 to 255 when given`() {
        assertNull(errorsOf(state().copy(subject = ""))[FormKeys.SUBJECT])
        assertEquals("Judul minimal 3 karakter", errorsOf(state().copy(subject = "ab"))[FormKeys.SUBJECT])
        assertNull(errorsOf(state().copy(subject = "abc"))[FormKeys.SUBJECT])
        assertEquals("Judul maksimal 255 karakter", errorsOf(state().copy(subject = "a".repeat(256)))[FormKeys.SUBJECT])
    }

    @Test
    fun `subject is required on a letter of the older contract`() {
        val legacy = state(type = null)
        assertEquals("Judul wajib diisi", errorsOf(legacy)[FormKeys.SUBJECT])
        assertNull(errorsOf(legacy.copy(subject = "Izin"))[FormKeys.SUBJECT])
    }

    @Test
    fun `a required field must be filled and an optional one may be empty`() {
        val errors = errorsOf(state(answers = emptyMap()))
        assertEquals("Tujuan Surat wajib diisi", errors["purpose"])
        assertNull(errors["copies"])
    }

    @Test
    fun `text is capped at its maxLength, 255 by default`() {
        val type = typeWith(requestField("a"), requestField("b", maxLength = 5))
        val ok = RequestFormState(type = type, reason = "r", answers = mapOf("a" to "x".repeat(255), "b" to "12345"))
        assertTrue(errorsOf(ok).isEmpty())
        val bad = ok.copy(answers = mapOf("a" to "x".repeat(256), "b" to "123456"))
        assertEquals(setOf("a", "b"), errorsOf(bad).keys)
    }

    @Test
    fun `textarea is capped at 2000 by default`() {
        val type = typeWith(requestField("note", FieldKind.TEXTAREA))
        val base = RequestFormState(type = type, reason = "r")
        assertTrue(errorsOf(base.copy(answers = mapOf("note" to "x".repeat(2000)))).isEmpty())
        assertEquals(setOf("note"), errorsOf(base.copy(answers = mapOf("note" to "x".repeat(2001)))).keys)
    }

    @Test
    fun `a number is an integer within min and max`() {
        val type = typeWith(requestField("n", FieldKind.NUMBER, min = 1, max = 5))
        val base = RequestFormState(type = type, reason = "r")
        fun err(value: String) = errorsOf(base.copy(answers = mapOf("n" to value)))["n"]
        assertNull(err("1"))
        assertNull(err("5"))
        assertEquals("n minimal 1", err("0"))
        assertEquals("n maksimal 5", err("6"))
        assertEquals("n harus berupa bilangan bulat", err("2,5"))
        assertEquals("n harus berupa bilangan bulat", err("abc"))
    }

    @Test
    fun `email and phone follow their patterns`() {
        val type = typeWith(requestField("mail", FieldKind.EMAIL), requestField("tel", FieldKind.PHONE))
        val base = RequestFormState(type = type, reason = "r")
        assertTrue(errorsOf(base.copy(answers = mapOf("mail" to "a@b.id", "tel" to "+62 812-3456-7890"))).isEmpty())
        val bad = errorsOf(base.copy(answers = mapOf("mail" to "a@b", "tel" to "12ab")))
        assertEquals("Format email tidak valid", bad["mail"])
        assertEquals("Nomor telepon tidak valid", bad["tel"])
    }

    @Test
    fun `a select answer must be one of the options`() {
        val type = typeWith(requestField("kelas", FieldKind.SELECT, options = listOf("X", "XI")))
        val base = RequestFormState(type = type, reason = "r")
        assertNull(errorsOf(base.copy(answers = mapOf("kelas" to "XI")))["kelas"])
        assertEquals("Pilihan tidak valid", errorsOf(base.copy(answers = mapOf("kelas" to "XII")))["kelas"])
    }

    @Test
    fun `date and time answers must parse`() {
        val type = typeWith(requestField("d", FieldKind.DATE), requestField("t", FieldKind.TIME))
        val base = RequestFormState(type = type, reason = "r")
        assertTrue(errorsOf(base.copy(answers = mapOf("d" to "2026-09-01", "t" to "08:30"))).isEmpty())
        val bad = errorsOf(base.copy(answers = mapOf("d" to "01/09/2026", "t" to "25:00")))
        assertEquals(setOf("d", "t"), bad.keys)
    }

    @Test
    fun `a date range needs both ends and the end may not precede the start`() {
        val type = typeWith(requestField("izin", FieldKind.DATE_RANGE))
        val base = RequestFormState(type = type, reason = "r")
        fun err(start: String?, end: String?) = errorsOf(
            base.copy(answers = listOfNotNull(start?.let { rangeStartKey("izin") to it }, end?.let { rangeEndKey("izin") to it }).toMap()),
        )["izin"]
        assertNull(err("2026-09-01", "2026-09-01"))
        assertNull(err("2026-09-01", "2026-09-03"))
        assertEquals("Tanggal selesai tidak boleh kurang dari tanggal mulai", err("2026-09-03", "2026-09-01"))
        assertEquals("Tanggal mulai dan selesai wajib diisi", err("2026-09-01", null))
        assertEquals("izin wajib diisi", err(null, null))
    }

    @Test
    fun `an optional date range may stay empty`() {
        val type = typeWith(requestField("izin", FieldKind.DATE_RANGE, required = false))
        assertTrue(errorsOf(RequestFormState(type = type, reason = "r")).isEmpty())
    }

    @Test
    fun `a dated type needs begin and end, end not before begin, within 90 days`() {
        val dated = state(
            type = dispensationType(),
            answers = emptyMap(),
            attachments = listOf(FormAttachment("b.pdf", "k", "DOCUMENT", "proof")),
        )
        assertEquals("Tanggal mulai wajib diisi", errorsOf(dated)[FormKeys.BEGIN_DATE])
        assertEquals("Tanggal selesai wajib diisi", errorsOf(dated.copy(beginDate = "2026-09-01"))[FormKeys.END_DATE])
        assertEquals(
            "Tanggal selesai tidak boleh kurang dari tanggal mulai",
            errorsOf(dated.copy(beginDate = "2026-09-02", endDate = "2026-09-01"))[FormKeys.END_DATE],
        )
        assertTrue(errorsOf(dated.copy(beginDate = "2026-09-01", endDate = "2026-11-30")).isEmpty())
        assertEquals(
            "Rentang tanggal maksimal 90 hari",
            errorsOf(dated.copy(beginDate = "2026-09-01", endDate = "2026-12-01"))[FormKeys.END_DATE],
        )
    }

    @Test
    fun `an undated type ignores the date range`() {
        assertTrue(errorsOf(state().copy(beginDate = "", endDate = "")).isEmpty())
    }

    @Test
    fun `hours need both ends and the end after the start`() {
        val dated = state(
            type = dispensationType(), answers = emptyMap(),
            attachments = listOf(FormAttachment("b.pdf", "k", "DOCUMENT", "proof")),
        ).copy(beginDate = "2026-09-01", endDate = "2026-09-01", useHours = true)
        assertEquals("Jam mulai dan jam selesai wajib diisi", errorsOf(dated)[FormKeys.HOURS])
        assertEquals("Jam selesai harus setelah jam mulai", errorsOf(dated.copy(startTime = "10:00", endTime = "10:00"))[FormKeys.HOURS])
        assertEquals("Jam selesai harus setelah jam mulai", errorsOf(dated.copy(startTime = "10:00", endTime = "09:00"))[FormKeys.HOURS])
        assertTrue(errorsOf(dated.copy(startTime = "07:00", endTime = "09:30")).isEmpty())
        assertTrue("hours off means no check", errorsOf(dated.copy(useHours = false)).isEmpty())
    }

    @Test
    fun `every required upload needs a file and an optional one does not`() {
        val errors = errorsOf(state(attachments = emptyList()))
        assertEquals("KTP Orang Tua wajib diunggah", errors[FormKeys.upload("ktp")])
        assertNull(errors[FormKeys.upload("photo")])
    }

    @Test
    fun `a file under another requirement does not satisfy this one`() {
        val errors = errorsOf(state(attachments = listOf(FormAttachment("p.jpg", "k", "PHOTO", "photo"), FormAttachment("x.pdf", "k2", "DOCUMENT"))))
        assertEquals(setOf(FormKeys.upload("ktp")), errors.keys)
    }

    @Test
    fun `more than ten files is refused`() {
        val files = (1..11).map { FormAttachment("f$it.pdf", "k$it", "DOCUMENT", if (it == 1) "ktp" else null) }
        assertEquals("Maksimal 10 lampiran", errorsOf(state(attachments = files))[FormKeys.ATTACHMENTS])
    }

    @Test
    fun `server errors land on their field, requirement or request key`() {
        val mapped = RequestFormValidator.serverErrors(
            listOf(
                FieldError("fieldValues.purpose", "Wajib"),
                FieldError("fields.copies", "Terlalu besar"),
                FieldError("fieldValues.izin.start", "Salah"),
                FieldError("attachments", "Dokumen wajib belum diunggah"),
                FieldError("attachments.ktp", "Tidak valid"),
                FieldError("attachments.0.key", "Bukan milik Anda"),
                FieldError("reason", "Terlalu panjang"),
                FieldError("beginDate", "Wajib"),
            ),
        )
        assertEquals("Wajib", mapped["purpose"])
        assertEquals("Terlalu besar", mapped["copies"])
        assertEquals("Salah", mapped["izin"])
        assertEquals("Dokumen wajib belum diunggah", mapped[FormKeys.ATTACHMENTS])
        assertEquals("Tidak valid", mapped[FormKeys.upload("ktp")])
        assertEquals("Terlalu panjang", mapped[FormKeys.REASON])
        assertEquals("Wajib", mapped[FormKeys.BEGIN_DATE])
    }

    @Test
    fun `the alumni fixture is a valid second type`() {
        assertEquals("Legalisir Ijazah", alumniType().name)
    }
}
