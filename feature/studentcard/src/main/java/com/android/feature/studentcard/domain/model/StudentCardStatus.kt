package com.android.feature.studentcard.domain.model

enum class StudentCardStatus(val label: String?) {

    READY("Siap"),

    INCOMPLETE("Belum lengkap"),

    FORMER_STUDENT("Tidak Berlaku"),

    UNKNOWN(null);

    companion object {

        fun from(raw: String?): StudentCardStatus {
            val value = raw?.trim()?.lowercase().orEmpty()
            return when (value) {
                "" -> UNKNOWN
                "siap", "ready", "eligible" -> READY
                "belum lengkap", "belum_lengkap", "incomplete" -> INCOMPLETE
                "tidak berlaku", "tidak_berlaku", "expired", "former_student", "former" -> FORMER_STUDENT
                else -> UNKNOWN
            }
        }
    }
}
