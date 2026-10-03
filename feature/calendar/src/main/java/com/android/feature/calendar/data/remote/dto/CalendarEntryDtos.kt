package com.android.feature.calendar.data.remote.dto

import com.google.gson.annotations.SerializedName

// ---------- Responses ----------
// Standard SIMSDIG envelope { success, message, meta, result }. Every field is nullable: the mapper
// is the single place that validates and drops what it cannot use.

data class CalendarEntryListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: List<CalendarEntryDto>? = null,
)

data class CalendarEntryResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: CalendarEntryDto? = null,
)

data class TargetGroupListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: List<TargetGroupDto>? = null,
)

data class CalendarImpactResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: CalendarImpactDto? = null,
)

/**
 * The body of a save refused with `409 E-420010`: the server puts the same impact the preview
 * returns in `meta.impact`, so the confirmation can be shown from the refusal alone.
 */
data class ConfirmationRequiredBody(
    @field:SerializedName("meta") val meta: ConfirmationRequiredMeta? = null,
)

data class ConfirmationRequiredMeta(
    @field:SerializedName("impact") val impact: CalendarImpactDto? = null,
)

/** One Libur (`HOLIDAY`) or Kegiatan (`EVENT`) over an inclusive date range (SG-141). */
data class CalendarEntryDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("kind") val kind: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("description") val description: String? = null,
    @field:SerializedName("startDate") val startDate: String? = null,
    @field:SerializedName("endDate") val endDate: String? = null,
    @field:SerializedName("target") val target: CalendarTargetDto? = null,
    @field:SerializedName("hasStarted") val hasStarted: Boolean? = null,
)

/** Whom a Libur reaches. Null on a Kegiatan; `groups` is empty when `allGroups` is true. */
data class CalendarTargetDto(
    @field:SerializedName("allGroups") val allGroups: Boolean? = null,
    @field:SerializedName("groups") val groups: List<TargetGroupDto?>? = null,
)

data class TargetGroupDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
)

/** What a change would do to attendance (KB SG-A-17 rule 19). */
data class CalendarImpactDto(
    @field:SerializedName("touchesPastOrToday") val touchesPastOrToday: Boolean? = null,
    @field:SerializedName("liftsStartedHoliday") val liftsStartedHoliday: Boolean? = null,
    @field:SerializedName("startsToday") val startsToday: Boolean? = null,
    @field:SerializedName("held") val held: StatusTallyDto? = null,
    @field:SerializedName("released") val released: StatusTallyDto? = null,
    @field:SerializedName("requiresConfirmation") val requiresConfirmation: Boolean? = null,
)

/** Day records per status. `byStatus` only names the statuses that occur. */
data class StatusTallyDto(
    @field:SerializedName("total") val total: Int? = null,
    @field:SerializedName("byStatus") val byStatus: Map<String, Int?>? = null,
    @field:SerializedName("absent") val absent: Int? = null,
)

// ---------- Requests ----------
// Gson drops nulls (serializeNulls is off), so a null field is simply not sent. That is what a
// PATCH wants, and what keeps `target` off a Kegiatan, which the server refuses (E-420007).

data class CalendarTargetRequest(
    @field:SerializedName("allGroups") val allGroups: Boolean,
    @field:SerializedName("groupIds") val groupIds: List<String>,
)

/** `POST api/calendar/entries`: a Libur carries [target], a Kegiatan leaves it null. */
data class CreateEntryRequest(
    @field:SerializedName("kind") val kind: String,
    @field:SerializedName("title") val title: String,
    @field:SerializedName("description") val description: String?,
    @field:SerializedName("startDate") val startDate: String,
    @field:SerializedName("endDate") val endDate: String,
    @field:SerializedName("target") val target: CalendarTargetRequest?,
    @field:SerializedName("confirm") val confirm: Boolean? = null,
)

/** `PATCH api/calendar/entries/{id}`: only the fields that changed. */
data class UpdateEntryRequest(
    @field:SerializedName("kind") val kind: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("description") val description: String? = null,
    @field:SerializedName("startDate") val startDate: String? = null,
    @field:SerializedName("endDate") val endDate: String? = null,
    @field:SerializedName("target") val target: CalendarTargetRequest? = null,
    @field:SerializedName("confirm") val confirm: Boolean? = null,
)

/**
 * `POST api/calendar/entries/impact`: a dry run of the save it names, with the body that save
 * would carry — `entry` for `CREATE`, `id` + `changes` for `UPDATE`, `id` alone for `DELETE`.
 */
data class ImpactRequest(
    @field:SerializedName("action") val action: String,
    @field:SerializedName("entry") val entry: CreateEntryRequest? = null,
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("changes") val changes: UpdateEntryRequest? = null,
)
