package com.android.feature.attendance.data.mapper

import android.util.Log
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceHolidayDto
import com.android.feature.attendance.data.remote.dto.AttendancePunchRequestDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecapResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordResponse
import com.android.feature.attendance.data.remote.dto.AttendanceScheduleDto
import com.android.feature.attendance.data.remote.dto.AttendanceSlotDto
import com.android.feature.attendance.data.remote.dto.AttendanceSlotWindowDto
import com.android.feature.attendance.data.remote.dto.AttendanceSubmissionRequestDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekResponse
import com.android.feature.attendance.data.remote.dto.AttendanceZoneDto
import com.android.feature.attendance.data.remote.dto.PeriodicTapRequestDto
import com.android.feature.attendance.data.remote.dto.PeriodicTapResponse
import com.android.feature.attendance.data.remote.dto.SubmittableStatusDto
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSchedule
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.AttendanceSubmissionRequest
import com.android.feature.attendance.domain.model.AttendanceWeek
import com.android.feature.attendance.domain.model.AttendanceWeekDay
import com.android.feature.attendance.domain.model.AttendanceZone
import com.android.feature.attendance.domain.model.GeofencePoint
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PeriodicTapRequest
import com.android.feature.attendance.domain.model.PeriodicTapResult
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.domain.model.SubmittableStatus
import java.time.DayOfWeek

object AttendanceMapper {

    private const val TAG = "AttendanceMapper"

    /**
     * A status this build knows, or null.
     *
     * Never throws and never guesses: a status the enum has no name for degrades to null here (and
     * to [AttendanceOutcome.PENDING] on a record, which reads as "Belum Presensi"), so a server that
     * adds or renames a value cannot take the screen down with it — the posture that let `PERMIT`
     * give way to the seven statuses of SG-104 without the screen failing to load.
     *
     * The warning is the whole point of routing every call site through one function: a silent
     * fallback would turn a contract change into a screen that quietly reports the wrong verdict, so
     * the value the server actually sent goes in the log where it can be recognised.
     */
    private fun parseOutcome(raw: String?, source: String): AttendanceOutcome? {
        val parsed = AttendanceOutcome.fromString(raw)
        if (parsed == null && raw != null) {
            Log.w(TAG, "$source: unrecognized outcome '$raw' — this build knows ${AttendanceOutcome.entries}")
        }
        return parsed
    }

    fun toRequestDto(request: AttendancePunchRequest): AttendancePunchRequestDto {
        return AttendancePunchRequestDto(
            slotId = request.slotId,
            latitude = request.latitude,
            longitude = request.longitude,
            accuracyMeters = request.accuracyMeters,
            photoKey = request.photoKey,
            note = request.note,
            clientRequestId = request.clientRequestId,
            // Left out entirely on a live punch rather than sent as false: the server reads
            // `occurredAt` only when `isOffline` is set, and a live punch has nothing to add.
            isOffline = true.takeIf { request.isOffline },
            occurredAt = request.occurredAt?.takeIf { request.isOffline },
            isClockChanged = true.takeIf { request.isOffline && request.isClockChanged }
        )
    }

