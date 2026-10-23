package com.android.feature.calendar.data.remote.dto

import com.google.gson.annotations.SerializedName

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

/** A save refused with `409 E-420010` carries the preview's impact in `meta.impact`. */
data class ConfirmationRequiredBody(
    @field:SerializedName("meta") val meta: ConfirmationRequiredMeta? = null,
)

data class ConfirmationRequiredMeta(
    @field:SerializedName("impact") val impact: CalendarImpactDto? = null,
)

data class CalendarEntryDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("kind") val kind: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("startDate") val startDate: String? = null,
    @field:SerializedName("endDate") val endDate: String? = null,
    @field:SerializedName("target") val target: CalendarTargetDto? = null,
    @field:SerializedName("hasStarted") val hasStarted: Boolean? = null,
)

data class CalendarTargetDto(
    @field:SerializedName("allGroups") val allGroups: Boolean? = null,
    @field:SerializedName("groups") val groups: List<TargetGroupDto?>? = null,
)

data class TargetGroupDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
)

data class CalendarImpactDto(
    @field:SerializedName("touchesPastOrToday") val touchesPastOrToday: Boolean? = null,
    @field:SerializedName("liftsStartedHoliday") val liftsStartedHoliday: Boolean? = null,
    @field:SerializedName("startsToday") val startsToday: Boolean? = null,
    @field:SerializedName("held") val held: StatusTallyDto? = null,
    @field:SerializedName("released") val released: StatusTallyDto? = null,
    @field:SerializedName("requiresConfirmation") val requiresConfirmation: Boolean? = null,
)

data class StatusTallyDto(
    @field:SerializedName("total") val total: Int? = null,
    @field:SerializedName("byStatus") val byStatus: Map<String, Int?>? = null,
    @field:SerializedName("absent") val absent: Int? = null,
)

// Gson drops nulls, so a null field is not sent: a PATCH wants that, and the server refuses `target`
// on a Kegiatan (E-420007).

data class CalendarTargetRequest(
    @field:SerializedName("allGroups") val allGroups: Boolean,
    @field:SerializedName("groupIds") val groupIds: List<String>,
)

data class CreateEntryRequest(
    @field:SerializedName("kind") val kind: String,
    @field:SerializedName("title") val title: String,
    @field:SerializedName("startDate") val startDate: String,
    @field:SerializedName("endDate") val endDate: String,
    @field:SerializedName("target") val target: CalendarTargetRequest?,
    @field:SerializedName("confirm") val confirm: Boolean? = null,
)

data class UpdateEntryRequest(
    @field:SerializedName("kind") val kind: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("startDate") val startDate: String? = null,
    @field:SerializedName("endDate") val endDate: String? = null,
    @field:SerializedName("target") val target: CalendarTargetRequest? = null,
    @field:SerializedName("confirm") val confirm: Boolean? = null,
)

data class ImpactRequest(
    @field:SerializedName("action") val action: String,
    @field:SerializedName("entry") val entry: CreateEntryRequest? = null,
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("changes") val changes: UpdateEntryRequest? = null,
)
