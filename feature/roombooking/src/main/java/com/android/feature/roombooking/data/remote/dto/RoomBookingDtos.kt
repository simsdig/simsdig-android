package com.android.feature.roombooking.data.remote.dto

import com.google.gson.annotations.SerializedName

// ---------- Responses ----------

/** List envelope for `GET /facility/room-bookings` and the create response (which returns a list). */
data class BookingListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: FacilityMetaDto? = null,
    @field:SerializedName("result") val result: List<BookingDto>? = null,
)

/** Single-object envelope for the action (cancel) response. */
data class BookingActionResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: BookingDto? = null,
)

data class BookingDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("roomId") val roomId: String? = null,
    @field:SerializedName("purpose") val purpose: String? = null,
    @field:SerializedName("startAt") val startAt: String? = null,
    @field:SerializedName("endAt") val endAt: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("displayStatus") val displayStatus: String? = null,
    @field:SerializedName("reviewNote") val reviewNote: String? = null,
    @field:SerializedName("room") val room: BookingRoomRefDto? = null,
    @field:SerializedName("requestedBy") val requestedBy: BookingUserRefDto? = null,
    @field:SerializedName("reviewedBy") val reviewedBy: BookingUserRefDto? = null,
)

data class BookingRoomRefDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
)

data class BookingUserRefDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("image") val image: String? = null,
)

// ---------- Requests ----------

data class CreateBookingRequest(
    @field:SerializedName("roomId") val roomId: String,
    @field:SerializedName("purpose") val purpose: String,
    @field:SerializedName("slots") val slots: List<BookingSlotDto>,
)

data class BookingSlotDto(
    @field:SerializedName("startAt") val startAt: String,
    @field:SerializedName("endAt") val endAt: String,
)

data class BookingActionRequest(
    @field:SerializedName("action") val action: String,
    @field:SerializedName("reviewNote") val reviewNote: String? = null,
)
