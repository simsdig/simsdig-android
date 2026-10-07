package com.android.feature.attendance.data.remote.dto

import com.google.gson.annotations.SerializedName

// NOTE: the backend `meta` envelope field is intentionally omitted — never read here, and
// Gson simply ignores the unmapped JSON key.

data class AttendanceConfigResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: AttendanceConfigDto? = null
)

data class AttendanceConfigDto(
    @field:SerializedName("serverTime") val serverTime: String? = null,
    @field:SerializedName("timeZone") val timeZone: String? = null,
    // Null on an ordinary day. Present means the school calendar closed today, which is also why
    // `slots` usually comes back empty — the day has to be explained from this, not guessed from
    // an empty list.
    @field:SerializedName("holiday") val holiday: AttendanceHolidayDto? = null,
    @field:SerializedName("zones") val zones: List<AttendanceZoneDto>? = null,
    @field:SerializedName("slots") val slots: List<AttendanceSlotDto>? = null,
    // Replaced `reasons` in SG-104: the statuses the caller may submit for themselves, already
    // narrowed to their roles.
    @field:SerializedName("submittableStatuses") val submittableStatuses: List<SubmittableStatusDto>? = null,
    @field:SerializedName("allowCheckOutWithoutCheckIn") val allowCheckOutWithoutCheckIn: Boolean? = null
)

data class AttendanceHolidayDto(
    @field:SerializedName("date") val date: String? = null,
    /** `NATIONAL_HOLIDAY` or `SCHOOL_HOLIDAY`. */
    @field:SerializedName("type") val type: String? = null,
    @field:SerializedName("title") val title: String? = null
)

data class AttendanceZoneDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("points") val points: List<AttendanceZonePointDto>? = null
)

data class AttendanceZonePointDto(
    @field:SerializedName("lat") val lat: Double? = null,
    @field:SerializedName("lng") val lng: Double? = null
)

data class AttendanceSlotDto(
    @field:SerializedName("slotId") val slotId: String? = null,
    @field:SerializedName("groupId") val groupId: String? = null,
    @field:SerializedName("scheduleId") val scheduleId: String? = null,
    @field:SerializedName("code") val code: String? = null,
    @field:SerializedName("label") val label: String? = null,
    @field:SerializedName("kind") val kind: String? = null,
    @field:SerializedName("requiresCheckOut") val requiresCheckOut: Boolean? = null,
    @field:SerializedName("requiresGeofence") val requiresGeofence: Boolean? = null,
    @field:SerializedName("photoPolicy") val photoPolicy: String? = null,
    @field:SerializedName("window") val window: AttendanceSlotWindowDto? = null,
    @field:SerializedName("schedules") val schedules: List<AttendanceScheduleDto>? = null,
    @field:SerializedName("state") val state: String? = null,
    @field:SerializedName("outcome") val outcome: String? = null,
    @field:SerializedName("checkInAt") val checkInAt: String? = null,
    @field:SerializedName("checkOutAt") val checkOutAt: String? = null
)

data class AttendanceSlotWindowDto(
    @field:SerializedName("checkInOpenAt") val checkInOpenAt: String? = null,
    @field:SerializedName("startAt") val startAt: String? = null,
    @field:SerializedName("checkInCloseAt") val checkInCloseAt: String? = null,
    @field:SerializedName("checkOutOpenAt") val checkOutOpenAt: String? = null,
    @field:SerializedName("endAt") val endAt: String? = null,
    @field:SerializedName("checkOutCloseAt") val checkOutCloseAt: String? = null,
    @field:SerializedName("lateToleranceMinutes") val lateToleranceMinutes: Int? = null,
    @field:SerializedName("earlyLeaveToleranceMinutes") val earlyLeaveToleranceMinutes: Int? = null,
    // Not sent by /me/config yet — see SlotWindow.periodicTapIntervalMinutes.
    @field:SerializedName("periodicTapIntervalMinutes") val periodicTapIntervalMinutes: Int? = null
)

/**
 * One schedule of a weekday: the window fields flattened beside the schedule's own id and rules.
 * `/me/config` sends it in a slot's `schedules` (today) and `/me/schedule` in `week[].schedules`
 * (every weekday), from one mapper on the server.
 */
data class AttendanceScheduleDto(
    @field:SerializedName("scheduleId") val scheduleId: String? = null,
    // The schedule's own rules (SG-198). Absent from a server that predates them, when the slot's
    // own values stand in for today's schedules.
    @field:SerializedName("requiresCheckOut") val requiresCheckOut: Boolean? = null,
    @field:SerializedName("requiresGeofence") val requiresGeofence: Boolean? = null,
    @field:SerializedName("photoPolicy") val photoPolicy: String? = null,
    @field:SerializedName("checkInOpenAt") val checkInOpenAt: String? = null,
    @field:SerializedName("startAt") val startAt: String? = null,
    @field:SerializedName("checkInCloseAt") val checkInCloseAt: String? = null,
    @field:SerializedName("checkOutOpenAt") val checkOutOpenAt: String? = null,
    @field:SerializedName("endAt") val endAt: String? = null,
    @field:SerializedName("checkOutCloseAt") val checkOutCloseAt: String? = null,
    @field:SerializedName("lateToleranceMinutes") val lateToleranceMinutes: Int? = null,
    @field:SerializedName("earlyLeaveToleranceMinutes") val earlyLeaveToleranceMinutes: Int? = null,
    @field:SerializedName("periodicTapIntervalMinutes") val periodicTapIntervalMinutes: Int? = null
)

data class SubmittableStatusDto(
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("label") val label: String? = null,
    @field:SerializedName("requiresEvidence") val requiresEvidence: Boolean? = null,
    @field:SerializedName("allowsRange") val allowsRange: Boolean? = null
)
