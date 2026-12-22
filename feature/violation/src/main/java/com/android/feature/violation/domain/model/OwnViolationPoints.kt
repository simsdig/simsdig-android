package com.android.feature.violation.domain.model

/**
 * A student's own total as `GET /api/violations/me` gives it: the figure and the cap, nothing else.
 * By design the student never sees the reports, the reductions or the photos behind it.
 */
data class OwnViolationPoints(
    /** Approved report points minus every reduction, the figure the student's row on Poin Siswa shows. */
    val totalPoints: Int,
    val limit: Int
) {
    val band: PointBand get() = PointBand.of(totalPoints, limit)
    val tone: PointTone get() = PointTone.of(totalPoints, limit)

    /** The bar's fill: Core never stops a total at the cap, but the bar cannot fill past it. */
    val progress: Float get() = (totalPoints.toFloat() / limit).coerceIn(0f, 1f)
}
