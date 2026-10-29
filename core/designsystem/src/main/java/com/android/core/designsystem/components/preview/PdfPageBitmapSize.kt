package com.android.core.designsystem.components.preview

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

internal data class PdfPageBitmapSize(val width: Int, val height: Int)

/** Two pixels per point keeps an A4 or Letter page sharp at phone width. */
internal const val PDF_PAGE_SCALE = 2.0

/**
 * 16 MB as ARGB_8888. An A3 page at [PDF_PAGE_SCALE] still fits, while an A0 poster or a scan saved at
 * its pixel size would otherwise ask for over 128 MB and kill the process (SG-332).
 */
internal const val PDF_PAGE_MAX_PIXELS = 2048L * 2048L

/** Below the GPU texture limit of most phones, so a long, narrow page still draws. */
internal const val PDF_PAGE_MAX_SIDE = 4096

/**
 * The bitmap a page of [widthPt] x [heightPt] points renders into: [PDF_PAGE_SCALE] pixels per point,
 * shrunk with the aspect ratio kept until it fits both [PDF_PAGE_MAX_PIXELS] and [PDF_PAGE_MAX_SIDE].
 */
internal fun pdfPageBitmapSize(widthPt: Int, heightPt: Int): PdfPageBitmapSize {
    val width = max(widthPt, 1).toDouble()
    val height = max(heightPt, 1).toDouble()
    val scale = minOf(
        PDF_PAGE_SCALE,
        sqrt(PDF_PAGE_MAX_PIXELS / (width * height)),
        PDF_PAGE_MAX_SIDE / max(width, height),
    )
    return PdfPageBitmapSize(
        width = min(max((width * scale).toInt(), 1), PDF_PAGE_MAX_SIDE),
        height = min(max((height * scale).toInt(), 1), PDF_PAGE_MAX_SIDE),
    )
}