    fun toRequestDto(request: AttendanceSubmissionRequest): AttendanceSubmissionRequestDto {
        return AttendanceSubmissionRequestDto(
            status = request.status.name,
            from = request.from,
            to = request.to,
            photoKey = request.photoKey?.takeIf { it.isNotBlank() },
            note = request.note?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    fun toRequestDto(request: PeriodicTapRequest): PeriodicTapRequestDto {
        return PeriodicTapRequestDto(
            slotId = request.slotId,
            latitude = request.latitude,
            longitude = request.longitude,
            accuracyMeters = request.accuracyMeters,
            photoKey = request.photoKey,
            note = request.note,
            clientRequestId = request.clientRequestId
        )
    }

    fun toDomain(response: AttendanceConfigResponse): AttendanceConfig? {
        val result = response.result ?: return null
        val serverTime = result.serverTime ?: return null
        val holiday = result.holiday?.toDomain()
        val slots = result.slots?.mapNotNull { it.toDomain() } ?: emptyList()
        if (slots.isEmpty()) {
            // No slot is the server saying "nothing owed today" — a day with no schedule, a holiday
            // the group follows, or no group at all. The holiday is the one of those it names.
            if (holiday != null) {
                Log.i(TAG, "getConfig(): no slots because today is a holiday (${holiday.kind}: ${holiday.title})")
            } else {
                Log.i(TAG, "getConfig(): no slots — no attendance obligation today, so no punch button")
            }
        }
        return AttendanceConfig(
            serverTime = serverTime,
            timeZone = result.timeZone ?: "Asia/Jakarta",
            holiday = holiday,
            zones = result.zones?.mapNotNull { it.toDomain() } ?: emptyList(),
            slots = slots,
            submittableStatuses = result.submittableStatuses?.mapNotNull { it.toDomain() } ?: emptyList(),
            allowCheckOutWithoutCheckIn = result.allowCheckOutWithoutCheckIn ?: false
        )
    }

    /**
     * The object's presence is the signal — a holiday with a field missing still closed the day, so
     * this never returns null. `title` is required by the contract; when a server breaks that, the
     * notice names the kind rather than showing an empty line under "Libur".
     */
    private fun AttendanceHolidayDto.toDomain(): AttendanceHoliday {
        val kind = HolidayKind.fromString(type)
        if (title.isNullOrBlank() || type.isNullOrBlank()) {
            Log.w(TAG, "holiday came back incomplete (type='$type', title='$title')")
        }
        return AttendanceHoliday(
            date = date.orEmpty(),
            kind = kind,
            title = title?.takeIf { it.isNotBlank() } ?: kind.label
        )
    }

    private fun AttendanceZoneDto.toDomain(): AttendanceZone? {
        val zoneId = id ?: return null
        return AttendanceZone(
            id = zoneId,
            name = name ?: "",
            points = points?.mapNotNull { p ->
                val lat = p.lat ?: return@mapNotNull null
                val lng = p.lng ?: return@mapNotNull null
                GeofencePoint(lat = lat, lng = lng)
            } ?: emptyList()
        )
    }

    /**
     * A status the server offers but this build cannot name is dropped rather than offered: sending
     * it back would need the exact spelling, and a choice with no label is not one to put in front of
     * anybody. `label` falls back to the app's own word for the status.
     */
    private fun SubmittableStatusDto.toDomain(): SubmittableStatus? {
        val parsed = parseOutcome(status, "getConfig(): submittable status") ?: return null
        return SubmittableStatus(
            status = parsed,
            label = label?.takeIf { it.isNotBlank() } ?: parsed.label,
            requiresEvidence = requiresEvidence ?: false,
            allowsRange = allowsRange ?: (parsed != AttendanceOutcome.EXCUSED)
        )
    }

    private fun AttendanceSlotDto.toDomain(): AttendanceSlot? {
        val id = slotId ?: groupId ?: return null
        val parsedState = SlotState.fromString(state)
        if (state == null || !SlotState.entries.any { it.name.equals(state, ignoreCase = true) }) {
            Log.w(TAG, "getConfig(): slot '$code' has unrecognized state '$state', falling back to $parsedState — button will read as disabled/not-open")
        }
        val slotRequiresCheckOut = requiresCheckOut ?: true
        val slotRequiresGeofence = requiresGeofence ?: true
        val slotPhotoPolicy = PhotoPolicy.fromString(photoPolicy)
        return AttendanceSlot(
            slotId = id,
            code = code ?: "",
            label = label ?: code ?: "",
            kind = SlotKind.fromString(kind),
            requiresCheckOut = slotRequiresCheckOut,
            requiresGeofence = slotRequiresGeofence,
            photoPolicy = slotPhotoPolicy,
            window = window?.toDomain() ?: SlotWindow(),
            state = parsedState,
            outcome = parseOutcome(outcome, "getConfig(): slot '$code'"),
            checkInAt = checkInAt,
            checkOutAt = checkOutAt,
            groupId = groupId ?: id,
            scheduleId = scheduleId.orEmpty(),
            // A server that predates the per-schedule rules leaves them out; the slot's own then
            // stand for every schedule of the day.
            schedules = schedules?.mapNotNull {
                it.toDomain(slotRequiresCheckOut, slotRequiresGeofence, slotPhotoPolicy)
            } ?: emptyList()
        )
    }

    private fun AttendanceSlotWindowDto.toDomain(): SlotWindow {
        return SlotWindow(
            checkInOpenAt = checkInOpenAt,
            startAt = startAt,
            checkInCloseAt = checkInCloseAt,
            checkOutOpenAt = checkOutOpenAt,
            endAt = endAt,
            checkOutCloseAt = checkOutCloseAt,
            lateToleranceMinutes = lateToleranceMinutes ?: 0,
            earlyLeaveToleranceMinutes = earlyLeaveToleranceMinutes ?: 0,
            periodicTapIntervalMinutes = periodicTapIntervalMinutes?.takeIf { it > 0 }
        )
    }

    /** The defaults stand in for a rule the server left out, as the slot's own do on `/me/config`. */
    private fun AttendanceScheduleDto.toDomain(
        defaultRequiresCheckOut: Boolean = true,
        defaultRequiresGeofence: Boolean = true,
        defaultPhotoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL
    ): AttendanceSchedule? {
        val id = scheduleId?.takeIf { it.isNotBlank() } ?: return null
        return AttendanceSchedule(
            scheduleId = id,
            requiresCheckOut = requiresCheckOut ?: defaultRequiresCheckOut,
            requiresGeofence = requiresGeofence ?: defaultRequiresGeofence,
            photoPolicy = photoPolicy?.let(PhotoPolicy::fromString) ?: defaultPhotoPolicy,
            window = SlotWindow(
                checkInOpenAt = checkInOpenAt,
                startAt = startAt,
                checkInCloseAt = checkInCloseAt,
                checkOutOpenAt = checkOutOpenAt,
                endAt = endAt,
                checkOutCloseAt = checkOutCloseAt,
                lateToleranceMinutes = lateToleranceMinutes ?: 0,
                earlyLeaveToleranceMinutes = earlyLeaveToleranceMinutes ?: 0,
                periodicTapIntervalMinutes = periodicTapIntervalMinutes?.takeIf { it > 0 }
            )
        )
    }

    /**
     * The week and the holidays of `/me/schedule`, or null when the answer carries no result.
     *
     * A day whose `dayOfWeek` is not 1 to 7 is dropped rather than guessed; the days come back
     * Monday first whatever order they were sent in. A holiday with no date cannot be looked up by
     * date, so it is dropped too.
     */
    fun toDomain(response: AttendanceWeekResponse): AttendanceWeek? {
        val result = response.result ?: return null
        val days = result.week.orEmpty().mapNotNull { day ->
            val dayOfWeek = day.dayOfWeek?.takeIf { it in 1..7 }?.let(DayOfWeek::of) ?: run {
                Log.w(TAG, "getWeek(): dropped a day with dayOfWeek=${day.dayOfWeek}")
                return@mapNotNull null
            }
            AttendanceWeekDay(dayOfWeek = dayOfWeek, schedules = day.schedules.orEmpty().mapNotNull { it.toDomain() })
        }.sortedBy { it.dayOfWeek }
        return AttendanceWeek(
            timeZone = result.timeZone ?: "Asia/Jakarta",
            groupId = result.group?.id?.takeIf { it.isNotBlank() },
            groupName = result.group?.name,
            days = days,
            holidays = result.holidays.orEmpty()
                .filter { !it.date.isNullOrBlank() }
                .map { it.toDomain() }
        )
    }

    fun toDomain(response: AttendanceRecordResponse): AttendanceRecord? {
        return response.result?.toDomain()
    }

    fun toDomainList(response: AttendanceRecordListResponse): List<AttendanceRecord> {
        return response.result?.mapNotNull { it.toDomain() } ?: emptyList()
    }

    private fun AttendanceRecordDto.toDomain(): AttendanceRecord? {
        val recordId = id ?: return null
        val slot = slotId ?: groupId ?: ""
        return AttendanceRecord(
            id = recordId,
            // A plain calendar day, as the contract declares it (CR-608 made every `/me/*` response
            // honour `format: date`), so it is passed through as-is.
            date = date.orEmpty(),
            slotId = slot,
            outcome = parseOutcome(outcome, "record '$recordId'") ?: AttendanceOutcome.PENDING,
            checkInAt = checkInAt,
            checkOutAt = checkOutAt,
            isLate = isLate ?: false,
            lateMinutes = lateMinutes ?: 0,
            isEarlyLeave = isEarlyLeave ?: false,
            earlyLeaveMinutes = earlyLeaveMinutes ?: 0,
            missingCheckIn = missingCheckIn ?: false,
            missingCheckOut = missingCheckOut ?: false,
            workMinutes = workMinutes,
            note = note,
            // Only a punch response carries this; a history row never does, and absent means false.
            alreadyPresent = alreadyPresent ?: false,
            statusSource = StatusSource.fromString(statusSource),
            letterNumber = letterNumber?.takeIf { it.isNotBlank() },
            evidenceKey = evidenceKey?.takeIf { it.isNotBlank() },
            groupId = groupId ?: slot,
            scheduleId = scheduleId
        )
    }

    fun toRecapDomain(response: AttendanceRecapResponse): AttendanceRecap? {
        val result = response.result ?: return null
        val from = result.from ?: return null
        val to = result.to ?: return null
        val counts = mapOf(
            AttendanceOutcome.PENDING to result.pending,
            AttendanceOutcome.PRESENT to result.present,
            AttendanceOutcome.OFFICIAL_DUTY to result.officialDuty,
            AttendanceOutcome.DISPENSATION to result.dispensation,
            AttendanceOutcome.LEAVE to result.leave,
            AttendanceOutcome.EXCUSED to result.excused,
            AttendanceOutcome.SICK to result.sick,
            AttendanceOutcome.ABSENT to result.absent
        ).mapValues { (_, count) -> count ?: 0 }
        return AttendanceRecap(
            from = from,
            to = to,
            counts = counts,
            late = result.late ?: 0,
            total = result.total ?: counts.values.sum()
        )
    }

    fun toDomain(response: PeriodicTapResponse): PeriodicTapResult? {
        val result = response.result ?: return null
        val occurredAt = result.occurredAt ?: return null
        return PeriodicTapResult(
            occurredAt = occurredAt,
            alreadyRecorded = result.alreadyRecorded ?: false,
            requiredPeriods = result.coverage?.required ?: 0,
            metPeriods = result.coverage?.met ?: 0
        )
    }
}
