package com.android.feature.cbt.ui.examrunner.capture

import android.graphics.Bitmap
import android.graphics.Matrix
import java.io.ByteArrayOutputStream

/** Recycles every intermediate bitmap, including [source]. CameraX hands back an unrotated buffer plus rotation metadata. */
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

private const val MAX_JPEG_BYTES = 3_800_000
