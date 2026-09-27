package com.android.feature.attendance.data.mapper

import com.android.feature.attendance.data.remote.dto.AttendanceConfigDto
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceHolidayDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecapDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecapResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordResponse
import com.android.feature.attendance.data.remote.dto.AttendanceScheduleDto
import com.android.feature.attendance.data.remote.dto.AttendanceSlotDto
import com.android.feature.attendance.data.remote.dto.AttendanceSlotWindowDto
import com.android.feature.attendance.data.remote.dto.AttendanceZoneDto
import com.android.feature.attendance.data.remote.dto.AttendanceZonePointDto
import com.android.feature.attendance.data.remote.dto.PeriodicTapCoverageDto
import com.android.feature.attendance.data.remote.dto.PeriodicTapResponse
import com.android.feature.attendance.data.remote.dto.PeriodicTapResultDto
import com.android.feature.attendance.data.remote.dto.SubmittableStatusDto
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceSubmissionRequest
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.StatusSource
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
     * with an unknown state, a status this build cannot name. The JVM test classpath gets AGP's throwing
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
            note = "demam",
            clientRequestId = "req-123"
        )

        val dto = AttendanceMapper.toRequestDto(request)
        val json = gson.toJsonTree(dto).asJsonObject

        assertEquals("slot-1", json.get("slotId").asString)
        assertEquals(-6.2, json.get("latitude").asDouble, 0.000001)
        assertEquals(106.8, json.get("longitude").asDouble, 0.000001)
        assertEquals("temp/attendance/abc.jpg", json.get("photoKey").asString)
        assertEquals("req-123", json.get("clientRequestId").asString)
        // A punch carries no status any more (SG-104): Izin and Sakit are submitted on their own.
        assertNull(json.get("reasonCode"))
        // Never a fileUrl/previewUrl-style key — the new contract wants the raw S3 key.
        assertNull(json.get("fileUrl"))
        assertNull(json.get("previewUrl"))
    }

    @Test
    fun `a live punch sends no offline fields at all`() {
        // The shared Gson drops nulls, and the server reads `occurredAt` only with `isOffline`: a live
        // punch is judged by the server's own clock, so nothing here may suggest otherwise — not even
        // a clock-change flag the phone happened to raise.
        val request = AttendancePunchRequest(slotId = "slot-1", clientRequestId = "req-1", isClockChanged = true)

        val json = gson.toJsonTree(AttendanceMapper.toRequestDto(request)).asJsonObject

        assertTrue(json.get("latitude").isJsonNull)
        assertTrue(json.get("photoKey").isJsonNull)
        assertTrue(json.get("isOffline").isJsonNull)
        assertTrue(json.get("occurredAt").isJsonNull)
        assertTrue(json.get("isClockChanged").isJsonNull)
    }

    @Test
    fun `an offline punch carries its own time and the markers`() {
        // KB SG-A-12 rule 86: queued offline, accepted with the phone's time, marked suspicious when
        // the app saw the clock moved.
        val request = AttendancePunchRequest(
            slotId = "slot-1",
            clientRequestId = "req-1",
            isOffline = true,
            occurredAt = "2026-07-31T00:55:00Z",
            isClockChanged = true
        )

        val json = gson.toJsonTree(AttendanceMapper.toRequestDto(request)).asJsonObject

        assertTrue(json.get("isOffline").asBoolean)
        assertEquals("2026-07-31T00:55:00Z", json.get("occurredAt").asString)
        assertTrue(json.get("isClockChanged").asBoolean)
    }

    @Test
    fun `an offline punch whose clock looked honest sends no suspicious marker`() {
        val request = AttendancePunchRequest(
            slotId = "slot-1",
            clientRequestId = "req-1",
            isOffline = true,
            occurredAt = "2026-07-31T00:55:00Z"
        )

        val json = gson.toJsonTree(AttendanceMapper.toRequestDto(request)).asJsonObject

        assertTrue(json.get("isOffline").asBoolean)
        assertTrue(json.get("isClockChanged").isJsonNull)
    }

    @Test
    fun `a submission names its status in the server's spelling and drops a blank note`() {
        val dto = AttendanceMapper.toRequestDto(
            AttendanceSubmissionRequest(
                status = AttendanceOutcome.SICK,
                from = "2026-09-28",
                to = "2026-09-30",
                photoKey = "core/temp/ATTENDANCE/user.1/surat.jpg",
                note = "   "
            )
        )

        assertEquals("SICK", dto.status)
        assertEquals("2026-09-28", dto.from)
        assertEquals("2026-09-30", dto.to)
        assertEquals("core/temp/ATTENDANCE/user.1/surat.jpg", dto.photoKey)
        assertNull(dto.note)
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
                        slotId = "group-1",
                        groupId = "group-1",
                        scheduleId = "schedule-evening",
                        code = "group-1",
                        label = "Satpam",
                        kind = "DAILY",
                        requiresCheckOut = true,
                        requiresGeofence = true,
                        photoPolicy = "REQUIRED",
                        window = AttendanceSlotWindowDto(startAt = "19:00", checkInCloseAt = "19:30"),
                        schedules = listOf(
                            AttendanceScheduleDto(scheduleId = "schedule-morning", startAt = "07:00", endAt = "15:00"),
                            AttendanceScheduleDto(scheduleId = "schedule-evening", startAt = "19:00", endAt = "23:00")
                        ),
                        state = "CHECK_IN",
                        outcome = null,
                        checkInAt = null,
                        checkOutAt = null
                    )
                ),
                submittableStatuses = listOf(
                    SubmittableStatusDto(status = "SICK", label = "Sakit", requiresEvidence = true, allowsRange = true)
                ),
                allowCheckOutWithoutCheckIn = true
            )
        )

        val config = AttendanceMapper.toDomain(response)

        assertNotNull(config)
        assertEquals("Asia/Jakarta", config!!.timeZone)
        assertEquals(1, config.zones.size)
        assertEquals(3, config.zones.first().points.size)
        val slot = config.slots.single()
        assertEquals(SlotState.CHECK_IN, slot.state)
        assertEquals(PhotoPolicy.REQUIRED, slot.photoPolicy)
        assertEquals("group-1", slot.groupId)
        assertEquals("schedule-evening", slot.scheduleId)
        // A day with two schedules (KB SG-A-12 rule 10) keeps both, in the server's order.
        assertEquals(listOf("schedule-morning", "schedule-evening"), slot.schedules.map { it.scheduleId })
        assertEquals("23:00", slot.schedules.last().window.endAt)
        assertEquals(AttendanceOutcome.SICK, config.submittableStatuses.single().status)
        assertTrue(config.submittableStatuses.single().requiresEvidence)
        assertTrue(config.allowCheckOutWithoutCheckIn)
    }

    @Test
    fun `a submittable status this build cannot name is dropped rather than offered`() {
        val response = AttendanceConfigResponse(
            success = true,
            result = AttendanceConfigDto(
                serverTime = "2026-09-25T07:00:00Z",
                timeZone = "Asia/Makassar",
                submittableStatuses = listOf(
                    SubmittableStatusDto(status = "EXCUSED", label = "Izin", requiresEvidence = true, allowsRange = false),
                    SubmittableStatusDto(status = "WORK_FROM_HOME", label = "WFH", requiresEvidence = false),
                    SubmittableStatusDto(status = null, label = "Tanpa status")
                )
            )
        )

        val statuses = AttendanceMapper.toDomain(response)!!.submittableStatuses

        assertEquals(listOf(AttendanceOutcome.EXCUSED), statuses.map { it.status })
        assertFalse(statuses.single().allowsRange)
    }

    @Test
    fun `a submittable status with no label or range flag takes the app's own word and Izin's rule`() {
        val response = AttendanceConfigResponse(
            success = true,
            result = AttendanceConfigDto(
                serverTime = "2026-09-25T07:00:00Z",
                submittableStatuses = listOf(
                    SubmittableStatusDto(status = "EXCUSED"),
                    SubmittableStatusDto(status = "LEAVE")
                )
            )
        )

        val statuses = AttendanceMapper.toDomain(response)!!.submittableStatuses

        assertEquals(listOf("Izin", "Cuti"), statuses.map { it.label })
        // Izin is filed one day at a time (rule 26); the others take a range.
        assertEquals(listOf(false, true), statuses.map { it.allowsRange })
        assertEquals(listOf(false, false), statuses.map { it.requiresEvidence })
    }

    @Test
    fun `a config from before SG-104 still loads, with nothing to submit`() {
        // The iOS app failed to load at all when `reasons` disappeared (SG-125). Here every list is
        // optional, so the old payload and the new one both map.
        val config = AttendanceMapper.toDomain(
            AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(serverTime = "2026-09-25T07:00:00Z", timeZone = "Asia/Makassar")
            )
        )!!

        assertTrue(config.submittableStatuses.isEmpty())
        assertFalse(config.allowCheckOutWithoutCheckIn)
        assertTrue(config.slots.isEmpty())
    }

    @Test
    fun `the periodic tap interval is read when the server sends it and ignored when it is not positive`() {
        fun intervalOf(window: AttendanceSlotWindowDto) = AttendanceMapper.toDomain(
            AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(
                    serverTime = "2026-09-25T07:00:00Z",
                    slots = listOf(AttendanceSlotDto(slotId = "group-1", state = "CHECK_IN", window = window))
                )
            )
        )!!.slots.single().window.periodicTapIntervalMinutes

        assertEquals(30, intervalOf(AttendanceSlotWindowDto(startAt = "07:00", periodicTapIntervalMinutes = 30)))
        assertNull(intervalOf(AttendanceSlotWindowDto(startAt = "07:00", periodicTapIntervalMinutes = 0)))
        assertNull(intervalOf(AttendanceSlotWindowDto(startAt = "07:00")))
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
    fun `each of the seven statuses arrives as itself and reads in the server's words`() {
        // SG-104: Izin, Sakit, Cuti, Dinas Luar and Dispensasi are stored statuses now, no longer
        // folded into one PERMIT bucket. The labels are Core's ATTENDANCE_STATUS_LABELS.
        val expected = mapOf(
            "PENDING" to "Belum Presensi",
            "PRESENT" to "Hadir",
            "OFFICIAL_DUTY" to "Dinas Luar",
            "DISPENSATION" to "Dispensasi",
            "LEAVE" to "Cuti",
            "EXCUSED" to "Izin",
            "SICK" to "Sakit",
            "ABSENT" to "Alfa"
        )

        expected.forEach { (wire, label) ->
            val record = AttendanceMapper.toDomain(
                AttendanceRecordResponse(
                    success = true,
                    result = AttendanceRecordDto(id = "record-1", date = "2026-07-31", slotId = "slot-1", outcome = wire)
                )
            )!!
            assertEquals(wire, record.outcome.name)
            assertEquals(label, record.outcome.label)
        }
    }

    @Test
    fun `a record says who set its status and which letter was behind it`() {
        val record = AttendanceMapper.toDomain(
            AttendanceRecordResponse(
                success = true,
                result = AttendanceRecordDto(
                    id = "record-1",
                    date = "2026-09-24",
                    slotId = "group-1",
                    groupId = "group-1",
                    outcome = "OFFICIAL_DUTY",
                    statusSource = "LETTER",
                    letterNumber = "421/045/SMAN1/2026"
                )
            )
        )!!

        assertEquals(AttendanceOutcome.OFFICIAL_DUTY, record.outcome)
        assertEquals(StatusSource.LETTER, record.statusSource)
        assertEquals("421/045/SMAN1/2026", record.letterNumber)
        assertEquals("group-1", record.groupId)
    }

    @Test
    fun `a record with no status source reads as an unknown source rather than a tap`() {
        val record = AttendanceMapper.toDomain(
            AttendanceRecordResponse(
                success = true,
                result = AttendanceRecordDto(id = "record-1", date = "2026-09-24", slotId = "group-1", outcome = "PRESENT")
            )
        )!!

        assertEquals(StatusSource.UNKNOWN, record.statusSource)
    }

    @Test
    fun `an outcome this build has no name for degrades instead of throwing`() {
        // The answer to "what happens on an unrecognised status", which is what let the seven
        // statuses replace PERMIT without the screen failing to load: a record falls back to PENDING
        // ("Belum Presensi") and a slot to null. Wrong on screen, never fatal — and logged, so it
        // isn't wrong silently.
        val record = AttendanceMapper.toDomain(
            AttendanceRecordResponse(
                success = true,
                result = AttendanceRecordDto(id = "record-1", date = "2026-07-31", slotId = "slot-1", outcome = "PERMIT")
            )
        )

        assertEquals(AttendanceOutcome.PENDING, record!!.outcome)

        val slot = AttendanceMapper.toDomain(
            AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(
                    serverTime = "2026-07-31T07:00:00Z",
                    slots = listOf(AttendanceSlotDto(slotId = "slot-1", code = "DAILY", state = "CHECK_IN", outcome = "PERMIT"))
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
     * The service spreads one count per status straight into the result, so a status nobody scored
     * could be absent from the payload — and has to read as zero rather than as a gap. A missing
     * total falls back to the counts it would have summed.
     */
    @Test
    fun `a count the recap left out reads as zero`() {
        val response = AttendanceRecapResponse(
            success = true,
            result = AttendanceRecapDto(from = "2026-07-01", to = "2026-07-31", present = 18, sick = 2, late = 3)
        )

        val recap = AttendanceMapper.toRecapDomain(response)!!

        assertEquals("2026-07-01", recap.from)
        assertEquals("2026-07-31", recap.to)
        assertEquals(18, recap.count(AttendanceOutcome.PRESENT))
        assertEquals(2, recap.count(AttendanceOutcome.SICK))
        assertEquals(3, recap.late)
        assertEquals(0, recap.count(AttendanceOutcome.PENDING))
        assertEquals(0, recap.count(AttendanceOutcome.EXCUSED))
        assertEquals(0, recap.count(AttendanceOutcome.ABSENT))
        assertEquals(20, recap.total)
    }

    @Test
    fun `every status the server counts has its own count`() {
        val recap = AttendanceMapper.toRecapDomain(
            AttendanceRecapResponse(
                success = true,
                result = AttendanceRecapDto(
                    from = "2026-09-01",
                    to = "2026-09-30",
                    pending = 1,
                    present = 15,
                    officialDuty = 2,
                    dispensation = 1,
                    leave = 3,
                    excused = 1,
                    sick = 2,
                    absent = 1,
                    late = 4,
                    total = 26
                )
            )
        )!!

        assertEquals(2, recap.count(AttendanceOutcome.OFFICIAL_DUTY))
        assertEquals(1, recap.count(AttendanceOutcome.DISPENSATION))
        assertEquals(3, recap.count(AttendanceOutcome.LEAVE))
        assertEquals(1, recap.count(AttendanceOutcome.EXCUSED))
        assertEquals(2, recap.count(AttendanceOutcome.SICK))
        assertEquals(26, recap.total)
    }

    // ---- the periodic tap ----

    @Test
    fun `a periodic tap answers its time and how much of the day is covered`() {
        val result = AttendanceMapper.toDomain(
            PeriodicTapResponse(
                success = true,
                result = PeriodicTapResultDto(
                    occurredAt = "2026-09-25T01:40:00Z",
                    alreadyRecorded = false,
                    coverage = PeriodicTapCoverageDto(required = 16, met = 5)
                )
            )
        )!!

        assertEquals("2026-09-25T01:40:00Z", result.occurredAt)
        assertFalse(result.alreadyRecorded)
        assertEquals(16, result.requiredPeriods)
        assertEquals(5, result.metPeriods)
    }

    @Test
    fun `a periodic tap with no time is nothing to show`() {
        assertNull(AttendanceMapper.toDomain(PeriodicTapResponse(success = true, result = PeriodicTapResultDto())))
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
