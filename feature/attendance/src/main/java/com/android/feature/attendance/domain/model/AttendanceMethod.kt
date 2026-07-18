package com.android.feature.attendance.domain.model

enum class AttendanceMethod {
    GPS,
    FACE;

    companion object {
        fun fromString(value: String?): AttendanceMethod? {
            return entries.find { it.name.equals(value, ignoreCase = true) }
        }
    }
}
