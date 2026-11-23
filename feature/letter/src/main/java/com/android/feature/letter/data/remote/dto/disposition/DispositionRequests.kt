package com.android.feature.letter.data.remote.dto.disposition

import com.google.gson.annotations.SerializedName

// Gson omits a null field, so each request carries only the keys its variant takes.

data class DispositionRecipientDto(
    @field:SerializedName("kind") val kind: String,
    @field:SerializedName("userId") val userId: String? = null,
    @field:SerializedName("positionId") val positionId: String? = null,
)

data class DispositionCreateRequest(
    @field:SerializedName("mode") val mode: String = "DIRECT",
    @field:SerializedName("nature") val nature: String? = null,
    @field:SerializedName("recipient") val recipient: DispositionRecipientDto? = null,
    @field:SerializedName("instruction") val instruction: String? = null,
    @field:SerializedName("note") val note: String? = null,
    @field:SerializedName("deadline") val deadline: String? = null,
)

data class DispositionForwardRequest(
    @field:SerializedName("recipient") val recipient: DispositionRecipientDto? = null,
    @field:SerializedName("instruction") val instruction: String? = null,
    @field:SerializedName("note") val note: String? = null,
)

data class DispositionCloseRequest(
    @field:SerializedName("result") val result: String,
    @field:SerializedName("points") val points: String? = null,
    @field:SerializedName("draftByHolder") val draftByHolder: Boolean? = null,
    @field:SerializedName("decision") val decision: String? = null,
    @field:SerializedName("assigneeIds") val assigneeIds: List<String>? = null,
    @field:SerializedName("note") val note: String? = null,
    @field:SerializedName("proofs") val proofs: List<DispositionFileDto>? = null,
)

data class DispositionCommentRequest(
    @field:SerializedName("body") val body: String,
)
