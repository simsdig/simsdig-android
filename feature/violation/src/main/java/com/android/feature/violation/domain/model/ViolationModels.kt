package com.android.feature.violation.domain.model

import java.time.Instant
import java.time.LocalDate

enum class ViolationStatus(val wire: String) {
    PENDING("PENDING"),
    APPROVED("APPROVED"),
    REJECTED("REJECTED");

    companion object {
        fun fromWire(value: String?): ViolationStatus? = entries.firstOrNull { it.wire == value?.trim() }
    }
}

data class ViolationTypeRef(
    val id: String,
    val name: String,
    val points: Int
)

data class ReportedStudent(
    val id: String,
    val name: String,
    val nisn: String,
    val className: String?,
    /** Null until a manager approves the report: the type's weight is snapshotted at approval. */
    val points: Int?
)

data class ViolationReport(
    val id: String,
    val date: LocalDate,
    val status: ViolationStatus,
    val description: String?,
    /** Storage keys, in the order the reporter attached them; resolve through `AssetUrlResolver`. */
    val photos: List<String>,
    val reviewNote: String?,
    val reportedById: String?,
    val reporterName: String?,
    val reviewerName: String?,
    val type: ViolationTypeRef,
    val students: List<ReportedStudent>,
    /** When it was filed; orders reports that share a [date]. */
    val createdAt: Instant? = null
) {
    fun isOwnedBy(userId: String?): Boolean = userId != null && reportedById == userId

    /** Core refuses anything else: a decided report is the audit trail, and only its reporter or a manager may delete it. */
    fun canBeDeletedBy(userId: String?, isManager: Boolean = false): Boolean =
        status == ViolationStatus.PENDING && (isManager || isOwnedBy(userId))

    /** A decision is final on Core, so only a report still waiting can be reviewed. */
    fun canBeReviewedBy(isManager: Boolean): Boolean = isManager && status == ViolationStatus.PENDING
}

data class ViolationType(
    val id: String,
    val name: String,
    val points: Int
)

data class StudentOption(
    val id: String,
    val name: String,
    val nisn: String,
    val className: String?
)

data class CreateViolationReport(
    val violationTypeId: String,
    val studentIds: List<String>,
    val date: LocalDate,
    val description: String?,
    val photoKeys: List<String>
)

data class ViolationPage<T>(
    val items: List<T>,
    val page: Int,
    val total: Int,
    val hasMore: Boolean
)

data class ViolationReportFilter(
    val search: String? = null,
    val status: ViolationStatus? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null
) {
    /** Core rejects a search shorter than [ViolationRules.SEARCH_MIN_LENGTH], so a shorter one is not sent at all. */
    val effectiveSearch: String?
        get() = search?.trim()?.takeIf { it.length >= ViolationRules.SEARCH_MIN_LENGTH }
}

sealed interface ViolationReview {
    data object Approve : ViolationReview

    /** Core refuses a rejection without a note: the reporter sees only the decision and this reason. */
    data class Reject(val note: String) : ViolationReview
}
