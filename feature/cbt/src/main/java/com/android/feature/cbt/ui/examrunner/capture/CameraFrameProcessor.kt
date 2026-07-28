package com.android.feature.cbt.ui.examrunner.capture

import android.graphics.Bitmap
import android.graphics.Matrix
import java.io.ByteArrayOutputStream

/**
 * Rotates [source] upright by [rotationDegrees] (CameraX hands back an unrotated buffer plus the
 * sensor rotation as metadata), center-crops to a 720p 16:9 landscape frame, and JPEG-encodes at
 * as high a quality as fits under [MAX_JPEG_BYTES] — the server does its own lossy compression
 * before storing, per `POST /exam-attempts/{attemptId}/camera`'s "near-lossless, high quality"
 * contract. Recycles every intermediate bitmap, including [source].
 */
internal fun cropAndEncodeCameraFrame(source: Bitmap, rotationDegrees: Int): ByteArray {
    val upright = if (rotationDegrees == 0) {
        source
    } else {
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true).also {
            if (it !== source) source.recycle()
        }
    }

    val cropped = centerCropTo16x9(upright)
    val scaled = if (cropped.width > TARGET_WIDTH || cropped.height > TARGET_HEIGHT) {
        Bitmap.createScaledBitmap(cropped, TARGET_WIDTH, TARGET_HEIGHT, true).also {
            if (it !== cropped) cropped.recycle()
        }
    } else {
        cropped
    }

    return try {
        val outputStream = ByteArrayOutputStream()
        var quality = JPEG_QUALITY_START
        var jpegBytes: ByteArray
        do {
            outputStream.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            jpegBytes = outputStream.toByteArray()
            quality -= 10
        } while (jpegBytes.size > MAX_JPEG_BYTES && quality > 10)
        jpegBytes
    } finally {
        scaled.recycle()
    }
}

/** Extracts the largest centered 16:9 region from [bitmap], regardless of its own orientation —
 *  a portrait phone selfie yields a landscape band across its full width. */
private fun centerCropTo16x9(bitmap: Bitmap): Bitmap {
    val targetRatio = TARGET_WIDTH.toFloat() / TARGET_HEIGHT
    val currentRatio = bitmap.width.toFloat() / bitmap.height

    val (cropWidth, cropHeight) = if (currentRatio > targetRatio) {
        (bitmap.height * targetRatio).toInt() to bitmap.height
    } else {
        bitmap.width to (bitmap.width / targetRatio).toInt()
    }

    val x = (bitmap.width - cropWidth) / 2
    val y = (bitmap.height - cropHeight) / 2
    val result = Bitmap.createBitmap(bitmap, x, y, cropWidth, cropHeight)
    if (result !== bitmap) bitmap.recycle()
    return result
}

private const val TARGET_WIDTH = 1280
private const val TARGET_HEIGHT = 720
private const val JPEG_QUALITY_START = 92

// A safety margin under the API's hard 4MB cap — 720p JPEGs land far below this in practice.
private const val MAX_JPEG_BYTES = 3_800_000
