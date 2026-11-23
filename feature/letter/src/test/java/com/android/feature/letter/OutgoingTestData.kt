package com.android.feature.letter

import com.android.core.common.Resource
import com.android.feature.letter.data.remote.dto.LetterDetailResponse
import com.android.feature.letter.data.remote.dto.LettersResponse
import com.android.feature.letter.data.remote.dto.disposition.DispositionEnvelope
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingLetterDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingRolesDto
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.outgoing.DecisionAction
import com.android.feature.letter.domain.model.outgoing.OutgoingCan
import com.android.feature.letter.domain.model.outgoing.OutgoingEvent
import com.android.feature.letter.domain.model.outgoing.OutgoingEventKind
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterListItem
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.model.outgoing.OutgoingRoles
import com.android.feature.letter.domain.model.outgoing.OutgoingSource
import com.android.feature.letter.domain.model.outgoing.OutgoingVersion
import com.android.feature.letter.domain.model.outgoing.ReviewAction
import com.android.feature.letter.domain.model.outgoing.SharedDocument
import com.android.feature.letter.domain.model.outgoing.VersionReason
import com.android.feature.letter.domain.repository.OutgoingLetterRepository
import com.google.gson.reflect.TypeToken

/** `GET /outgoing-letters/{id}` of a draft the coordinator returned once: two versions, newest last. */
const val OUTGOING_DETAIL_JSON = """
{
  "success": true,
  "message": "OK",
  "errors": [],
  "result": {
    "id": "ol-1",
    "source": "SCHOOL_INITIATIVE",
    "status": "RETURNED_BY_COORDINATOR",
    "subject": "Undangan rapat orang tua",
    "recipient": "Orang tua siswa kelas X",
    "number": null,
    "letterDate": "2026-11-24",
    "letterType": {"id": "ltd-out-invitation", "name": "Surat Undangan"},
    "createdBy": {"id": "user-4", "name": "Bu Sari"},
    "approvedBy": null,
    "signedFile": null,
    "dispositionId": null,
    "letterId": null,
    "completedAt": null,
    "createdAt": "2026-11-23T01:00:00.000Z",
    "updatedAt": "2026-11-23T05:00:00.000Z",
    "body": "<p>Kepada Yth. {{surat.nomor}}</p>",
    "draftFile": {"type": "DOCUMENT", "key": "outgoing/draft.pdf"},
    "validityRule": "NONE",
    "versions": [
      {"id": "v-2", "number": 2, "reason": "COORDINATOR_NOTE", "body": "<p>Perbaiki tanggal</p>",
       "file": null, "note": "Tanggal rapat belum benar", "author": {"id": "user-7", "name": "Pak Koordinator"},
       "createdAt": "2026-11-23T05:00:00.000Z"},
      {"id": "v-1", "number": 1, "reason": "SUBMITTED", "body": "<p>Isi awal</p>",
       "file": {"type": "DOCUMENT", "key": "outgoing/v1.pdf"}, "note": "", "author": {"id": "user-4", "name": "Bu Sari"},
       "createdAt": "2026-11-23T01:00:00.000Z"},
      null
    ],
    "events": [
      {"id": "e-2", "kind": "RETURNED", "actor": {"id": "user-7", "name": "Pak Koordinator"},
       "note": "Tanggal rapat belum benar", "versionNumber": 2, "createdAt": "2026-11-23T05:00:00.000Z"},
      {"id": "e-1", "kind": "SUBMITTED", "actor": {"id": "user-4", "name": "Bu Sari"},
       "note": null, "versionNumber": 1, "createdAt": "2026-11-23T01:00:00.000Z"},
      {"id": "e-3", "kind": "SOMETHING_NEW", "actor": null, "note": null, "versionNumber": null,
       "createdAt": "2026-11-23T06:00:00.000Z"}
    ],
    "can": {"edit": false, "submit": false, "review": true, "decide": false, "number": false,
            "changeSignature": false, "complete": false, "share": false, "cancel": true, "invalidate": false}
  }
}
"""

const val OUTGOING_ROLES_JSON = """
{"success": true, "result": {"tu": false, "principal": true, "coordinator": false, "watch": null}}
"""

/** `GET /outgoing-letters?view=TASKS`: one full row, a null and a row without an id. */
const val OUTGOING_LIST_JSON = """
{
  "success": true,
  "meta": {"page": 1, "limit": 20, "total": 3},
  "result": [
    {"id": "ol-1", "source": "DISPOSITION_REPLY", "status": "AWAITING_REVIEW", "subject": "Balasan permohonan data",
     "recipient": "Dinas Pendidikan", "letterType": {"id": "ltd-out-reply", "name": "Surat Balasan"},
     "createdBy": {"id": "user-4", "name": "Bu Sari"}, "createdAt": "2026-11-23T01:00:00.000Z",
     "updatedAt": "2026-11-23T02:00:00.000Z"},
    null,
    {"subject": "Tanpa id"}
  ]
}
"""

