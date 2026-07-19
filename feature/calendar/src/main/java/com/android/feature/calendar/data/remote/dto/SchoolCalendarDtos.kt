package com.android.feature.calendar.data.remote.dto

import com.google.gson.annotations.SerializedName

// ---------- Envelope ----------

/** Standard SIMSDIG envelope: { success, message, meta, result }. */
data class SchoolCalendarListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: CalendarMetaDto? = null,
    @field:SerializedName("result") val result: List<SchoolCalendarEntryDto>? = null,
)

data class CalendarMetaDto(
    @field:SerializedName("page") val page: Int? = null,
    @field:SerializedName("limit") val limit: Int? = null,
    @field:SerializedName("total") val total: Int? = null,
)

// ---------- Entry ----------

/**
 * One calendar entry, matching CR-154's shape: { id, date, type, title, description?, appliesToRoles[] }.
 * Every field is nullable — the mapper is the single place that validates and drops bad rows.
 */
data class SchoolCalendarEntryDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("date") val date: String? = null,
    @field:SerializedName("type") val type: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("description") val description: String? = null,
    @field:SerializedName("appliesToRoles") val appliesToRoles: List<String?>? = null,
)
