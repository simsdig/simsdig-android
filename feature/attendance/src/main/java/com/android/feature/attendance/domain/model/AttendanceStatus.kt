package com.android.feature.attendance.domain.model

enum class AttendanceStatus(val label: String) {
    PRESENT("Hadir"),
    LATE("Terlambat"),
    ABSENT("Tidak Hadir"),
    SICK("Sakit"),
    PERMISSION("Izin"),
    BUSINESS_TRIP("Dinas"),
    HOLIDAY("Libur");

    companion object {
        fun fromString(value: String?): AttendanceStatus? {
            return when {
                value.equals("DINAS", ignoreCase = true) -> BUSINESS_TRIP
                value.equals("PERMIT", ignoreCase = true) -> PERMISSION
                else -> entries.find { it.name.equals(value, ignoreCase = true) }
            }
        }
    }
}
