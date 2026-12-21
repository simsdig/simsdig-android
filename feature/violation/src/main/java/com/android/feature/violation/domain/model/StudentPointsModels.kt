package com.android.feature.violation.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Core's lifetime cap; only used when a payload leaves `limit` out, since Core sends it on every row. */
const val DEFAULT_POINT_LIMIT = 100

/** The web's `violationStudentStatus`: a label for how close a total is to the cap, with no server counterpart. */
enum class PointBand(val label: String) {
    SAFE("Aman"),
    NEAR_LIMIT("Mendekati Batas Maksimal"),
    AT_LIMIT("Mencapai Batas Maksimal");

    companion object {
        private const val WARNING_RATIO = 0.8

        fun of(points: Int, limit: Int): PointBand = when {
            points >= limit -> AT_LIMIT
            points >= limit * WARNING_RATIO -> NEAR_LIMIT
            else -> SAFE
        }
    }
}

/** The web's `violationPointColor`, which colours the total itself on a finer scale than [PointBand]. */
enum class PointTone {
    CLEAN, SOME, HALF, AT_LIMIT;

    companion object {
        fun of(points: Int, limit: Int): PointTone = when {
            points >= limit -> AT_LIMIT
            points >= limit / 2.0 -> HALF
            points > 0 -> SOME
            else -> CLEAN
        }
    }
}

data class StudentPoints(
    val studentId: String,
    val name: String,
    val nisn: String,
    val className: String?,
    /** Approved report points minus every reduction; Core never lets it go below 0. */
    val points: Int,
    val limit: Int
) {
    val band: PointBand get() = PointBand.of(points, limit)
    val tone: PointTone get() = PointTone.of(points, limit)
}

data class PointReduction(
    val id: String,
    val points: Int,
    val reason: String,
    val createdAt: Instant,
    val recorderName: String?,
    val achievementName: String?
)

data class StudentPointsDetail(
    val student: StudentPoints,
    /** Every report naming the student, whatever its status: pending and rejected ones add nothing to the total. */
    val history: List<ViolationReport>,
    val reductions: List<PointReduction>
) {
    /** Core refuses a reduction larger than the total, so at 0 there is nothing left to take off. */
    val canReduce: Boolean get() = student.points > 0

    /**
     * The web's history dialog: one timeline by school day, a report on the day it happened and a
     * reduction on the day it was recorded, then newest filed first within that day.
     */
    fun timeline(zone: ZoneId = SchoolCalendar.DEFAULT_ZONE): List<StudentHistoryEntry> {
        val reports = history.map { report ->
            StudentHistoryEntry.Report(
                report = report,
                day = report.date,
                createdAt = report.createdAt,
                contribution = report.students.firstOrNull { it.id == student.studentId }?.points
            )
        }
        val cuts = reductions.map { reduction ->
            StudentHistoryEntry.Reduction(
                reduction = reduction,
                day = reduction.createdAt.atZone(zone).toLocalDate(),
                createdAt = reduction.createdAt
            )
        }
        return (reports + cuts).sortedWith(
            compareByDescending<StudentHistoryEntry> { it.day }
                .thenByDescending { it.createdAt ?: Instant.EPOCH }
        )
    }
}

/** "X-2" before "X-10": rombel names carry a running number, and a plain string sort would put 10 first. */
internal fun compareNatural(a: String, b: String): Int {
    val chunks = Regex("\\d+|\\D+")
    val left = chunks.findAll(a).map { it.value }.toList()
    val right = chunks.findAll(b).map { it.value }.toList()
    for (i in 0 until minOf(left.size, right.size)) {
        val x = left[i]
        val y = right[i]
        val result = if (x[0].isDigit() && y[0].isDigit()) {
            x.trimStart('0').length.compareTo(y.trimStart('0').length).takeIf { it != 0 }
                ?: x.trimStart('0').compareTo(y.trimStart('0'))
        } else {
            x.compareTo(y, ignoreCase = true)
        }
        if (result != 0) return result
    }
    return left.size.compareTo(right.size)
}

sealed interface StudentHistoryEntry {
    val key: String
    val day: LocalDate
    val createdAt: Instant?

    data class Report(
        val report: ViolationReport,
        override val day: LocalDate,
        override val createdAt: Instant?,
        /** This student's snapshot on the report: null until approval, and a report may name several students. */
        val contribution: Int?
    ) : StudentHistoryEntry {
        override val key: String get() = "report-${report.id}"
    }

    data class Reduction(
        val reduction: PointReduction,
        override val day: LocalDate,
        override val createdAt: Instant
    ) : StudentHistoryEntry {
        override val key: String get() = "reduction-${reduction.id}"
    }
}

data class StudentPointsFilter(
    val search: String? = null,
    val classId: String? = null,
    val atLimitOnly: Boolean = false
) {
    val effectiveSearch: String?
        get() = search?.trim()?.takeIf { it.length >= ViolationRules.SEARCH_MIN_LENGTH }
}

data class ClassOption(
    val id: String,
    val name: String,
    val academicStartYear: Int? = null,
    val label: String = name
)

/**
 * Core lists every academic year's rombels, and names repeat from year to year: newest year first,
 * and the year is named only when the list holds more than one, so two "X IPA 1" can be told apart.
 */
fun List<ClassOption>.forFilter(): List<ClassOption> {
    val namesYear = map { it.academicStartYear }.distinct().size > 1
    return sortedWith(
        compareByDescending<ClassOption> { it.academicStartYear ?: Int.MIN_VALUE }
            .thenComparator { a, b -> compareNatural(a.name, b.name) }
    )
        .map { option ->
            val year = option.academicStartYear
            option.copy(label = if (namesYear && year != null) "${option.name} · $year/${year + 1}" else option.name)
        }
}

data class AchievementOption(
    val id: String,
    val name: String,
    val date: LocalDate?
)

data class NewPointReduction(
    val points: Int,
    val reason: String,
    val achievementId: String?,
    /** One per opening of the form and resent on every retry of it, so a lost response cannot record it twice. */
    val idempotencyKey: String
)
