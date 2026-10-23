@file:Suppress("ExifInterface")

package com.android.feature.attendance.util

import android.media.ExifInterface

internal data class ExifTurn(val degrees: Int, val mirrored: Boolean) {

    companion object {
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
