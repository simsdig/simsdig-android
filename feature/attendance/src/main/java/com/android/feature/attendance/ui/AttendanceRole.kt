package com.android.feature.attendance.ui

/**
 * Who is looking at the screen.
 *
 * The attendance API is identical for all three roles — same slot, same windows, same server-owned
 * [com.android.feature.attendance.domain.model.SlotState] — so this NEVER gates behaviour or
 * changes what's submitted. It only decides wording and how prominent the outside-zone path is:
 * a student outside the school zone is an exception worth flagging, while a teacher or staff member
 * outside it is usually just dinas luar, so the same control is offered plainly instead of as a
 * warning.
 *
 * Deliberately not carrying class/rombel or subject: neither is in the cached session
 * ([com.android.core.common.session.SessionRepository] holds name, type, profile and roles only),
 * so the identity line stays at name + role rather than inventing a fetch for it.
 */
enum class AttendanceRole {
    STUDENT, TEACHER, STAFF, OTHER;

    /** The line under the greeting. */
    val identityLabel: String
        get() = when (this) {
            STUDENT -> "Siswa"
            TEACHER -> "Guru"
            STAFF -> "Tenaga Kependidikan"
            OTHER -> "Warga sekolah"
        }

    /**
     * Everyone goes home — the wording is the same for all four roles.
     *
     * This used to read "selesai" for teachers and staff, on the theory that they finish a shift
     * rather than go home. In practice the two words sat next to each other in the same screen
     * ("Presensi hari ini selesai" is a state, "Presensi pulang" is an action) and the split made
     * the CTA read like a completion notice. Kept on the enum rather than inlined so the call sites
     * keep asking the role for its wording — the next copy split lands here rather than in a
     * `when` scattered across the presenter and the action bar.
     */
    val checkOutNoun: String
        get() = "pulang"

    /** The check-out CTA's own label. Says the action, never the state — see AttendanceActionBar. */
    val checkOutAction: String
        get() = "Presensi pulang"

    /**
     * Whether being outside the school zone is routine rather than exceptional. Teachers and staff
     * do dinas luar, pelatihan and rapat off site as a normal part of the job, so for them the
     * reason picker reads as a plain choice (Info tone, "Presensi dinas luar"); for students the
     * same picker keeps a warning tone because it means something went off-script.
     */
    val outsideZoneIsRoutine: Boolean
        get() = this == TEACHER || this == STAFF

    /** Heading for the requirement checklist — reframed for the roles that use the bypass routinely. */
    fun requirementsTitle(isOutsideZone: Boolean): String = when {
        isOutsideZone && outsideZoneIsRoutine -> "Presensi dinas luar"
        isOutsideZone -> "Presensi di luar area"
        else -> "Syarat presensi"
    }

    companion object {
        /** Maps the cached `userType` string. Anything unrecognised falls back to [OTHER]'s neutral copy. */
        fun fromUserType(userType: String?): AttendanceRole = when (userType?.uppercase()) {
            "STUDENT" -> STUDENT
            "TEACHER" -> TEACHER
            "STAFF" -> STAFF
            else -> OTHER
        }
    }
}
