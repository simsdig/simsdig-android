package com.android.feature.extracurricular.data.remote.dto

import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory
import com.android.feature.extracurricular.domain.model.ExtracurricularProgram
import com.android.feature.extracurricular.domain.model.ExtracurricularSchedule
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the advisor's writes put on the wire.
 *
 * The server validates every optional field with valibot's `v.optional`, which accepts an **absent**
 * key and rejects an explicit `null` — so a payload that spells out its empty fields is a 400, not a
 * no-op. Gson omits nulls unless `serializeNulls()` is set, and the shared instance in
 * `:core:network` does not set it; these tests are what would notice if that ever changed.
 */
class ExtracurricularPayloadTest {

    // The same shape as the shared instance in :core:network — without the factory the Patchable
    // fields would serialize as empty objects, and these tests would be checking a serializer the
    // app never uses.
    private val gson: Gson = GsonBuilder()
        .registerTypeAdapterFactory(PatchableTypeAdapterFactory())
        .create()

    @Test
    fun `an unchanged field is absent, a cleared one is an explicit null`() {
        val json = gson.toJson(
            UpdateExtracurricularPayload(
                title = "Basket",
                // Untouched: the server must leave whatever it has alone.
                contactPhone = Patchable.Unset,
                // Erased by the pembina. This is the case a plain nullable string cannot express —
                // Gson would drop the key, and the old number would quietly survive.
                contactEmail = Patchable.Null,
                instagramUrl = Patchable.Value("https://instagram.com/basket"),
            )
        )

        assertTrue(json.contains("\"title\":\"Basket\""))
        assertFalse(json.contains("contactPhone"))
        assertTrue(json.contains("\"contactEmail\":null"))
        assertTrue(json.contains("\"instagramUrl\":\"https://instagram.com/basket\""))
        // Nothing else was touched, so nothing else is sent.
        assertFalse(json.contains("shortDescription"))
        assertFalse(json.contains("status"))
        assertFalse(json.contains("faqs"))
    }

    @Test
    fun `clearing the banner is an explicit null, not an absent key`() {
        // The cover is the one image the server will delete for you, and only when it is told to.
        assertTrue(gson.toJson(UpdateExtracurricularPayload(image = Patchable.Null)).contains("\"image\":null"))
        assertFalse(gson.toJson(UpdateExtracurricularPayload(image = Patchable.Unset)).contains("image"))
    }

    @Test
    fun `an untouched array is left out of the club patch entirely`() {
        val json = gson.toJson(
            UpdateExtracurricularPayload(
                schedules = listOf(
                    ExtracurricularSchedulePayload(
                        dayOfWeek = 1,
                        startTime = "15:00",
                        endTime = "17:00",
                        location = "GOR",
                    )
                ),
            )
        )

        assertTrue(json.contains("\"schedules\""))
        // Sending `"programs": null` would fail validation; sending `"programs": []` would delete
        // every program the club has. Neither is what "I only edited the schedule" means.
        assertFalse(json.contains("programs"))
    }

    @Test
    fun `a program keeps its storage key and drops the description it never had`() {
        val program = ExtracurricularProgram(
            title = "Latihan rutin",
            description = null,
            imageUrl = "https://cdn01-sgp.janjianaja.net/core/extracurricular/1234-abcd/latihan.webp",
            imageKey = "core/extracurricular/1234-abcd/latihan.webp",
        )

        val json = gson.toJson(
            UpdateExtracurricularPayload(
                programs = listOf(
                    ExtracurricularProgramPayload(
                        title = program.title,
                        description = program.description,
                        image = program.imageKey,
                    )
                ),
            )
        )

        assertTrue(json.contains("\"image\":\"core/extracurricular/1234-abcd/latihan.webp\""))
        // The resolved URL must never reach the server: it prefixes the CDN host on the way out.
        assertFalse(json.contains("https://"))
        assertFalse(json.contains("description"))
    }

    @Test
    fun `editing a member resends only the identity the schema insists on`() {
        val json = gson.toJson(MemberPayload(userId = "user-2", role = "HEAD"))

        assertEquals("""{"userId":"user-2","role":"HEAD"}""", json)
    }

    @Test
    fun `an approval carries no note`() {
        assertEquals("""{"status":"APPROVED"}""", gson.toJson(ReviewMemberPayload(status = "APPROVED")))
        assertEquals(
            """{"status":"REJECTED","note":"Kuota penuh"}""",
            gson.toJson(ReviewMemberPayload(status = "REJECTED", note = "Kuota penuh")),
        )
    }

    @Test
    fun `the schedule days the picker offers are exactly the ones the server validates`() {
        // 1 = Senin … 7 = Minggu, matching `v.minValue(1)`/`v.maxValue(7)` on the club schedule.
        // Every entry, not just the ends: the day picker renders one chip per entry, so a gap here
        // is a day the pembina cannot pick and an endpoints-only check would not notice.
        assertEquals((1..7).toList(), ExtracurricularSchedule.DAYS.map { it.first })
        assertEquals(
            listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"),
            ExtracurricularSchedule.DAYS.map { it.second },
        )
        assertEquals("Senin", ExtracurricularSchedule.dayLabel(1))
        assertEquals("Minggu", ExtracurricularSchedule.dayLabel(7))
    }
}
