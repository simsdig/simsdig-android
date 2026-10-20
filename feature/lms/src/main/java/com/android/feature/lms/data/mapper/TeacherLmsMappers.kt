package com.android.feature.lms.data.mapper

import com.android.core.common.Constant
import com.android.feature.lms.data.remote.dto.CourseMemberDto
import com.android.feature.lms.data.remote.dto.CourseTeacherDto
import com.android.feature.lms.data.remote.dto.GradebookDto
import com.android.feature.lms.data.remote.dto.GradebookItemDto
import com.android.feature.lms.data.remote.dto.GradebookRowDto
import com.android.feature.lms.data.remote.dto.ProgressRowDto
import com.android.feature.lms.data.remote.dto.StudentRefDto
import com.android.feature.lms.data.remote.dto.TeacherCourseDto
import com.android.feature.lms.data.remote.dto.TeacherCourseProgressDto
import com.android.feature.lms.domain.model.CourseMember
import com.android.feature.lms.domain.model.CourseProgressReport
import com.android.feature.lms.domain.model.CourseTeacher
import com.android.feature.lms.domain.model.Gradebook
import com.android.feature.lms.domain.model.GradebookItem
import com.android.feature.lms.domain.model.GradebookItemKind
import com.android.feature.lms.domain.model.GradebookRow
import com.android.feature.lms.domain.model.MemberRef
import com.android.feature.lms.domain.model.ProgressTotals
import com.android.feature.lms.domain.model.StudentProgress
import com.android.feature.lms.domain.model.TeacherCourse
import com.android.feature.lms.domain.model.TeacherCourseCounts
import com.android.feature.lms.domain.model.TeacherCourseDetail

/** DTO -> domain mappers for the teacher LMS endpoints. All nullability absorbed here. */

private fun String?.asAssetUrl(): String = this?.takeIf { it.isNotBlank() }?.let { Constant.getAssetUrl(it) } ?: ""

fun TeacherCourseDto.toDomain(): TeacherCourse = TeacherCourse(
    id = id.orEmpty(),
    title = title.orEmpty(),
    subjectName = subject?.name.orEmpty(),
    subjectCode = subject?.code.orEmpty(),
    className = clazz?.name.orEmpty(),
    grade = grade ?: clazz?.grade ?: 0,
    academicYear = academicYear ?: clazz?.academicYear.orEmpty(),
    status = status.orEmpty(),
    coverImage = coverImage.asAssetUrl(),
    ownerName = owner?.name.orEmpty(),
    ownerImage = owner?.image.asAssetUrl(),
    isOwned = isOwned ?: false,
    isCoTeacher = isCoTeacher ?: false,
    counts = TeacherCourseCounts(
        students = counts?.students ?: 0,
        materials = counts?.materials ?: 0,
        quizzes = counts?.quizzes ?: 0,
        assignments = counts?.assignments ?: 0,
    ),
)

fun TeacherCourseDto.toDetail(): TeacherCourseDetail = TeacherCourseDetail(
    course = toDomain(),
    description = description.orEmpty(),
    teachers = teachers?.map { it.toDomain() }.orEmpty(),
    archivedAt = archivedAt,
    requestNote = requestNote,
    rejectionReason = rejectionReason,
    reviewedAt = reviewedAt,
)

fun CourseTeacherDto.toDomain(): CourseTeacher = CourseTeacher(
    teacherId = teacherId.orEmpty(),
    name = name.orEmpty(),
    email = email.orEmpty(),
    image = image.asAssetUrl(),
    isOwner = isOwner ?: false,
    addedAt = addedAt,
)

fun CourseMemberDto.toDomain(): CourseMember = CourseMember(
    id = id.orEmpty(),
    name = name.orEmpty(),
    nisn = nisn.orEmpty(),
    nipd = nipd.orEmpty(),
    imageUrl = image.asAssetUrl(),
    rombel = rombel.orEmpty(),
)

fun StudentRefDto.toDomain(): MemberRef = MemberRef(
    id = id.orEmpty(),
    name = name.orEmpty(),
    nisn = nisn.orEmpty(),
    imageUrl = image.asAssetUrl(),
)

fun TeacherCourseProgressDto.toDomain(): CourseProgressReport = CourseProgressReport(
    totals = ProgressTotals(
        materials = totals?.materials ?: 0,
        quizzes = totals?.quizzes ?: 0,
        assignments = totals?.assignments ?: 0,
    ),
    rows = rows?.map { it.toDomain() }.orEmpty(),
)

fun ProgressRowDto.toDomain(): StudentProgress = StudentProgress(
    student = (member ?: student)?.toDomain() ?: MemberRef(id = "", name = ""),
    materialsCompleted = materialsCompleted ?: 0,
    quizzesCompleted = quizzesCompleted ?: 0,
    assignmentsSubmitted = assignmentsSubmitted ?: 0,
    progress = progress ?: 0,
)

fun GradebookDto.toDomain(): Gradebook = Gradebook(
    items = items?.map { it.toDomain() }.orEmpty(),
    rows = rows?.map { it.toDomain() }.orEmpty(),
)

fun GradebookItemDto.toDomain(): GradebookItem = GradebookItem(
    id = id.orEmpty(),
    kind = GradebookItemKind.fromString(kind),
    title = title.orEmpty(),
    maxScore = maxScore ?: 100,
    label = label?.trim()?.takeIf { it.isNotEmpty() },
)

fun GradebookRowDto.toDomain(): GradebookRow {
    // One entry per item, so a score and its missing flag always come from the same entry.
    val byItem = scores?.associateBy { it.itemId.orEmpty() }.orEmpty()
    return GradebookRow(
        student = (member ?: student)?.toDomain() ?: MemberRef(id = "", name = ""),
        scores = byItem.mapValues { it.value.score },
        average = average,
        missing = byItem.filterValues { it.missing == true }.keys,
    )
}
