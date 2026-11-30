package com.android.feature.letter

import com.android.feature.letter.data.remote.dto.disposition.DispositionDto
import com.android.feature.letter.data.remote.dto.disposition.DispositionEnvelope
import com.android.feature.letter.data.remote.dto.disposition.DispositionViewDto
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

val dispositionGson = Gson()

/** `GET /incoming-letters/{id}/disposition` after a forward, as the server sends it. */
const val DISPOSITION_VIEW_JSON = """
{
  "success": true,
  "message": "OK",
  "errors": [],
  "result": {
    "disposition": {
      "id": "disp-1",
      "status": "OPEN",
      "result": null,
      "decision": null,
      "instruction": "FOLLOW_UP",
      "deadline": "2026-11-27",
      "deadlineState": "ON_TRACK",
      "holder": {"id": "user-9", "name": "Bu Ratna"},
      "draftByHolder": false,
      "pointsSentAt": null,
      "closedAt": null,
      "createdAt": "2026-11-23T01:00:00.000Z",
      "updatedAt": "2026-11-23T03:00:00.000Z",
      "incomingLetter": {
        "id": "il-1",
        "number": "012/SM/2026",
        "receivedDate": "2026-11-22",
        "senderName": "Dinas Pendidikan",
        "senderLetterNumber": null,
        "senderLetterDate": "2026-11-20",
        "subject": "Undangan rapat koordinasi",
        "nature": "URGENT",
        "letterType": {"id": "ltd-incoming-general", "name": "Surat Umum"}
      },
      "note": "Mohon dihadiri",
      "inputMode": "DIRECT",
      "disposedBy": {"id": "user-1", "name": "Kepala Sekolah"},
      "createdBy": null,
      "sheetScans": [],
      "points": null,
      "assignees": [],
      "resultNote": null,
      "proofs": [],
      "events": [
        {"id": "ev-2", "kind": "FORWARDED", "actor": {"id": "user-5", "name": "Pak Budi"},
         "recipient": {"id": "user-9", "name": "Bu Ratna"}, "previousHolder": {"id": "user-5", "name": "Pak Budi"},
         "recipientPositionName": "Waka Kurikulum", "instruction": "FOLLOW_UP", "note": null,
         "deadline": null, "result": null, "createdAt": "2026-11-23T03:00:00.000Z"},
        {"id": "ev-1", "kind": "DISPOSED", "actor": {"id": "user-1", "name": "Kepala Sekolah"},
         "recipient": {"id": "user-5", "name": "Pak Budi"}, "previousHolder": null,
         "recipientPositionName": null, "instruction": "FOLLOW_UP", "note": "Mohon dihadiri",
         "deadline": "2026-11-27", "result": null, "createdAt": "2026-11-23T01:00:00.000Z"},
        {"id": "ev-3", "kind": "SOMETHING_NEW", "actor": null, "recipient": null, "previousHolder": null,
         "recipientPositionName": null, "instruction": null, "note": null, "deadline": null,
         "result": null, "createdAt": "2026-11-23T04:00:00.000Z"}
      ],
      "replyLetter": null
    },
    "can": {
      "dispose": false, "record": false, "forward": true, "close": true, "replaceRecipient": false,
      "changeDeadline": false, "comment": true, "recordMeeting": false, "draftReply": false
    },
    "defaultDeadlines": {"ORDINARY": "2026-11-30", "URGENT": "2026-11-25", "VERY_URGENT": "2026-11-24"}
  }
}
"""

/** `GET /dispositions?view=HELD` with one row missing most of its fields. */
const val DISPOSITION_LIST_JSON = """
{
  "success": true,
  "meta": {"page": 1, "limit": 2, "total": 5},
  "result": [
    {"id": "disp-1", "status": "AWAITING_REPLY", "result": "REPLIED", "decision": "GRANTED",
     "instruction": "PREPARE_REPLY", "deadline": "2026-11-27", "deadlineState": "ON_TRACK",
     "holder": null, "draftByHolder": false, "createdAt": "2026-11-23T01:00:00.000Z",
     "updatedAt": "2026-11-23T01:00:00.000Z",
     "incomingLetter": {"id": "il-1", "number": null, "receivedDate": "2026-11-22",
       "senderName": "Pemohon", "senderLetterNumber": "A/1", "senderLetterDate": "2026-11-20",
       "subject": "Permohonan data", "nature": "ORDINARY",
       "letterType": {"id": "ltd-incoming-data-request", "name": "Permintaan Data"}}},
    null,
    {"id": "disp-2"}
  ]
}
"""

const val INCOMING_LETTER_JSON = """
{
  "success": true,
  "result": {
    "id": "il-1", "number": "012/SM/2026", "receivedDate": "2026-11-22", "senderName": "SMK Mitra",
    "senderLetterNumber": "B/7", "senderLetterDate": "2026-11-20", "subject": "Peminjaman aula",
    "nature": "VERY_URGENT",
    "letterType": {"id": "ltd-incoming-loan", "name": "Peminjaman", "followUpEffect": "ROOM_BOOKING"},
    "scans": [{"type": "PHOTO", "key": "scan/a.jpg"}, {"type": "DOCUMENT", "key": "scan/b.pdf"}, null]
  }
}
"""

const val RECIPIENT_OPTIONS_JSON = """
{
  "success": true,
  "result": {
    "positions": [
      {"id": "pos-1", "name": "Waka Kurikulum", "holder": {"id": "user-9", "name": "Bu Ratna"}},
      {"id": "pos-2", "name": "Waka Sarpras", "holder": null}
    ],
    "people": [{"id": "user-3", "name": "Pak Dedi"}]
  }
}
"""

fun dispositionEnvelope(json: String): DispositionEnvelope<DispositionViewDto> =
    dispositionGson.fromJson(json, object : TypeToken<DispositionEnvelope<DispositionViewDto>>() {}.type)

fun dispositionListEnvelope(json: String): DispositionEnvelope<List<DispositionDto?>> =
    dispositionGson.fromJson(json, object : TypeToken<DispositionEnvelope<List<DispositionDto?>>>() {}.type)
