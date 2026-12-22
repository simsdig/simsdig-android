package com.android.feature.violation.data.mapper

import com.android.feature.violation.data.remote.dto.AchievementOptionDto
import com.android.feature.violation.data.remote.dto.ClassOptionDto
import com.android.feature.violation.data.remote.dto.OwnViolationPointsDto
import com.android.feature.violation.data.remote.dto.CreatePointReductionRequest
import com.android.feature.violation.data.remote.dto.CreateViolationRequest
import com.android.feature.violation.data.remote.dto.PointReductionDto
import com.android.feature.violation.data.remote.dto.ReportStudentDto
import com.android.feature.violation.data.remote.dto.ReviewViolationRequest
import com.android.feature.violation.data.remote.dto.StudentOptionDto
import com.android.feature.violation.data.remote.dto.StudentPointsDetailDto
import com.android.feature.violation.data.remote.dto.StudentPointsDto
import com.android.feature.violation.data.remote.dto.ViolationMetaDto
import com.android.feature.violation.data.remote.dto.ViolationReportDto
import com.android.feature.violation.data.remote.dto.ViolationTypeDto
import com.android.feature.violation.domain.model.AchievementOption
import com.android.feature.violation.domain.model.ClassOption
import com.android.feature.violation.domain.model.CreateViolationReport
import com.android.feature.violation.domain.model.DEFAULT_POINT_LIMIT
import com.android.feature.violation.domain.model.NewPointReduction
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.feature.violation.domain.model.PointReduction
import com.android.feature.violation.domain.model.ReportedStudent
import com.android.feature.violation.domain.model.StudentOption
import com.android.feature.violation.domain.model.StudentPoints
import com.android.feature.violation.domain.model.StudentPointsDetail
import com.android.feature.violation.domain.model.ViolationPage
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationReview
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.domain.model.ViolationType
import com.android.feature.violation.domain.model.ViolationTypeRef
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

object ViolationMapper {

    fun toRequest(create: CreateViolationReport): CreateViolationRequest = CreateViolationRequest(
        violationTypeId = create.violationTypeId,
        studentIds = create.studentIds.distinct(),
        date = create.date.toString(),
        description = create.description?.trim()?.takeIf { it.isNotEmpty() },
        photos = create.photoKeys
    )

    /**
     * A report with no id, an unreadable day, an unknown status or no type is dropped rather than
     * guessed at: an invented status would offer Hapus on a report Core has already decided.
     */
    fun toReport(dto: ViolationReportDto?): ViolationReport? {
        dto ?: return null
        val id = dto.id?.takeIf { it.isNotBlank() } ?: return null
        val date = parseDay(dto.date) ?: return null
        val status = ViolationStatus.fromWire(dto.status) ?: return null
        val type = toTypeRef(dto.violationType, dto.violationTypeId) ?: return null

        return ViolationReport(
            id = id,
            date = date,
            status = status,
            description = dto.description?.trim()?.takeIf { it.isNotEmpty() },
            photos = dto.photos.orEmpty().mapNotNull { it?.takeIf(String::isNotBlank) },
            reviewNote = dto.reviewNote?.trim()?.takeIf { it.isNotEmpty() },
            reportedById = dto.reportedById?.takeIf { it.isNotBlank() } ?: dto.reportedBy?.id,
            reporterName = dto.reportedBy?.name?.takeIf { it.isNotBlank() },
            reviewerName = dto.reviewedBy?.name?.takeIf { it.isNotBlank() },
            type = type,
            students = dto.students.orEmpty().mapNotNull(::toStudent),
            createdAt = parseInstant(dto.createdAt)
        )
    }

    fun <T> toPage(
        items: List<T>,
        meta: ViolationMetaDto?,
        requestedPage: Int
    ): ViolationPage<T> {
        val page = meta?.page ?: requestedPage
        val limit = meta?.limit
        val total = meta?.total ?: ((page - 1) * (limit ?: items.size) + items.size)
        val hasMore = meta?.total != null && limit != null && page * limit < total
        return ViolationPage(items = items, page = page, total = total, hasMore = hasMore)
    }

    fun toTypes(dtos: List<ViolationTypeDto?>?): List<ViolationType> = dtos.orEmpty().mapNotNull { dto ->
        dto ?: return@mapNotNull null
        if (dto.isActive == false) return@mapNotNull null
        val id = dto.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        ViolationType(id = id, name = name, points = dto.points ?: 0)
    }

    fun toStudentOptions(dtos: List<StudentOptionDto?>?): List<StudentOption> = dtos.orEmpty().mapNotNull { dto ->
        dto ?: return@mapNotNull null
        val id = dto.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        StudentOption(
            id = id,
            name = name,
            nisn = dto.nisn.orEmpty(),
            className = dto.className?.takeIf { it.isNotBlank() }
        )
    }

    private fun toTypeRef(dto: ViolationTypeDto?, fallbackId: String?): ViolationTypeRef? {
        val id = dto?.id?.takeIf { it.isNotBlank() } ?: fallbackId?.takeIf { it.isNotBlank() } ?: return null
        return ViolationTypeRef(id = id, name = dto?.name.orEmpty(), points = dto?.points ?: 0)
    }

