package com.android.feature.violation

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.ReportedStudent
import com.android.feature.violation.domain.model.ViolationPage
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.domain.model.ViolationTypeRef
import java.time.LocalDate

const val OWNER_ID = "usr_owner"

fun student(index: Int, points: Int? = null) = ReportedStudent(
    id = "stu_$index",
    name = "Siswa $index",
    nisn = "00000000$index",
    className = "X IPA 1",
    points = points
)

fun report(
    id: String,
    status: ViolationStatus = ViolationStatus.PENDING,
    reportedById: String? = OWNER_ID,
    students: Int = 1,
    reviewNote: String? = null
) = ViolationReport(
    id = id,
    date = LocalDate.of(2026, 12, 16),
    status = status,
    description = "Terlambat",
    photos = listOf("violations/$id.jpg"),
    reviewNote = reviewNote,
    reportedById = reportedById,
    reporterName = "Bu Rina",
    reviewerName = null,
    type = ViolationTypeRef(id = "vt_1", name = "Terlambat", points = 5),
    students = List(students) { student(it) }
)

fun pageOf(vararg ids: String, page: Int = 1, hasMore: Boolean = false) = Resource.Success(
    ViolationPage(items = ids.map { report(it) }, page = page, total = ids.size, hasMore = hasMore)
)

fun <T> failure(message: String, code: String? = null) = Resource.Error<T>(message = message, code = code)