/** A request detail as the server sends it to the approver: type with fields, answers, profile and `can`. */
const val LETTER_REQUEST_DETAIL_JSON = """
{
  "success": true,
  "result": {
    "id": "letter-9",
    "subject": "Surat Keterangan Berkelakuan Baik",
    "reason": "Untuk melamar beasiswa",
    "letterType": "GOOD_CONDUCT",
    "status": "PENDING",
    "approvalStatus": "PENDING",
    "beginDate": null,
    "endDate": null,
    "createdAt": "2026-11-23T01:00:00.000Z",
    "updatedAt": "2026-11-23T01:00:00.000Z",
    "applicant": {"id": "user-1", "name": "Fauzan", "email": "f@sekolah.id", "image": null},
    "approver": {"id": "user-8", "name": "Waka Kesiswaan", "email": "w@sekolah.id", "image": null},
    "type": {
      "id": "ltd-good-conduct",
      "name": "Berkelakuan Baik",
      "fields": [
        {"key": "tujuan", "label": "Tujuan", "type": "TEXT"},
        {"key": "jumlah", "label": "Jumlah rangkap", "type": "NUMBER"},
        {"key": "bermaterai", "label": "Bermaterai", "type": "BOOLEAN"},
        {"key": "periode", "label": "Periode", "type": "DATE_RANGE"},
        {"key": "catatan", "label": "Catatan", "type": "TEXT"},
        {"key": "tanpa_jawaban", "label": "Tanpa jawaban", "type": "TEXT"},
        null
      ]
    },
    "fieldValues": {
      "tujuan": "  Beasiswa  ",
      "jumlah": 2.0,
      "bermaterai": true,
      "periode": {"from": "2026-12-01", "to": "2026-12-05"},
      "catatan": null,
      "lainnya": "tidak ada di tipe"
    },
    "applicantProfile": {"nisn": "0012345678", "className": "XI RPL 1", "studentStatus": "ACTIVE",
                         "graduationYear": null, "violationPoints": 15},
    "can": {"approve": true, "decline": true}
  }
}
"""

/** `GET /letters/approvals`: the list names the type by `letterTypeDefinition`, a legacy row by `letterType`. */
const val LETTER_APPROVALS_JSON = """
{
  "success": true,
  "meta": {"page": 1, "limit": 2, "total": 5},
  "result": [
    {"id": "letter-9", "subject": "Berkelakuan Baik", "status": "PENDING", "letterType": "GOOD_CONDUCT",
     "applicant": {"id": "user-1", "name": "Fauzan"},
     "letterTypeDefinition": {"id": "ltd-good-conduct", "name": "Berkelakuan Baik"},
     "createdAt": "2026-11-23T01:00:00.000Z"},
    {"id": "letter-10", "subject": "Dispensasi", "status": "PENDING", "letterType": "DISPENSATION",
     "applicant": {"id": "user-2", "name": "Budi"}, "createdAt": "2026-11-23T02:00:00.000Z"}
  ]
}
"""

fun outgoingEnvelope(json: String): DispositionEnvelope<OutgoingLetterDto> =
    dispositionGson.fromJson(json, object : TypeToken<DispositionEnvelope<OutgoingLetterDto>>() {}.type)

fun outgoingRolesEnvelope(json: String): DispositionEnvelope<OutgoingRolesDto> =
    dispositionGson.fromJson(json, object : TypeToken<DispositionEnvelope<OutgoingRolesDto>>() {}.type)

fun outgoingListEnvelope(json: String): DispositionEnvelope<List<OutgoingLetterDto?>> =
    dispositionGson.fromJson(json, object : TypeToken<DispositionEnvelope<List<OutgoingLetterDto?>>>() {}.type)

fun letterRequestDetailResponse(json: String = LETTER_REQUEST_DETAIL_JSON): LetterDetailResponse =
    dispositionGson.fromJson(json, LetterDetailResponse::class.java)

fun lettersResponse(json: String): LettersResponse =
    dispositionGson.fromJson(json, LettersResponse::class.java)

// ---- domain fixtures ----

fun outgoingRoles(
    tu: Boolean = false,
    principal: Boolean = false,
    coordinator: Boolean = false,
    watch: Boolean = false,
    drafter: Boolean = false,
) = OutgoingRoles(tu = tu, principal = principal, coordinator = coordinator, watch = watch, drafter = drafter)

