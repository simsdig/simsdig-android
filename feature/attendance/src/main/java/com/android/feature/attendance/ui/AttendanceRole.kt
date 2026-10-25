package com.android.feature.attendance.ui

/** Wording only: the API and rules are identical for every role, so this never gates behaviour. */
enum class AttendanceRole {
    STUDENT, TEACHER, STAFF, OTHER;

    val identityLabel: String
        get() = when (this) {
            STUDENT -> "Siswa"
            TEACHER -> "Guru"
            STAFF -> "Tenaga Kependidikan"
            OTHER -> "Warga sekolah"
        }

    val checkOutNoun: String
        get() = "pulang"

    /** The check-out CTA's label: says the action, never the state. */
    val checkOutAction: String
        get() = "Presensi pulang"

    val outsideZoneIsRoutine: Boolean
        get() = this == TEACHER || this == STAFF

    companion object {
        fun fromUserType(userType: String?): AttendanceRole = when (userType?.uppercase()) {
            "STUDENT" -> STUDENT
            "TEACHER" -> TEACHER
            "STAFF" -> STAFF
            else -> OTHER
        }
    }
}
