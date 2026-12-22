package com.android.feature.violation

import com.android.feature.violation.data.remote.dto.AchievementOptionsResponse
import com.android.feature.violation.data.remote.dto.ClassOptionsResponse
import com.android.feature.violation.data.remote.dto.OwnViolationPointsResponse
import com.android.feature.violation.data.remote.dto.PointReductionResponse
import com.android.feature.violation.data.remote.dto.StudentPointsDetailResponse
import com.android.feature.violation.data.remote.dto.StudentPointsResponse
import com.android.feature.violation.domain.model.PointReduction
import com.android.feature.violation.domain.model.StudentPoints
import com.android.feature.violation.domain.model.StudentPointsDetail
import com.google.gson.Gson
import java.time.Instant

val STUDENT_POINTS_JSON = """
{
  "success": true,
  "message": "OK.",
  "meta": { "total": 41, "page": 1, "limit": 20 },
  "errors": [],
  "result": [
    { "studentId": "stu_1", "name": "Andi Saputra", "nisn": "0012345678", "image": null, "className": "X IPA 1", "points": 100, "atLimit": true, "limit": 100 },
    { "studentId": "stu_2", "name": "Budi Hartono", "nisn": "0012345679", "image": "users/budi.jpg", "className": null, "points": 80, "atLimit": false, "limit": 100 },
    { "studentId": "", "name": "Tanpa Id", "nisn": "0", "image": null, "className": null, "points": 0, "atLimit": false, "limit": 100 },
    { "studentId": "stu_3", "name": "Citra Dewi", "nisn": "0012345670", "image": null, "className": "XI IPS 2", "points": 0, "atLimit": false, "limit": 100 }
  ]
}
""".trimIndent()

val STUDENT_DETAIL_JSON = """
{
  "success": true,
  "message": "OK.",
  "meta": {},
  "errors": [],
  "result": {
    "studentId": "stu_9",
    "name": "Citra Dewi",
    "nisn": "0099999999",
    "image": null,
    "className": "XI IPS 2",
    "points": 45,
    "atLimit": false,
    "limit": 100,
    "history": [
      {
        "id": "vr_3",
        "date": "2026-11-02T00:00:00.000Z",
        "status": "APPROVED",
        "description": "Berkelahi",
        "photos": ["violations/c.webp"],
        "createdAt": "2026-11-02T04:00:00.000Z",
        "reportedById": "usr_reporter",
        "reviewedById": "usr_mgr",
        "reviewedAt": "2026-11-02T08:00:00.000Z",
        "reviewNote": null,
        "violationTypeId": "vt_3",
        "violationType": { "id": "vt_3", "name": "Berkelahi", "points": 50 },
        "reportedBy": { "id": "usr_reporter", "name": "Bu Rina" },
        "reviewedBy": { "id": "usr_mgr", "name": "Pak Waka" },
        "students": [
          { "id": "vrs_9", "points": 50, "student": { "id": "stu_9", "nisn": "0099999999", "user": { "id": "usr_s9", "name": "Citra Dewi", "image": null }, "class": { "id": "cls_2", "name": "XI IPS 2" } } },
          { "id": "vrs_10", "points": 50, "student": { "id": "stu_10", "nisn": "0099999998", "user": { "id": "usr_s10", "name": "Dodi", "image": null }, "class": null } }
        ]
      },
      {
        "id": "vr_4",
        "date": "2026-11-05T00:00:00.000Z",
        "status": "PENDING",
        "description": null,
        "photos": [],
        "createdAt": "2026-11-05T01:00:00.000Z",
        "reportedById": "usr_reporter",
        "reviewedById": null,
        "reviewedAt": null,
        "reviewNote": null,
        "violationTypeId": "vt_1",
        "violationType": { "id": "vt_1", "name": "Terlambat", "points": 5 },
        "reportedBy": { "id": "usr_reporter", "name": "Bu Rina" },
        "reviewedBy": null,
        "students": [
          { "id": "vrs_11", "points": null, "student": { "id": "stu_9", "nisn": "0099999999", "user": { "id": "usr_s9", "name": "Citra Dewi", "image": null }, "class": null } }
        ]
      }
    ],
    "reductions": [
      {
        "id": "red_1",
        "points": 5,
        "reason": "  Juara lomba debat  ",
        "createdAt": "2026-11-04T23:30:00.000Z",
        "recordedBy": { "id": "usr_mgr", "name": "Pak Waka" },
        "achievement": { "id": "ach_1", "name": "Lomba Debat Provinsi" }
      },
      {
        "id": "red_2",
        "points": 0,
        "reason": "rusak",
        "createdAt": "2026-11-04T00:00:00.000Z",
        "recordedBy": null,
        "achievement": null
      }
    ]
  }
}
""".trimIndent()