fun outgoingCan(
    review: Boolean = false,
    decide: Boolean = false,
) = OutgoingCan(
    edit = false, submit = false, review = review, decide = decide, number = false,
    changeSignature = false, complete = false, share = false, cancel = false, invalidate = false,
)

fun outgoingItem(
    id: String = "ol-1",
    status: OutgoingLetterStatus = OutgoingLetterStatus.AWAITING_REVIEW,
    subject: String = "Undangan rapat orang tua",
) = OutgoingLetterListItem(
    id = id,
    source = OutgoingSource.SCHOOL_INITIATIVE,
    status = status,
    subject = subject,
    recipient = "Orang tua siswa",
    number = null,
    letterDate = null,
    letterTypeId = "ltd-out-invitation",
    letterTypeName = "Surat Undangan",
    createdBy = null,
    approvedBy = null,
    signedFile = null,
    dispositionId = null,
    letterId = null,
    completedAt = null,
    createdAt = "2026-11-23T01:00:00.000Z",
    updatedAt = "2026-11-23T02:00:00.000Z",
)

fun outgoingDetail(
    id: String = "ol-1",
    status: OutgoingLetterStatus = OutgoingLetterStatus.AWAITING_REVIEW,
    can: OutgoingCan = outgoingCan(review = true),
    versions: List<OutgoingVersion> = emptyList(),
) = OutgoingLetterDetail(
    item = outgoingItem(id = id, status = status),
    body = "<p>Isi</p>",
    draftFile = null,
    versions = versions,
    events = listOf(OutgoingEvent("e-1", OutgoingEventKind.SUBMITTED, null, null, 1, "2026-11-23T01:00:00.000Z")),
    can = can,
)

fun outgoingVersion(number: Int, reason: VersionReason, note: String?) = OutgoingVersion(
    id = "v-$number", number = number, reason = reason, body = "", file = null, note = note,
    author = null, createdAt = "2026-11-23T0$number:00:00.000Z",
)

data class ReviewCall(val id: String, val action: ReviewAction)
data class DecideCall(val id: String, val action: DecisionAction)

class FakeOutgoingLetterRepository : OutgoingLetterRepository {

    val loads = mutableListOf<String>()
    val reviews = mutableListOf<ReviewCall>()
    val decisions = mutableListOf<DecideCall>()

    var detailAnswer: () -> Resource<OutgoingLetterDetail> = { Resource.Success(outgoingDetail()) }
    var reviewAnswer: () -> Resource<OutgoingLetterDetail?> = { Resource.Success(outgoingDetail()) }
    var decideAnswer: () -> Resource<OutgoingLetterDetail?> = { Resource.Success(outgoingDetail()) }
    var rolesAnswer: () -> Resource<OutgoingRoles> = { Resource.Success(outgoingRoles()) }
    var tasksAnswer: (OutgoingLetterStatus, Int) -> Resource<DispositionPage<OutgoingLetterListItem>> =
        { _, page -> Resource.Success(DispositionPage(emptyList(), page, 0, false)) }
    val taskCalls = mutableListOf<Pair<OutgoingLetterStatus, Int>>()

    var sharedAnswer: (Int) -> Resource<DispositionPage<SharedDocument>> =
        { page -> Resource.Success(DispositionPage(emptyList(), page, 0, false)) }
    val sharedCalls = mutableListOf<Int>()

    /** When set, a shared read waits for it after reading its answer. */
    var sharedGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    override suspend fun getRoles() = rolesAnswer()

    override suspend fun getSharedLetters(page: Int): Resource<DispositionPage<SharedDocument>> {
        sharedCalls += page
        val answer = sharedAnswer(page)
        sharedGate?.await()
        return answer
    }

    override suspend fun getTasks(status: OutgoingLetterStatus, page: Int): Resource<DispositionPage<OutgoingLetterListItem>> {
        taskCalls += status to page
        return tasksAnswer(status, page)
    }

    override suspend fun getOutgoingLetter(outgoingLetterId: String): Resource<OutgoingLetterDetail> {
        loads += outgoingLetterId
        return detailAnswer()
    }

    override suspend fun review(outgoingLetterId: String, action: ReviewAction): Resource<OutgoingLetterDetail?> {
        reviews += ReviewCall(outgoingLetterId, action)
        return reviewAnswer()
    }

    override suspend fun decide(outgoingLetterId: String, action: DecisionAction): Resource<OutgoingLetterDetail?> {
        decisions += DecideCall(outgoingLetterId, action)
        return decideAnswer()
    }
}

fun outgoingSharedEnvelope(json: String = OUTGOING_SHARED_JSON): DispositionEnvelope<List<OutgoingLetterDto?>> =
    outgoingListEnvelope(json)
