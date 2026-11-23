package com.android.feature.letter.data.remote.dto.outgoing

import com.android.feature.letter.data.remote.dto.disposition.DispositionFileDto
import com.android.feature.letter.data.remote.dto.disposition.PersonDto
import com.google.gson.annotations.SerializedName

data class OutgoingRolesDto(
    @field:SerializedName("tu") val tu: Boolean? = null,
    @field:SerializedName("principal") val principal: Boolean? = null,
    @field:SerializedName("coordinator") val coordinator: Boolean? = null,
    @field:SerializedName("watch") val watch: Boolean? = null,
    @field:SerializedName("drafter") val drafter: Boolean? = null,
)

data class OutgoingLetterTypeDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
)

data class OutgoingCanDto(
    @field:SerializedName("edit") val edit: Boolean? = null,
    @field:SerializedName("submit") val submit: Boolean? = null,
    @field:SerializedName("review") val review: Boolean? = null,
    @field:SerializedName("decide") val decide: Boolean? = null,
    @field:SerializedName("number") val number: Boolean? = null,
    @field:SerializedName("changeSignature") val changeSignature: Boolean? = null,
    @field:SerializedName("complete") val complete: Boolean? = null,
    @field:SerializedName("share") val share: Boolean? = null,
    @field:SerializedName("cancel") val cancel: Boolean? = null,
    @field:SerializedName("invalidate") val invalidate: Boolean? = null,
)

data class OutgoingVersionDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("number") val number: Int? = null,
    @field:SerializedName("reason") val reason: String? = null,
    @field:SerializedName("body") val body: String? = null,
    @field:SerializedName("file") val file: DispositionFileDto? = null,
    @field:SerializedName("note") val note: String? = null,
    @field:SerializedName("author") val author: PersonDto? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
)

data class OutgoingEventDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("kind") val kind: String? = null,
    @field:SerializedName("actor") val actor: PersonDto? = null,
    @field:SerializedName("note") val note: String? = null,
    @field:SerializedName("versionNumber") val versionNumber: Int? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
)

// The list row and the detail share one DTO; the detail-only fields stay null in a list.
data class OutgoingLetterDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("source") val source: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("subject") val subject: String? = null,
    @field:SerializedName("recipient") val recipient: String? = null,
    @field:SerializedName("number") val number: String? = null,
    @field:SerializedName("letterDate") val letterDate: String? = null,
    @field:SerializedName("letterType") val letterType: OutgoingLetterTypeDto? = null,
    @field:SerializedName("createdBy") val createdBy: PersonDto? = null,
    @field:SerializedName("approvedBy") val approvedBy: PersonDto? = null,
    @field:SerializedName("signedFile") val signedFile: DispositionFileDto? = null,
    @field:SerializedName("dispositionId") val dispositionId: String? = null,
    @field:SerializedName("letterId") val letterId: String? = null,
    @field:SerializedName("completedAt") val completedAt: String? = null,
    // VALID or INVALID on a completed letter; null for any other.
    @field:SerializedName("validity") val validity: String? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
    @field:SerializedName("updatedAt") val updatedAt: String? = null,
    @field:SerializedName("body") val body: String? = null,
    @field:SerializedName("draftFile") val draftFile: DispositionFileDto? = null,
    @field:SerializedName("versions") val versions: List<OutgoingVersionDto?>? = null,
    @field:SerializedName("events") val events: List<OutgoingEventDto?>? = null,
    @field:SerializedName("can") val can: OutgoingCanDto? = null,
)
