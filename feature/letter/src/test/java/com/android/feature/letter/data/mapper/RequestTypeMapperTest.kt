package com.android.feature.letter.data.mapper

import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.request.FieldKind
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.Hours
import com.android.feature.letter.domain.model.request.RequestCategory
import com.android.feature.letter.domain.model.request.RequestField
import com.android.feature.letter.domain.model.request.RequestFieldValue
import com.android.feature.letter.domain.model.request.ValidityRule
import com.android.feature.letter.letterTypesResponse
import com.google.gson.Gson
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** `GET /letters/types` against a real payload, and the answers a form sends against it. */
class RequestTypeMapperTest {

    private val types = LetterMapper.toRequestTypes(letterTypesResponse())
    private val dispensation = types.first { it.id == "ltd-dispensation" }

    @Test
    fun `rows without an id or a name are dropped and the server order is kept`() {
        assertEquals(
            listOf("ltd-dispensation", "ltd-alumni-legalisir", "ltd-old-review", "ltd-off"),
            types.map { it.id },
        )
    }

    @Test
    fun `a type maps its category, kind, fulfillment and validity rule`() {
        assertEquals("Surat Dispensasi", dispensation.name)
        assertEquals(RequestCategory.STUDENT, dispensation.category)
        assertEquals("Izin tidak mengikuti KBM", dispensation.description)
        assertEquals(LetterType.DISPENSATION, dispensation.legacyType)
        assertTrue(dispensation.isDated)
        assertFalse(dispensation.fastLane)
        assertEquals(Fulfillment.APPROVAL, dispensation.fulfillment)
        assertEquals(ValidityRule.UNTIL_END_DATE, dispensation.validityRule)
        assertTrue(dispensation.isActive)
    }

    @Test
    fun `a type of the new contract has no legacy kind and a blank description is null`() {
        val legalisir = types.first { it.id == "ltd-alumni-legalisir" }
        assertNull(legalisir.legacyType)
        assertNull(legalisir.description)
        assertEquals(RequestCategory.ALUMNI, legalisir.category)
        assertTrue(legalisir.fastLane)
        assertEquals(Fulfillment.APPOINTMENT, legalisir.fulfillment)
        assertFalse(legalisir.isDated)
    }

    @Test
    fun `a missing flag falls back to its default and inactive stays visible to the mapper`() {
        assertFalse(types.first { it.id == "ltd-off" }.isActive)
        assertEquals(Fulfillment.REVIEW, types.first { it.id == "ltd-old-review" }.fulfillment)
    }

    @Test
    fun `fields keep their kind, limits and options and drop nameless or null rows`() {
        assertEquals(
            listOf("acara", "uraian", "jumlah", "tanggal", "periode", "jam", "tingkat", "surel", "telepon", "aneh"),
            dispensation.fields.map { it.key },
        )
        val acara = dispensation.fields.first { it.key == "acara" }
        assertEquals(FieldKind.TEXT, acara.kind)
        assertTrue(acara.required)
        assertEquals("Tulis lengkap", acara.helperText)
        assertEquals(100, acara.maxLength)
        val jumlah = dispensation.fields.first { it.key == "jumlah" }
        assertEquals(1L, jumlah.min)
        assertEquals(9L, jumlah.max)
        assertEquals(listOf("Kota", "Provinsi"), dispensation.fields.first { it.key == "tingkat" }.options)
        assertNull(dispensation.fields.first { it.key == "uraian" }.maxLength)
    }

    @Test
    fun `every kind the contract lists maps and an unknown one reads as text`() {
        assertEquals(
            listOf(
                FieldKind.TEXT, FieldKind.TEXTAREA, FieldKind.NUMBER, FieldKind.DATE, FieldKind.DATE_RANGE,
                FieldKind.TIME, FieldKind.SELECT, FieldKind.EMAIL, FieldKind.PHONE, FieldKind.TEXT,
            ),
            dispensation.fields.map { it.kind },
        )
    }

