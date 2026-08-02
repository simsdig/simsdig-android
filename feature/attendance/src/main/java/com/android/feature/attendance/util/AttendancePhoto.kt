package com.android.feature.attendance.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.Log
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Everything the attendance selfie needs in order to survive `POST /presigned`, in one place —
 * three call sites (the screen, its pre-submit retry, and the offline replay worker) used to repeat
 * the upload parameters independently, which is how all three came to send the same wrong `type`.
 */
internal object AttendancePhoto {

    private const val TAG = "AttendancePhoto"

    /**
     * The `type` sent to `POST /presigned` for a punch photo.
     *
     * ATTENDANCE was missing from /presigned's request enum when this flow was first written, so it
     * borrowed DOCUMENT the way the achievement feature does. The enum gained ATTENDANCE since, and
     * the borrowed type is no longer harmless: only `type=ATTENDANCE` passes through the route's
     * `submit:attendance` check, stages under `temp/ATTENDANCE/…` where any promotion or retention
     * pass keyed on attendance can find it, and — because the destination alone decides the ACL —
     * promotes into the private `attendance/` folder instead of the public-read `documents/` one,
     * which is not somewhere selfies of minors may land.
     */
    const val PRESIGNED_TYPE = "ATTENDANCE"

    const val MIME_TYPE = "image/jpeg"

    /**
     * /presigned's size ceiling for [PRESIGNED_TYPE]. Anything larger is refused with a 400.
     *
     * ATTENDANCE is given twice what DOCUMENT allows, deliberately: a selfie off a recent phone
     * clears 3 MB routinely, and the server never holds the bytes to shrink them itself.
     */
    private const val MAX_UPLOAD_BYTES = 10 * 1024 * 1024

    /** Ample for recognising a face, and comfortably under the cap once encoded. */
    private const val MAX_EDGE_PX = 1600

    private const val INITIAL_QUALITY = 85
    private const val MIN_QUALITY = 55

    /**
     * A camera frame, downscaled and re-encoded to fit [MAX_UPLOAD_BYTES].
     *
     * The bytes arrive straight off the capture intent at full sensor resolution — routinely well
     * past the cap on a recent phone, which is the second way this upload was being refused even
     * once [PRESIGNED_TYPE] was right.
     *
     * Returns the original bytes untouched when they already fit, or when anything about decoding
     * fails: an upload that might still be refused beats discarding the only evidence the reader
     * captured.
     */
    fun prepareForUpload(bytes: ByteArray): ByteArray {
        if (bytes.size <= MAX_UPLOAD_BYTES) return bytes

        return runCatching {
            val decoded = decodeDownscaled(bytes) ?: return bytes
            val upright = decoded.uprightFor(bytes)

            var quality = INITIAL_QUALITY
            var encoded = upright.encodeJpeg(quality)
            while (encoded.size > MAX_UPLOAD_BYTES && quality > MIN_QUALITY) {
                quality -= 10
                encoded = upright.encodeJpeg(quality)
            }
            if (encoded.size > MAX_UPLOAD_BYTES) {
                Log.w(TAG, "photo is still ${encoded.size} bytes at quality $quality — upload may be refused")
            }

            if (upright !== decoded) upright.recycle()
            decoded.recycle()
            encoded
        }.getOrElse { error ->
            Log.w(TAG, "could not re-encode the captured photo; sending it as captured", error)
            bytes
        }
    }

    /**
     * Halves at decode time as far as it can without dropping below the target, so the full frame is
     * never held in memory, then scales the remainder exactly.
     */
    private fun decodeDownscaled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longestEdge = max(bounds.outWidth, bounds.outHeight)
        if (longestEdge <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = 1
            while (longestEdge / (inSampleSize * 2) >= MAX_EDGE_PX) inSampleSize *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

        val decodedEdge = max(decoded.width, decoded.height)
        if (decodedEdge <= MAX_EDGE_PX) return decoded

        val scale = MAX_EDGE_PX.toFloat() / decodedEdge
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).roundToInt().coerceAtLeast(1),
            (decoded.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    /**
     * Re-encoding drops the EXIF block, so the rotation it described has to be baked into the pixels
     * instead — otherwise a portrait selfie reaches the verifier lying on its side.
     */
    private fun Bitmap.uprightFor(original: ByteArray): Bitmap {
        val orientation = runCatching {
            ByteArrayInputStream(original).use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return this
        }
        return runCatching {
            Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
        }.getOrDefault(this)
    }

    private fun Bitmap.encodeJpeg(quality: Int): ByteArray =
        ByteArrayOutputStream().use { out ->
            compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
}
