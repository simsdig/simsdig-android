package com.android.feature.violation.data.mapper

import com.android.feature.violation.data.remote.dto.CreateViolationRequest
import com.android.feature.violation.data.remote.dto.ReportStudentDto
import com.android.feature.violation.data.remote.dto.ReviewViolationRequest
import com.android.feature.violation.data.remote.dto.StudentOptionDto
import com.android.feature.violation.data.remote.dto.ViolationMetaDto
import com.android.feature.violation.data.remote.dto.ViolationReportDto
import com.android.feature.violation.data.remote.dto.ViolationTypeDto
import com.android.feature.violation.domain.model.CreateViolationReport
import com.android.feature.violation.domain.model.ReportedStudent
import com.android.feature.violation.domain.model.StudentOption
import com.android.feature.violation.domain.model.ViolationPage
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationReview
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.domain.model.ViolationType
import com.android.feature.violation.domain.model.ViolationTypeRef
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
            students = dto.students.orEmpty().mapNotNull(::toStudent)
        )
    }

    fun toPage(
        items: List<ViolationReport>,
        meta: ViolationMetaDto?,
        requestedPage: Int
    ): ViolationPage<ViolationReport> {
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
}
