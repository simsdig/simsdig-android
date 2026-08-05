package com.android.feature.attendance.data.mapper

import android.util.Log
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceHolidayDto
import com.android.feature.attendance.data.remote.dto.AttendancePunchRequestDto
import com.android.feature.attendance.data.remote.dto.AttendanceReasonDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecapResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSlotDto
import com.android.feature.attendance.data.remote.dto.AttendanceSlotWindowDto
import com.android.feature.attendance.data.remote.dto.AttendanceZoneDto
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceReason
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceZone
import com.android.feature.attendance.domain.model.GeofencePoint
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow

object AttendanceMapper {

    private const val TAG = "AttendanceMapper"

    /**
     * A verdict this build knows, or null.
     *
     * Never throws and never guesses: an outcome the enum has no name for degrades to null here (and
     * to [AttendanceOutcome.PENDING] on a record, which reads as "Menunggu"), so a server that adds
     * or renames a value cannot take the screen down with it. `EXCUSED` becoming `PERMIT` (CR-614)
     * is exactly that case, and it is the reason the rename could ship as a straight cutover rather
     * than needing the app to accept both spellings for a while.
     *
     * The warning is the whole point of routing both call sites through one function: a silent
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
            reasonCode = request.reasonCode,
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
            // A holiday is the *expected* reason for an empty list — the server removes the
            // obligation for the day — so it isn't a warning, and it isn't the same story as a user
            // with no slot assigned at all.
            if (holiday != null) {
                Log.i(TAG, "getConfig(): no slots because today is a holiday (${holiday.kind}: ${holiday.title})")
            } else {
                Log.w(TAG, "getConfig(): server returned zero slots — no daily slot assigned to this user, button will stay disabled")
            }
        }
        return AttendanceConfig(
            serverTime = serverTime,
            timeZone = result.timeZone ?: "Asia/Jakarta",
            holiday = holiday,
            zones = result.zones?.mapNotNull { it.toDomain() } ?: emptyList(),
            slots = slots,
            reasons = result.reasons?.mapNotNull { it.toDomain() } ?: emptyList()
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
            Log.w(TAG, "getConfig(): holiday came back incomplete (type='$type', title='$title')")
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

    private fun AttendanceReasonDto.toDomain(): AttendanceReason? {
        val reasonId = id ?: return null
        // `code` is what a punch sends as `reasonCode`, and the server only accepts a code its own
        // catalogue handed out. A row without one used to become `code = ""`, which put a reason in
        // the picker whose every use was refused — so drop it rather than offer a dead choice. The
        // config contract marks `code` required, so this is a server that broke its own schema.
        val reasonCode = code?.takeIf { it.isNotBlank() }
        if (reasonCode == null) {
            Log.w(TAG, "getConfig(): reason '$reasonId' came back without a code — dropped, since selecting it would be rejected")
            return null
        }
        return AttendanceReason(
            id = reasonId,
            code = reasonCode,
            label = label?.takeIf { it.isNotBlank() } ?: reasonCode,
            requiresEvidence = requiresEvidence ?: false
        )
    }

    private fun AttendanceSlotDto.toDomain(): AttendanceSlot? {
        val id = slotId ?: return null
        val parsedState = SlotState.fromString(state)
        if (state == null || !SlotState.entries.any { it.name.equals(state, ignoreCase = true) }) {
            Log.w(TAG, "getConfig(): slot '$code' has unrecognized state '$state', falling back to $parsedState — button will read as disabled/not-open")
        }
        return AttendanceSlot(
            slotId = id,
            code = code ?: "",
            label = label ?: code ?: "",
            kind = SlotKind.fromString(kind),
            requiresCheckOut = requiresCheckOut ?: true,
            requiresGeofence = requiresGeofence ?: true,
            photoPolicy = PhotoPolicy.fromString(photoPolicy),
            window = window?.toDomain() ?: SlotWindow(),
            state = parsedState,
            outcome = parseOutcome(outcome, "getConfig(): slot '$code'"),
            checkInAt = checkInAt,
            checkOutAt = checkOutAt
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
            earlyLeaveToleranceMinutes = earlyLeaveToleranceMinutes ?: 0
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
        return AttendanceRecord(
            id = recordId,
            // A plain calendar day, as the contract has always declared it. It used to arrive as the
            // raw `DateTime @db.Date` ("2026-07-31T00:00:00.000Z") and was truncated here, because
            // that spelling never equalled the "2026-07-31" everything downstream compares it
            // against — a mismatch that made the evidence store prune the punch it had just filed,
            // taking the only copy of the selfie with it. CR-608 made every `/me/*` response honour
            // `format: date`, so the value is passed through as-is.
            date = date.orEmpty(),
            slotId = slotId ?: "",
            outcome = parseOutcome(outcome, "record '$recordId'") ?: AttendanceOutcome.PENDING,
            reasonId = reasonId,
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
            alreadyPresent = alreadyPresent ?: false
        )
    }

    fun toRecapDomain(response: AttendanceRecapResponse): AttendanceRecap? {
        val result = response.result ?: return null
        val from = result.from ?: return null
        val to = result.to ?: return null
        return AttendanceRecap(
            from = from,
            to = to,
            pending = result.pending ?: 0,
            present = result.present ?: 0,
            permit = result.permit ?: 0,
            absent = result.absent ?: 0,
            late = result.late ?: 0,
            total = result.total ?: 0
        )
    }
}
