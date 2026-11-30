package com.android.feature.letter.data.remote.dto.disposition

import com.google.gson.annotations.SerializedName

data class DispositionEnvelope<T>(
    @field:SerializedName("result") val result: T? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: DispositionMetaDto? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null,
)

data class DispositionMetaDto(
    @field:SerializedName("page") val page: Int? = null,
    @field:SerializedName("limit") val limit: Int? = null,
    @field:SerializedName("total") val total: Int? = null,
)

data class PersonDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
)

data class PositionOptionDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("holder") val holder: PersonDto? = null,
)

data class RecipientOptionsDto(
    @field:SerializedName("positions") val positions: List<PositionOptionDto?>? = null,
    @field:SerializedName("people") val people: List<PersonDto?>? = null,
)

data class DispositionRolesDto(
    @field:SerializedName("tu") val tu: Boolean? = null,
    @field:SerializedName("reader") val reader: Boolean? = null,
    @field:SerializedName("principal") val principal: Boolean? = null,
    @field:SerializedName("coordinator") val coordinator: Boolean? = null,
    @field:SerializedName("watch") val watch: Boolean? = null,
)

data class DispositionFileDto(
    @field:SerializedName("type") val type: String? = null,
    @field:SerializedName("key") val key: String? = null,
)

data class LetterTypeRefDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("followUpEffect") val followUpEffect: String? = null,
)

// Serves the detail, the pending-letters row and the summary inside a disposition.
data class IncomingLetterDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("number") val number: String? = null,
    @field:SerializedName("receivedDate") val receivedDate: String? = null,
    @field:SerializedName("senderName") val senderName: String? = null,
    @field:SerializedName("senderLetterNumber") val senderLetterNumber: String? = null,
    @field:SerializedName("senderLetterDate") val senderLetterDate: String? = null,
    @field:SerializedName("subject") val subject: String? = null,
    @field:SerializedName("nature") val nature: String? = null,
    @field:SerializedName("letterType") val letterType: LetterTypeRefDto? = null,
    @field:SerializedName("scans") val scans: List<DispositionFileDto?>? = null,
)

data class DispositionEventDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("kind") val kind: String? = null,
    @field:SerializedName("actor") val actor: PersonDto? = null,
    @field:SerializedName("recipient") val recipient: PersonDto? = null,
    @field:SerializedName("previousHolder") val previousHolder: PersonDto? = null,
    @field:SerializedName("recipientPositionName") val recipientPositionName: String? = null,
    @field:SerializedName("instruction") val instruction: String? = null,
    @field:SerializedName("note") val note: String? = null,
    @field:SerializedName("deadline") val deadline: String? = null,
    @field:SerializedName("result") val result: String? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
)

data class ReplyLetterDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("status") val status: String? = null,
)

// The list item and the detail share one DTO; the detail-only fields stay null in a list.
data class DispositionDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("result") val result: String? = null,
    @field:SerializedName("decision") val decision: String? = null,
    @field:SerializedName("instruction") val instruction: String? = null,
    @field:SerializedName("deadline") val deadline: String? = null,
    @field:SerializedName("deadlineState") val deadlineState: String? = null,
    @field:SerializedName("holder") val holder: PersonDto? = null,
    @field:SerializedName("draftByHolder") val draftByHolder: Boolean? = null,
    @field:SerializedName("pointsSentAt") val pointsSentAt: String? = null,
    @field:SerializedName("closedAt") val closedAt: String? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
    @field:SerializedName("updatedAt") val updatedAt: String? = null,
    @field:SerializedName("incomingLetter") val incomingLetter: IncomingLetterDto? = null,
    @field:SerializedName("note") val note: String? = null,
    @field:SerializedName("inputMode") val inputMode: String? = null,
    @field:SerializedName("disposedBy") val disposedBy: PersonDto? = null,
    @field:SerializedName("createdBy") val createdBy: PersonDto? = null,
    @field:SerializedName("sheetScans") val sheetScans: List<DispositionFileDto?>? = null,
    @field:SerializedName("points") val points: String? = null,
    @field:SerializedName("assignees") val assignees: List<PersonDto?>? = null,
    @field:SerializedName("resultNote") val resultNote: String? = null,
    @field:SerializedName("proofs") val proofs: List<DispositionFileDto?>? = null,
    @field:SerializedName("events") val events: List<DispositionEventDto?>? = null,
    @field:SerializedName("replyLetter") val replyLetter: ReplyLetterDto? = null,
)

data class DispositionCanDto(
    @field:SerializedName("dispose") val dispose: Boolean? = null,
    @field:SerializedName("record") val record: Boolean? = null,
    @field:SerializedName("forward") val forward: Boolean? = null,
    @field:SerializedName("close") val close: Boolean? = null,
    @field:SerializedName("replaceRecipient") val replaceRecipient: Boolean? = null,
    @field:SerializedName("changeDeadline") val changeDeadline: Boolean? = null,
    @field:SerializedName("comment") val comment: Boolean? = null,
    @field:SerializedName("recordMeeting") val recordMeeting: Boolean? = null,
    @field:SerializedName("draftReply") val draftReply: Boolean? = null,
)

data class DispositionViewDto(
    @field:SerializedName("disposition") val disposition: DispositionDto? = null,
    @field:SerializedName("can") val can: DispositionCanDto? = null,
    // nature -> yyyy-MM-dd
    @field:SerializedName("defaultDeadlines") val defaultDeadlines: Map<String, String?>? = null,
)
