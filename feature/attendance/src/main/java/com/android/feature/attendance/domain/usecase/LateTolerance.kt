package com.android.feature.attendance.domain.usecase

/**
 * Pure Indonesian-text formatting for a server-reported late duration ([AttendanceRecord.lateMinutes]).
 * The window/deadline computation this object used to own is gone — the server decides lateness now.
 */
object LateTolerance {

    fun formatLateMinutes(minutes: Int): String {
        return when {
            minutes <= 0 -> "0 menit"
            minutes < 60 -> "$minutes menit"
            minutes % 60 == 0 -> "${minutes / 60} jam"
            else -> {
                val hours = minutes / 60
                val mins = minutes % 60
                "$hours jam $mins menit"
            }
        }
    }

    fun generateLateMessage(lateMinutes: Int): String {
        return if (lateMinutes > 0) "Anda terlambat ${formatLateMinutes(lateMinutes)}" else "Tepat waktu"
    }
}
