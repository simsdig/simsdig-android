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

internal object AttendancePhoto {

    private const val TAG = "AttendancePhoto"

    const val PRESIGNED_TYPE = "ATTENDANCE"

    const val MIME_TYPE = "image/jpeg"

    /** /presigned's size ceiling for [PRESIGNED_TYPE]; larger is refused with 400. Twice DOCUMENT's because selfies clear 3 MB. */
    private const val MAX_UPLOAD_BYTES = 10 * 1024 * 1024

    private const val MAX_EDGE_PX = 1600

    private const val INITIAL_QUALITY = 85
    private const val MIN_QUALITY = 55

    private const val STAMP_TEXT_RATIO = 0.035f
    private const val MIN_STAMP_TEXT_PX = 18f

    fun prepareForUpload(bytes: ByteArray, stamp: String? = null): ByteArray {
        if (stamp == null && bytes.size <= MAX_UPLOAD_BYTES) return bytes

        return reencode(bytes, stamp) ?: bytes
    }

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

    /** Halves at decode time so the full frame is never held in memory. */
    private fun decodeDownscaled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longestEdge = max(bounds.outWidth, bounds.outHeight)
        if (longestEdge <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = 1
            while (longestEdge / (inSampleSize * 2) >= MAX_EDGE_PX) inSampleSize *= 2
        }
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

    /** Re-encoding drops EXIF, so the rotation is baked into the pixels; otherwise a portrait selfie arrives sideways. */
    private fun Bitmap.uprightFor(original: ByteArray): Bitmap {
        val orientation = runCatching {
            ByteArrayInputStream(original).use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val turn = ExifTurn.of(orientation) ?: return this
        val matrix = Matrix().apply {
            postRotate(turn.degrees.toFloat())
            if (turn.mirrored) postScale(-1f, 1f)
        }
        return runCatching {
            Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
        }.getOrDefault(this)
    }

    private fun Bitmap.withStamp(text: String): Bitmap {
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
