package com.android.feature.attendance.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.util.Log
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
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

    /** The stamp's text height against the photo's short edge. */
    private const val STAMP_TEXT_RATIO = 0.035f
    private const val MIN_STAMP_TEXT_PX = 18f

    /**
     * A camera frame, downscaled and re-encoded to fit [MAX_UPLOAD_BYTES], with [stamp] drawn into
     * its bottom corner when one is given (KB SG-A-12 rule 35, see [AttendancePhotoStamp]).
     *
     * The bytes arrive straight off the capture intent at full sensor resolution — routinely well
     * past the cap on a recent phone, which is the second way this upload was being refused even
     * once [PRESIGNED_TYPE] was right.
     *
     * Without a stamp, returns the original bytes untouched when they already fit. Either way it
     * returns them untouched when anything about decoding fails: an upload that might still be
     * refused, or that lacks its stamp, beats discarding the only evidence the reader captured.
     */
    fun prepareForUpload(bytes: ByteArray, stamp: String? = null): ByteArray {
        if (stamp == null && bytes.size <= MAX_UPLOAD_BYTES) return bytes

        return reencode(bytes, stamp) ?: bytes
    }

    /**
     * A picked evidence photo (KB SG-A-12 rule 89) as the JPEG [MIME_TYPE] promises, or null when it
     * cannot be decoded.
     *
     * Always re-encoded, unlike [prepareForUpload]: the Photo Picker hands back whatever the gallery
     * holds — HEIC off many phones, a PNG screenshot of a doctor's note — and those bytes would be
     * staged under a `.jpg` name and `image/jpeg`, where a browser that cannot read HEIC shows the
     * verifier a broken image. Re-encoding also drops the original's EXIF, location included. There
     * is no captured-only-once argument here for sending an undecodable file anyway: the reader
     * still has the original and can pick another.
     */
    fun evidenceForUpload(bytes: ByteArray): ByteArray? = reencode(bytes, stamp = null)

    private fun reencode(bytes: ByteArray, stamp: String?): ByteArray? {
        return runCatching {
            val decoded = decodeDownscaled(bytes) ?: return null
            val upright = decoded.uprightFor(bytes)
            val final = stamp?.let { upright.withStamp(it) } ?: upright

            var quality = INITIAL_QUALITY
            var encoded = final.encodeJpeg(quality)
            while (encoded.size > MAX_UPLOAD_BYTES && quality > MIN_QUALITY) {
                quality -= 10
                encoded = final.encodeJpeg(quality)
            }
            if (encoded.size > MAX_UPLOAD_BYTES) {
                Log.w(TAG, "photo is still ${encoded.size} bytes at quality $quality — upload may be refused")
            }

            if (final !== upright) final.recycle()
            if (upright !== decoded) upright.recycle()
            decoded.recycle()
            encoded
        }.getOrElse { error ->
            Log.w(TAG, "could not re-encode the photo", error)
            null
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
        // Mutable, so the stamp can be drawn straight into it without a second full-size copy.
        options.inMutable = true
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

    /**
     * The stamp, white on a translucent dark band in the bottom-left corner, sized off the photo so
     * it reads the same on a 1600-pixel frame as on a small one. Drawn into the pixels rather than
     * written to EXIF, because the verifier opens the photo in a browser that shows no metadata.
     */
    private fun Bitmap.withStamp(text: String): Bitmap {
        // The decode is mutable, but a rotated or scaled copy may not be; a canvas needs one that is.
        val target = if (isMutable) this else copy(Bitmap.Config.ARGB_8888, true) ?: return this
        target.drawStamp(text)
        return target
    }

    private fun Bitmap.drawStamp(text: String) {
        val canvas = Canvas(this)
        val shortEdge = min(width, height).toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (shortEdge * STAMP_TEXT_RATIO).coerceAtLeast(MIN_STAMP_TEXT_PX)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val padding = paint.textSize * 0.5f
        val margin = paint.textSize * 0.6f
        val bounds = Rect()
        paint.getTextBounds(text, 0, text.length, bounds)
        val textWidth = paint.measureText(text).coerceAtMost(width - 2 * (margin + padding))

        val bottom = height - margin
        val top = bottom - bounds.height() - 2 * padding
        val band = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 0, 0, 0) }
        canvas.drawRoundRect(
            RectF(margin, top, margin + textWidth + 2 * padding, bottom),
            padding,
            padding,
            band
        )
        canvas.drawText(text, margin + padding, bottom - padding - bounds.bottom, paint)
    }

    private fun Bitmap.encodeJpeg(quality: Int): ByteArray =
        ByteArrayOutputStream().use { out ->
            compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
}
