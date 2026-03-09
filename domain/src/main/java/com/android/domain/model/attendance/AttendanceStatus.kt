package com.android.domain.model.attendance

enum class AttendanceStatus(val label: String) {
    PRESENT("Hadir"),
    LATE("Terlambat"),
    ABSENT("Tidak Hadir"),
    SICK("Sakit"),
    PERMISSION("Izin"),
    HOLIDAY("Libur");

    companion object {
        fun fromString(value: String?): AttendanceStatus? {
            return entries.find { it.name.equals(value, ignoreCase = true) }
        }
    }
}
