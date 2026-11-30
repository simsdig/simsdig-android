@file:Suppress("ExifInterface")

package com.android.feature.letter.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.Log
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Brings a picked or scanned image under the 2 MiB `/presigned` ceiling for `DISPOSITION` uploads. */
internal object DispositionImage {

    private const val TAG = "DispositionImage"

    const val MAX_BYTES = 2 * 1024 * 1024

    private val EDGE_STEPS = listOf(2000, 1400, 1000)
    private const val INITIAL_QUALITY = 85
    private const val MIN_QUALITY = 40
    private const val QUALITY_STEP = 10

    /** Null when the bytes are not an image or even the smallest step stays over [MAX_BYTES]. */
    fun compress(bytes: ByteArray): ByteArray? {
        for (edge in EDGE_STEPS) {
            val encoded = runCatching { reencode(bytes, edge) }.getOrElse { error ->
                Log.w(TAG, "could not re-encode the image", error)
                return null
            } ?: return null
            if (encoded.size <= MAX_BYTES) return encoded
        }
        return null
    }

    private fun reencode(bytes: ByteArray, maxEdge: Int): ByteArray? {
        val decoded = decodeDownscaled(bytes, maxEdge) ?: return null
        val upright = decoded.upright(bytes)
        val encoded = encodeUnderLimit(MAX_BYTES, INITIAL_QUALITY, MIN_QUALITY, QUALITY_STEP) { upright.encodeJpeg(it) }
        if (upright !== decoded) upright.recycle()
        decoded.recycle()
        return encoded
    }

    private fun decodeDownscaled(bytes: ByteArray, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = 1
            while (longest / (inSampleSize * 2) >= maxEdge) inSampleSize *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        val edge = max(decoded.width, decoded.height)
        if (edge <= maxEdge) return decoded

        val scale = maxEdge.toFloat() / edge
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).roundToInt().coerceAtLeast(1),
            (decoded.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    // Re-encoding drops EXIF, so the rotation is baked into the pixels or a portrait scan arrives sideways.
    private fun Bitmap.upright(original: ByteArray): Bitmap {
        val orientation = runCatching {
            ByteArrayInputStream(original).use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val (degrees, mirrored) = when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> 0 to true
            ExifInterface.ORIENTATION_ROTATE_180 -> 180 to false
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180 to true
            ExifInterface.ORIENTATION_TRANSPOSE -> 90 to true
            ExifInterface.ORIENTATION_ROTATE_90 -> 90 to false
            ExifInterface.ORIENTATION_TRANSVERSE -> 270 to true
            ExifInterface.ORIENTATION_ROTATE_270 -> 270 to false
            else -> return this
        }
        val matrix = Matrix().apply {
            postRotate(degrees.toFloat())
            if (mirrored) postScale(-1f, 1f)
        }
        return runCatching { Bitmap.createBitmap(this, 0, 0, width, height, matrix, true) }.getOrDefault(this)
    }

    private fun Bitmap.encodeJpeg(quality: Int): ByteArray =
        ByteArrayOutputStream().use { out ->
            compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
}

/**
 * Steps [encode] down from [startQuality] until the result fits [limit]; null when even
 * [minQuality] does not, so the caller can try a smaller picture instead of uploading a refusal.
 */
internal fun encodeUnderLimit(
    limit: Int,
    startQuality: Int,
    minQuality: Int,
    step: Int,
    encode: (quality: Int) -> ByteArray,
): ByteArray? {
    var quality = startQuality
    while (true) {
        val encoded = encode(quality)
        if (encoded.size <= limit) return encoded
        if (quality <= minQuality) return null
        quality = (quality - step).coerceAtLeast(minQuality)
    }
}