    /** A student whose account was deleted has no `user`; a nameless row would only inflate the count, so it is left out. */
    private fun toStudent(dto: ReportStudentDto?): ReportedStudent? {
        val student = dto?.student ?: return null
        val id = student.id?.takeIf { it.isNotBlank() } ?: return null
        val name = student.user?.name?.takeIf { it.isNotBlank() } ?: return null
        return ReportedStudent(
            id = id,
            name = name,
            nisn = student.nisn.orEmpty(),
            className = student.classRoom?.name?.takeIf { it.isNotBlank() },
            points = dto.points
        )
    }

    /** Core stores the school day as UTC midnight, so the first ten characters already are that day on any phone zone. */
    private fun parseDay(raw: String?): LocalDate? {
        val text = raw?.trim()?.take(10)?.takeIf { it.length == 10 } ?: return null
        return try {
            LocalDate.parse(text)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun toReviewRequest(review: ViolationReview): ReviewViolationRequest = when (review) {
        ViolationReview.Approve -> ReviewViolationRequest(status = ViolationStatus.APPROVED.wire)
        is ViolationReview.Reject -> ReviewViolationRequest(status = ViolationStatus.REJECTED.wire, note = review.note)
    }

    /** A row with no id or name cannot be opened or recognised, so it is dropped rather than shown blank. */
    fun toStudentPoints(dto: StudentPointsDto?): StudentPoints? {
        dto ?: return null
        return studentPoints(dto.studentId, dto.name, dto.nisn, dto.className, dto.points, dto.limit)
    }

    /** No total means nothing to show: a missing `totalPoints` is not read as a clean record. */
    fun toOwnPoints(dto: OwnViolationPointsDto?): OwnViolationPoints? {
        val total = dto?.totalPoints ?: return null
        return OwnViolationPoints(
            totalPoints = total.coerceAtLeast(0),
            limit = dto.limit?.takeIf { it > 0 } ?: DEFAULT_POINT_LIMIT
        )
    }

    /** History rows go through [toReport], so a report Core sent with an unknown status is left out, as in the list. */
    fun toStudentPointsDetail(dto: StudentPointsDetailDto?): StudentPointsDetail? {
        dto ?: return null
        val student = studentPoints(dto.studentId, dto.name, dto.nisn, dto.className, dto.points, dto.limit)
            ?: return null
        return StudentPointsDetail(
            student = student,
            history = dto.history.orEmpty().mapNotNull(::toReport),
            reductions = dto.reductions.orEmpty().mapNotNull(::toReduction)
        )
    }

    /** A reduction is final and takes points off the total, so one with no positive amount or no time would misstate it. */
    fun toReduction(dto: PointReductionDto?): PointReduction? {
        dto ?: return null
        val id = dto.id?.takeIf { it.isNotBlank() } ?: return null
        val points = dto.points?.takeIf { it > 0 } ?: return null
        val createdAt = parseInstant(dto.createdAt) ?: return null
        return PointReduction(
            id = id,
            points = points,
            reason = dto.reason?.trim().orEmpty(),
            createdAt = createdAt,
            recorderName = dto.recordedBy?.name?.takeIf { it.isNotBlank() },
            achievementName = dto.achievement?.name?.takeIf { it.isNotBlank() }
        )
    }

    fun toAchievementOptions(dtos: List<AchievementOptionDto?>?): List<AchievementOption> =
        dtos.orEmpty().mapNotNull { dto ->
            dto ?: return@mapNotNull null
            val id = dto.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            AchievementOption(id = id, name = name, date = parseDay(dto.date))
        }

    fun toClassOptions(dtos: List<ClassOptionDto?>?): List<ClassOption> = dtos.orEmpty().mapNotNull { dto ->
        dto ?: return@mapNotNull null
        val id = dto.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        ClassOption(id = id, name = name, academicStartYear = dto.academicStartYear)
    }

    fun toReductionRequest(reduction: NewPointReduction): CreatePointReductionRequest = CreatePointReductionRequest(
        points = reduction.points,
        reason = reduction.reason.trim(),
        achievementId = reduction.achievementId,
        idempotencyKey = reduction.idempotencyKey
    )

    private fun studentPoints(
        studentId: String?,
        name: String?,
        nisn: String?,
        className: String?,
        points: Int?,
        limit: Int?
    ): StudentPoints? {
        val id = studentId?.takeIf { it.isNotBlank() } ?: return null
        val shownName = name?.takeIf { it.isNotBlank() } ?: return null
        return StudentPoints(
            studentId = id,
            name = shownName,
            nisn = nisn.orEmpty(),
            className = className?.takeIf { it.isNotBlank() },
            points = (points ?: 0).coerceAtLeast(0),
            limit = limit?.takeIf { it > 0 } ?: DEFAULT_POINT_LIMIT
        )
    }

    private fun parseInstant(raw: String?): Instant? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return try {
            Instant.parse(text)
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