val ACHIEVEMENT_OPTIONS_JSON = """
{
  "success": true,
  "message": "OK.",
  "meta": {},
  "errors": [],
  "result": [
    { "id": "ach_1", "name": "Lomba Debat Provinsi", "level": "PROVINSI", "rank": 1, "date": "2026-10-20T00:00:00.000Z" },
    { "id": "ach_2", "name": "", "level": "NASIONAL", "rank": 2, "date": "2026-09-01T00:00:00.000Z" }
  ]
}
""".trimIndent()

val REDUCTION_JSON = """
{
  "success": true,
  "message": "Pengurangan poin berhasil dicatat",
  "meta": {},
  "errors": [],
  "result": {
    "id": "red_9",
    "points": 5,
    "reason": "Juara lomba",
    "createdAt": "2026-12-21T03:00:00.000Z",
    "recordedBy": { "id": "usr_mgr", "name": "Pak Waka" },
    "achievement": null
  }
}
""".trimIndent()

val CLASSES_JSON = """
{
  "success": true,
  "message": "OK.",
  "meta": { "total": 2, "page": 1, "limit": 100 },
  "errors": [],
  "result": [
    { "id": "cls_2", "name": "XI IPS 2", "grade": 11 },
    { "id": "cls_1", "name": "X IPA 1", "grade": 10 }
  ]
}
""".trimIndent()

private val gson = Gson()

fun studentPointsResponse(): StudentPointsResponse = gson.fromJson(STUDENT_POINTS_JSON, StudentPointsResponse::class.java)
fun studentDetailResponse(): StudentPointsDetailResponse =
    gson.fromJson(STUDENT_DETAIL_JSON, StudentPointsDetailResponse::class.java)
fun achievementOptionsResponse(): AchievementOptionsResponse =
    gson.fromJson(ACHIEVEMENT_OPTIONS_JSON, AchievementOptionsResponse::class.java)
fun reductionResponse(): PointReductionResponse = gson.fromJson(REDUCTION_JSON, PointReductionResponse::class.java)
fun classesResponse(): ClassOptionsResponse = gson.fromJson(CLASSES_JSON, ClassOptionsResponse::class.java)

/** `GET /api/violations/me` as Core sends it: the envelope with the total and the cap, nothing else. */
val OWN_POINTS_JSON = """
{
  "success": true,
  "message": "OK.",
  "meta": {},
  "errors": [],
  "result": { "totalPoints": 25, "limit": 100 }
}
"""

fun ownPointsResponse(json: String = OWN_POINTS_JSON): OwnViolationPointsResponse =
    gson.fromJson(json, OwnViolationPointsResponse::class.java)

fun studentPoints(id: String = "stu_1", points: Int = 40, limit: Int = 100) = StudentPoints(
    studentId = id,
    name = "Siswa $id",
    nisn = "0000000001",
    className = "X IPA 1",
    points = points,
    limit = limit
)

fun reduction(id: String, points: Int = 5, createdAt: String = "2026-12-16T03:00:00Z") = PointReduction(
    id = id,
    points = points,
    reason = "Prestasi",
    createdAt = Instant.parse(createdAt),
    recorderName = "Pak Waka",
    achievementName = null
)

fun studentDetail(points: Int = 40) = StudentPointsDetail(
    student = studentPoints(points = points),
    history = emptyList(),
    reductions = emptyList()
)
