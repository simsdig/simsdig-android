package com.android.feature.letter.data.remote.dto.outgoing

import com.google.gson.annotations.SerializedName

// Gson omits a null note, which is how an optional note is left out of the body.

data class OutgoingReviewRequest(
    @field:SerializedName("action") val action: String,
    @field:SerializedName("note") val note: String? = null,
)

data class OutgoingDecisionRequest(
    @field:SerializedName("action") val action: String,
    @field:SerializedName("note") val note: String? = null,
)
