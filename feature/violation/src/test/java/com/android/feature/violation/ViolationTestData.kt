package com.android.feature.violation

import com.android.feature.violation.data.remote.dto.StudentOptionsResponse
import com.android.feature.violation.data.remote.dto.ViolationResponse
import com.android.feature.violation.data.remote.dto.ViolationTypesResponse
import com.android.feature.violation.data.remote.dto.ViolationsResponse
import com.google.gson.Gson

const val USER_ID = "usr_reporter"

val LIST_JSON = """
{
  "success": true,
  "message": "OK.",
  "meta": { "total": 3, "page": 1, "limit": 2 },
  "errors": [],
  "result": [
    {
      "id": "vr_1",
      "date": "2026-11-03T00:00:00.000Z",
      "status": "PENDING",
      "description": "Terlambat masuk kelas",
      "photos": ["violations/a.jpg", "violations/b.png"],
      "createdAt": "2026-11-03T02:15:00.000Z",
      "reportedById": "$USER_ID",
      "reviewedById": null,
      "reviewedAt": null,
      "reviewNote": null,
      "violationTypeId": "vt_1",
      "violationType": { "id": "vt_1", "name": "Terlambat", "points": 5 },
      "reportedBy": { "id": "$USER_ID", "name": "Bu Rina" },
      "reviewedBy": null,
      "students": [
        {
          "id": "vrs_1",
          "points": null,
          "student": {
            "id": "stu_1",
            "nisn": "0012345678",
            "user": { "id": "usr_s1", "name": "Andi Saputra", "image": null },
            "class": { "id": "cls_1", "name": "X IPA 1" }
          }
        },
        {
          "id": "vrs_2",
          "points": null,
          "student": {
            "id": "stu_2",
            "nisn": "0012345679",
            "user": { "id": "usr_s2", "name": "Budi Hartono", "image": "users/budi.jpg" },
            "class": null
          }
        }
      ]
    },
    {
      "id": "vr_2",
      "date": "2026-10-30T00:00:00.000Z",
      "status": "REJECTED",
      "description": null,
      "photos": [],
      "createdAt": "2026-10-30T03:00:00.000Z",
      "reportedById": null,
      "reviewedById": "usr_mgr",
      "reviewedAt": "2026-10-31T01:30:00.000Z",
      "reviewNote": "Bukti kurang jelas",
      "violationTypeId": "vt_2",
      "violationType": { "id": "vt_2", "name": "Merokok", "points": 40 },
      "reportedBy": null,
      "reviewedBy": { "id": "usr_mgr", "name": "Pak Waka" },
      "students": []
    }
  ]
}
""".trimIndent()

val DETAIL_JSON = """
{
  "success": true,
  "message": "OK.",
  "meta": {},
  "errors": [],
  "result": {
    "id": "vr_3",
    "date": "2026-11-02T00:00:00.000Z",
    "status": "APPROVED",
    "description": "Berkelahi",
    "photos": ["violations/c.webp"],
    "createdAt": "2026-11-02T04:00:00.000Z",
    "reportedById": "$USER_ID",
    "reviewedById": "usr_mgr",
    "reviewedAt": "2026-11-02T08:00:00.000Z",
    "reviewNote": null,
    "violationTypeId": "vt_3",
    "violationType": { "id": "vt_3", "name": "Berkelahi", "points": 50 },
    "reportedBy": { "id": "$USER_ID", "name": "Bu Rina" },
    "reviewedBy": { "id": "usr_mgr", "name": "Pak Waka" },
    "students": [
      {
        "id": "vrs_9",
        "points": 50,
        "student": {
          "id": "stu_9",
          "nisn": "0099999999",
          "user": { "id": "usr_s9", "name": "Citra Dewi", "image": null },
          "class": { "id": "cls_2", "name": "XI IPS 2" }
        }
      }
    ]
  }
}
""".trimIndent()

val STUDENT_OPTIONS_JSON = """
{
  "success": true,
  "message": "OK.",
  "meta": {},
  "errors": [],
  "result": [
    { "id": "stu_1", "name": "Andi Saputra", "nisn": "0012345678", "className": "X IPA 1" },
    { "id": "stu_2", "name": "Budi Hartono", "nisn": "0012345679", "className": null }
  ]
}
""".trimIndent()

val TYPES_JSON = """
{
  "success": true,
  "message": "OK.",
  "meta": { "total": 3, "page": 1, "limit": 100 },
  "errors": [],
  "result": [
    { "id": "vt_2", "name": "Merokok", "points": 40, "isActive": true, "createdAt": "2026-01-01T00:00:00.000Z", "updatedAt": "2026-01-01T00:00:00.000Z" },
    { "id": "vt_1", "name": "Terlambat", "points": 5, "isActive": true, "createdAt": "2026-01-01T00:00:00.000Z", "updatedAt": "2026-01-01T00:00:00.000Z" },
    { "id": "vt_old", "name": "Lama", "points": 1, "isActive": false, "createdAt": "2026-01-01T00:00:00.000Z", "updatedAt": "2026-01-01T00:00:00.000Z" }
  ]
}
""".trimIndent()

fun errorBody(code: String, field: String, message: String) =
    """{"success":false,"message":"$message","errors":[{"code":"$code","field":"$field","message":"$message"}]}"""

private val gson = Gson()

fun listResponse(): ViolationsResponse = gson.fromJson(LIST_JSON, ViolationsResponse::class.java)
fun detailResponse(): ViolationResponse = gson.fromJson(DETAIL_JSON, ViolationResponse::class.java)
fun studentOptionsResponse(): StudentOptionsResponse = gson.fromJson(STUDENT_OPTIONS_JSON, StudentOptionsResponse::class.java)
fun typesResponse(): ViolationTypesResponse = gson.fromJson(TYPES_JSON, ViolationTypesResponse::class.java)