    @Test
    fun `upload requirements default to required and drop nameless rows`() {
        assertEquals(listOf("surat", "ktp", "default"), dispensation.uploadRequirements.map { it.key })
        assertTrue(dispensation.uploadRequirements[0].required)
        assertEquals("PDF atau foto", dispensation.uploadRequirements[0].description)
        assertFalse(dispensation.uploadRequirements[1].required)
        assertTrue(dispensation.uploadRequirements[2].required)
    }

    // ---- answers ----

    private fun field(key: String, kind: FieldKind) = RequestField(key = key, label = key, kind = kind)

    private val everyKind = listOf(
        field("text", FieldKind.TEXT),
        field("area", FieldKind.TEXTAREA),
        field("number", FieldKind.NUMBER),
        field("date", FieldKind.DATE),
        field("range", FieldKind.DATE_RANGE),
        field("time", FieldKind.TIME),
        field("select", FieldKind.SELECT),
        field("email", FieldKind.EMAIL),
        field("phone", FieldKind.PHONE),
    )

    private val answers = mapOf(
        "text" to RequestFieldValue.Text("Olimpiade"),
        "area" to RequestFieldValue.Text("Baris satu\nBaris dua"),
        "number" to RequestFieldValue.Number(3),
        "date" to RequestFieldValue.Date(LocalDate.of(2026, 11, 21)),
        "range" to RequestFieldValue.DateRange(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 23)),
        "time" to RequestFieldValue.Time("09:30"),
        "select" to RequestFieldValue.Text("Provinsi"),
        "email" to RequestFieldValue.Text("a@sekolah.id"),
        "phone" to RequestFieldValue.Text("08123456789"),
    )

    @Test
    fun `every kind encodes to the shape the server reads`() {
        val json = RequestTypeMapper.toJson(answers)

        assertEquals("Olimpiade", json.get("text").asString)
        assertEquals("Baris satu\nBaris dua", json.get("area").asString)
        assertTrue(json.get("number").asJsonPrimitive.isNumber)
        assertEquals(3L, json.get("number").asLong)
        assertEquals("2026-11-21", json.get("date").asString)
        assertEquals("2026-11-21", json.getAsJsonObject("range").get("start").asString)
        assertEquals("2026-11-23", json.getAsJsonObject("range").get("end").asString)
        assertEquals("09:30", json.get("time").asString)
        assertEquals("Provinsi", json.get("select").asString)
        assertEquals("a@sekolah.id", json.get("email").asString)
        assertEquals("08123456789", json.get("phone").asString)
    }

    @Test
    fun `what a form encodes decodes back to the same answers`() {
        val decoded = RequestTypeMapper.fromJson(everyKind, RequestTypeMapper.toJson(answers))

        assertEquals(answers, decoded)
    }

    @Test
    fun `a blank text answer is not sent`() {
        val json = RequestTypeMapper.toJson(mapOf("text" to RequestFieldValue.Text("   ")))

        assertFalse(json.has("text"))
    }

    @Test
    fun `a stored date-time keeps its day and a numeric string still reads as a number`() {
        val json = Gson().fromJson(
            """{"date":"2026-11-21T23:30:00.000Z","number":"7","range":{"start":"2026-11-21","end":"nope"}}""",
            JsonObject::class.java,
        )

        val decoded = RequestTypeMapper.fromJson(everyKind, json)

        assertEquals(RequestFieldValue.Date(LocalDate.of(2026, 11, 21)), decoded["date"])
        assertEquals(RequestFieldValue.Number(7), decoded["number"])
        assertFalse(decoded.containsKey("range"))
    }

    @Test
    fun `an answer for a field the type does not declare, or of the wrong shape, is dropped`() {
        val json = Gson().fromJson(
            """{"unknown":"x","number":{"a":1},"text":null,"time":["09:30"]}""",
            JsonObject::class.java,
        )

        assertTrue(RequestTypeMapper.fromJson(everyKind, json).isEmpty())
        assertTrue(RequestTypeMapper.fromJson(everyKind, null).isEmpty())
    }

    @Test
    fun `hours need both ends`() {
        assertEquals(Hours("13:00", "15:00"), RequestTypeMapper.toHours("13:00", "15:00"))
        assertNull(RequestTypeMapper.toHours("13:00", null))
        assertNull(RequestTypeMapper.toHours(" ", "15:00"))
    }
}
