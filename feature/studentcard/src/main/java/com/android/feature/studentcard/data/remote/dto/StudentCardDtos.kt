package com.android.feature.studentcard.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * The success envelope of `GET api/student-card/me`.
 *
 * `errors`/`meta` are omitted on purpose: a refusal arrives as a non-2xx body read straight off
 * `errorBody()` (see `StudentCardErrors`), so the only envelope modelled here is the successful one.
 */
data class StudentCardEligibilityResponse(
    @SerializedName("success") val success: Boolean?,
    @SerializedName("message") val message: String?,
    @SerializedName("result") val result: StudentCardEligibilityDto?,
)

/**
 * Every field is nullable, and none of them is required to draw the screen.
 *
 * That is the contract this feature is built on rather than a defensive habit: Core owns the card
 * vocabulary and will extend it, and the one thing the app must never do is blank the screen over a
 * value it has not been taught. An absent `status` decodes to
 * [com.android.feature.studentcard.domain.model.StudentCardStatus.UNKNOWN], an absent `eligible`
 * falls back to "nothing is blocking it, so try", and the PDF request settles it either way.
 */
data class StudentCardEligibilityDto(
    /** `Siap` / `Belum lengkap` / `Tidak Berlaku`, or something newer. */
    @SerializedName("status") val status: String?,

    /** The server's own verdict on whether the card can be fetched. */
    @SerializedName("eligible") val eligible: Boolean?,

    /** The completeness fields still empty, in the server's own words. */
    @SerializedName("missingFields") val missingFields: List<MissingFieldDto>?,
)

/**
 * One row of the missing-field checklist.
 *
 * [label] is what the reader sees; [field] is Core's dot-path for the same input (`profile.nik`),
 * kept because it is the only durable handle on which input a row means — the label is copy and may
 * be reworded.
 */
data class MissingFieldDto(
    @SerializedName("field") val field: String?,
    @SerializedName("label") val label: String?,
)
