// Only the framework's orientation constants are read here, the same values the androidx copy holds.
@file:Suppress("ExifInterface")

package com.android.feature.attendance.util

import android.media.ExifInterface

/**
 * What it takes to stand a photo upright from its EXIF orientation: turn it clockwise by [degrees],
 * then mirror it left to right when [mirrored] is set.
 *
 * All eight orientations are covered, the two diagonal mirrors included. They are not exotic here: a
 * front-camera selfie is saved mirrored (`PhotoCaptureSheet`), and CameraX folds that mirror into the
 * EXIF tag, so a frame the sensor left at 90 or 270 degrees comes out as TRANSPOSE or TRANSVERSE. A
 * phone whose camera turns the pixels itself (tag NORMAL, so FLIP_HORIZONTAL once mirrored) never
 * shows this, which is why a selfie could look right on one phone and lie on its side on a Galaxy Z
 * Fold (SG-231).
 */
internal data class ExifTurn(val degrees: Int, val mirrored: Boolean) {

    companion object {
        /** The turn for an EXIF orientation, or null when the photo is already upright or the tag is unknown. */
        fun of(orientation: Int): ExifTurn? = when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> ExifTurn(degrees = 0, mirrored = true)
            ExifInterface.ORIENTATION_ROTATE_180 -> ExifTurn(degrees = 180, mirrored = false)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> ExifTurn(degrees = 180, mirrored = true)
            ExifInterface.ORIENTATION_TRANSPOSE -> ExifTurn(degrees = 90, mirrored = true)
            ExifInterface.ORIENTATION_ROTATE_90 -> ExifTurn(degrees = 90, mirrored = false)
            ExifInterface.ORIENTATION_TRANSVERSE -> ExifTurn(degrees = 270, mirrored = true)
            ExifInterface.ORIENTATION_ROTATE_270 -> ExifTurn(degrees = 270, mirrored = false)
            else -> null
        }
    }
}
