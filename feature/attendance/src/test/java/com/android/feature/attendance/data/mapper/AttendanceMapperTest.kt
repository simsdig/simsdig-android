package com.android.feature.attendance.data.mapper

import com.android.feature.attendance.data.remote.dto.AttendanceConfigDto
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceHolidayDto
import com.android.feature.attendance.data.remote.dto.AttendanceReasonDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecapDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecapResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSlotDto
import com.android.feature.attendance.data.remote.dto.AttendanceSlotWindowDto
import com.android.feature.attendance.data.remote.dto.AttendanceZoneDto
import com.android.feature.attendance.data.remote.dto.AttendanceZonePointDto
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotState
import android.util.Log
import com.google.gson.GsonBuilder
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AttendanceMapperTest {

    private val gson = GsonBuilder().serializeNulls().create()

    /**
     * The mapper warns via [Log] whenever the server hands it something it has to discard — a slot
     * with an unknown state, a reason with no code. The JVM test classpath gets AGP's throwing
     * android.jar stub, so exercising those paths at all means stubbing it.
     */
    @Before
    fun silenceAndroidLog() {
        mockkStatic(Log::class)
        every { Log.i(any<String>(), any<String>()) } returns 0
        every { Log.w(any<String>(), any<String>()) } returns 0
        every { Log.e(any<String>(), any<String>(), any()) } returns 0
    }

    @After
    fun releaseAndroidLog() = unmockkStatic(Log::class)

    @Test
    fun `toRequestDto serializes slotId, photoKey and clientRequestId`() {
        val request = AttendancePunchRequest(
            slotId = "slot-1",
            latitude = -6.2,
            longitude = 106.8,
            accuracyMeters = 12f,
            photoKey = "temp/attendance/abc.jpg",
            reasonCode = "SICK",
            note = "demam",
            clientRequestId = "req-123"
        )

        val dto = AttendanceMapper.toRequestDto(request)
        val json = gson.toJsonTree(dto).asJsonObject

        assertEquals("slot-1", json.get("slotId").asString)
        assertEquals(-6.2, json.get("latitude").asDouble, 0.000001)
        assertEquals(106.8, json.get("longitude").asDouble, 0.000001)
        assertEquals("temp/attendance/abc.jpg", json.get("photoKey").asString)
        assertEquals("SICK", json.get("reasonCode").asString)
        assertEquals("req-123", json.get("clientRequestId").asString)
        // Never a fileUrl/previewUrl-style key — the new contract wants the raw S3 key.
        assertNull(json.get("fileUrl"))
        assertNull(json.get("previewUrl"))
    }

    @Test
    fun `toRequestDto serializes null optional fields as null`() {
        val request = AttendancePunchRequest(slotId = "slot-1", clientRequestId = "req-1")

        val dto = AttendanceMapper.toRequestDto(request)
        val json = gson.toJsonTree(dto).asJsonObject

        assertTrue(json.get("latitude").isJsonNull)
        assertTrue(json.get("photoKey").isJsonNull)
        assertTrue(json.get("reasonCode").isJsonNull)
    }

    @Test
    fun `toDomain maps config with server-decided slot state, never re-derived client-side`() {
        val response = AttendanceConfigResponse(
            success = true,
            result = AttendanceConfigDto(
                serverTime = "2026-07-28T02:00:00Z",
                timeZone = "Asia/Jakarta",
                zones = listOf(
                    AttendanceZoneDto(
                        id = "zone-1",
                        name = "Kampus A",
                        points = listOf(
                            AttendanceZonePointDto(lat = -6.20, lng = 106.80),
                            AttendanceZonePointDto(lat = -6.20, lng = 106.81),
                            AttendanceZonePointDto(lat = -6.21, lng = 106.81)
                        )
                    )
                ),
                slots = listOf(
                    AttendanceSlotDto(
                        slotId = "slot-1",
                        code = "DAILY",
                        label = "Presensi Harian",
                        kind = "DAILY",
                        requiresCheckOut = true,
                        requiresGeofence = true,
                        photoPolicy = "REQUIRED",
                        window = AttendanceSlotWindowDto(startAt = "07:00", checkInCloseAt = "07:30"),
                        state = "CHECK_IN",
                        outcome = null,
                        checkInAt = null,
                        checkOutAt = null
                    )
                ),
                reasons = listOf(
                    AttendanceReasonDto(id = "reason-1", code = "SICK", label = "Sakit", requiresEvidence = true)
                )
            )
        )

        val config = AttendanceMapper.toDomain(response)

        assertNotNull(config)
        assertEquals("Asia/Jakarta", config!!.timeZone)
        assertEquals(1, config.zones.size)
        assertEquals(3, config.zones.first().points.size)
        assertEquals(SlotState.CHECK_IN, config.slots.first().state)
        assertEquals(PhotoPolicy.REQUIRED, config.slots.first().photoPolicy)
        assertEquals(1, config.reasons.size)
        assertEquals(true, config.reasons.first().requiresEvidence)
    }

    @Test
    fun `a reason without a code is dropped rather than offered`() {
        // `code` is what the punch sends as reasonCode, and the server accepts only codes its own
        // catalogue returned. A blank one used to survive as `code = ""`, putting a reason in the
        // picker whose every use came back 422.
        val response = AttendanceConfigResponse(
            success = true,
            result = AttendanceConfigDto(
                serverTime = "2026-07-30T07:00:00Z",
                timeZone = "Asia/Jakarta",
                reasons = listOf(
                    AttendanceReasonDto(id = "reason-1", code = "SICK", label = "Sakit", requiresEvidence = true),
                    AttendanceReasonDto(id = "reason-2", code = null, label = "Tanpa kode", requiresEvidence = false),
                    AttendanceReasonDto(id = "reason-3", code = "  ", label = "Kode kosong", requiresEvidence = false)
                )
            )
        )

        val reasons = AttendanceMapper.toDomain(response)!!.reasons

        assertEquals(1, reasons.size)
        assertEquals("SICK", reasons.first().code)
    }

    @Test
    fun `a reason with no label falls back to its code, never to an empty row`() {
        val response = AttendanceConfigResponse(
            success = true,
            result = AttendanceConfigDto(
                serverTime = "2026-07-30T07:00:00Z",
                timeZone = "Asia/Jakarta",
                reasons = listOf(AttendanceReasonDto(id = "reason-1", code = "DINAS", label = null))
            )
        )

        val reason = AttendanceMapper.toDomain(response)!!.reasons.single()

        assertEquals("DINAS", reason.label)
    }

    @Test
    fun `toDomain maps a record's outcome and late flags`() {
        val response = AttendanceRecordResponse(
            success = true,
            result = AttendanceRecordDto(
                id = "record-1",
                date = "2026-07-28",
                slotId = "slot-1",
                outcome = "PRESENT",
                checkInAt = "2026-07-28T00:10:00.000Z",
                isLate = true,
                lateMinutes = 10
            )
        )

        val record = AttendanceMapper.toDomain(response)

        assertNotNull(record)
        assertEquals(AttendanceOutcome.PRESENT, record!!.outcome)
        assertEquals(true, record.isLate)
        assertEquals(10, record.lateMinutes)
    }

    @Test
    fun `PERMIT is the excused verdict, and it reads as Izin`() {
        // CR-614 renamed EXCUSED to PERMIT on the wire. The enum and the API stay English; only the
        // label is Indonesian, and it is the label every surface renders.
        val response = AttendanceRecordResponse(
            success = true,
            result = AttendanceRecordDto(id = "record-1", date = "2026-07-31", slotId = "slot-1", outcome = "PERMIT")
        )

        val record = AttendanceMapper.toDomain(response)!!

        assertEquals(AttendanceOutcome.PERMIT, record.outcome)
        assertEquals("Izin", record.outcome.label)
    }

    @Test
    fun `an outcome this build has no name for degrades instead of throwing`() {
        // The answer to "what happens on an unrecognised outcome", which is what let the EXCUSED to
        // PERMIT rename ship as a straight cutover: a record falls back to PENDING ("Menunggu") and a
        // slot to null. Wrong on screen, never fatal — and logged, so it isn't wrong silently.
        val record = AttendanceMapper.toDomain(
            AttendanceRecordResponse(
                success = true,
                result = AttendanceRecordDto(id = "record-1", date = "2026-07-31", slotId = "slot-1", outcome = "EXCUSED")
            )
        )

        assertEquals(AttendanceOutcome.PENDING, record!!.outcome)

        val slot = AttendanceMapper.toDomain(
            AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(
                    serverTime = "2026-07-31T07:00:00Z",
                    slots = listOf(AttendanceSlotDto(slotId = "slot-1", code = "DAILY", state = "CHECK_IN", outcome = "EXCUSED"))
                )
            )
        )!!.slots.single()

        assertNull(slot.outcome)
    }

    @Test
    fun `a punch that found the day already established says so`() {
        // CR-612: a second check-in is answered, not refused — the request succeeds, writes nothing,
        // and returns the day as it already stands. Nothing in the payload says which capture method
        // got there first, and nothing here invents it.
        val response = AttendanceRecordResponse(
            success = true,
            result = AttendanceRecordDto(
                id = "record-1",
                date = "2026-07-31",
                slotId = "slot-1",
                outcome = "PRESENT",
                alreadyPresent = true
            )
        )

        assertTrue(AttendanceMapper.toDomain(response)!!.alreadyPresent)
    }

    @Test
    fun `a history row carries no alreadyPresent flag, and absent means false`() {
        val response = AttendanceRecordResponse(
            success = true,
            result = AttendanceRecordDto(id = "record-1", date = "2026-07-31", slotId = "slot-1", outcome = "PRESENT")
        )

        assertFalse(AttendanceMapper.toDomain(response)!!.alreadyPresent)
    }

    @Test
    fun `a record's date is the plain calendar day the contract promises`() {
        // CR-608 made every `/me/*` response truncate `date` to `YYYY-MM-DD` before serialising, so
        // the client-side truncation that used to sit here is gone. The value reaches the domain
        // untouched, and stays comparable to a LocalDate.toString() — which is what the evidence
        // store keys its photos on.
        val response = AttendanceRecordResponse(
            success = true,
            result = AttendanceRecordDto(id = "record-1", date = "2026-07-31", slotId = "slot-1")
        )

        assertEquals("2026-07-31", AttendanceMapper.toDomain(response)!!.date)
    }

    @Test
    fun `a history row with no id is dropped rather than given one`() {
        val response = AttendanceRecordListResponse(
            success = true,
            result = listOf(
                AttendanceRecordDto(id = "record-1", date = "2026-07-31", slotId = "slot-1", outcome = "PRESENT"),
                AttendanceRecordDto(id = null, date = "2026-07-30", slotId = "slot-1", outcome = "PRESENT")
            )
        )

        assertEquals(listOf("record-1"), AttendanceMapper.toDomainList(response).map { it.id })
    }

    @Test
    fun `a history payload with no result at all is an empty list, not a failure`() {
        assertTrue(AttendanceMapper.toDomainList(AttendanceRecordListResponse(success = true, result = null)).isEmpty())
    }

    // ---- the recap ----

    /** Without a range there is nothing for the summary card to be a summary *of*. */
    @Test
    fun `a recap missing either end of its range is nothing to show`() {
        assertNull(
            AttendanceMapper.toRecapDomain(
                AttendanceRecapResponse(success = true, result = AttendanceRecapDto(from = null, to = "2026-07-31"))
            )
        )
        assertNull(
            AttendanceMapper.toRecapDomain(
                AttendanceRecapResponse(success = true, result = AttendanceRecapDto(from = "2026-07-01", to = null))
            )
        )
        assertNull(AttendanceMapper.toRecapDomain(AttendanceRecapResponse(success = true, result = null)))
    }

    /**
     * The service spreads its `{ PENDING, PRESENT, PERMIT, ABSENT }` tally straight into the result,
     * so a verdict nobody scored is simply absent from the payload — and has to read as zero rather
     * than as a gap.
     */
    @Test
    fun `a count the recap left out reads as zero`() {
        val response = AttendanceRecapResponse(
            success = true,
            result = AttendanceRecapDto(from = "2026-07-01", to = "2026-07-31", present = 18, late = 3)
        )

        val recap = AttendanceMapper.toRecapDomain(response)!!

        assertEquals("2026-07-01", recap.from)
        assertEquals("2026-07-31", recap.to)
        assertEquals(18, recap.present)
        assertEquals(3, recap.late)
        assertEquals(0, recap.pending)
        assertEquals(0, recap.permit)
        assertEquals(0, recap.absent)
        assertEquals(0, recap.total)
    }

    // ---- the school calendar ----

    /**
     * The object's presence is the signal: a holiday with a field missing still closed the day, so
     * this never returns null. Without it an empty `slots` reads as "no schedule assigned to you" —
     * the same words a genuinely missing slot gets.
     */
    @Test
    fun `a holiday with nothing but a date still closes the day, and names itself by kind`() {
        val config = AttendanceMapper.toDomain(
            AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(
                    serverTime = "2026-08-17T00:00:00Z",
                    holiday = AttendanceHolidayDto(date = "2026-08-17", type = null, title = "   "),
                    slots = emptyList()
                )
            )
        )!!

        assertNotNull(config.holiday)
        assertEquals("2026-08-17", config.holiday!!.date)
        assertEquals(HolidayKind.UNKNOWN, config.holiday!!.kind)
        assertEquals("Hari libur", config.holiday!!.title)
        assertTrue(config.slots.isEmpty())
    }

    @Test
    fun `a holiday kind this build has no name for keeps the holiday's own title`() {
        val config = AttendanceMapper.toDomain(
            AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(
                    serverTime = "2026-08-17T00:00:00Z",
                    holiday = AttendanceHolidayDto(date = "2026-08-17", type = "REGIONAL_HOLIDAY", title = "Hari Jadi Kota")
                )
            )
        )!!

        assertEquals(HolidayKind.UNKNOWN, config.holiday!!.kind)
        assertEquals("Hari Jadi Kota", config.holiday!!.title)
    }

    @Test
    fun `a national holiday arrives as itself`() {
        val config = AttendanceMapper.toDomain(
            AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(
                    serverTime = "2026-08-17T00:00:00Z",
                    holiday = AttendanceHolidayDto(
                        date = "2026-08-17",
                        type = "NATIONAL_HOLIDAY",
                        title = "Hari Kemerdekaan RI"
                    )
                )
            )
        )!!

        assertEquals(HolidayKind.NATIONAL_HOLIDAY, config.holiday!!.kind)
        assertEquals("Hari Kemerdekaan RI", config.holiday!!.title)
        assertEquals("Libur nasional", config.holiday!!.kind.label)
    }

    @Test
    fun `an ordinary day carries no holiday at all`() {
        val config = AttendanceMapper.toDomain(
            AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(serverTime = "2026-07-31T00:00:00Z", holiday = null)
            )
        )!!

        assertNull(config.holiday)
    }

    // ---- the geofence ----

    /**
     * A zone with no id cannot be matched against anything, so it goes; a point missing a coordinate
     * takes only itself with it, and the rest of the polygon still fences what it fenced.
     */
    @Test
    fun `a zone with no id is dropped, and a broken point does not take the polygon with it`() {
        val config = AttendanceMapper.toDomain(
            AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(
                    serverTime = "2026-07-31T00:00:00Z",
                    zones = listOf(
                        AttendanceZoneDto(
                            id = null,
                            name = "Tanpa id",
                            points = listOf(AttendanceZonePointDto(lat = -0.5, lng = 117.15))
                        ),
                        AttendanceZoneDto(
                            id = "zone-1",
                            name = null,
                            points = listOf(
                                AttendanceZonePointDto(lat = -0.4990, lng = 117.1490),
                                AttendanceZonePointDto(lat = null, lng = 117.1510),
                                AttendanceZonePointDto(lat = -0.5010, lng = null),
                                AttendanceZonePointDto(lat = -0.5010, lng = 117.1510)
                            )
                        )
                    )
                )
            )
        )!!

        val zone = config.zones.single()
        assertEquals("zone-1", zone.id)
        assertEquals("", zone.name)
        assertEquals(2, zone.points.size)
    }
}
