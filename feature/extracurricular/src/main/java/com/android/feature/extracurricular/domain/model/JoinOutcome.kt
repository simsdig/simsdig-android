package com.android.feature.extracurricular.domain.model

enum class MemberStatus {
    PENDING, APPROVED, REJECTED;

    companion object {
        fun fromApiKey(key: String?): MemberStatus =
            entries.find { it.name.equals(key, true) } ?: PENDING
    }
}

/** Hasil aksi "Ajukan Bergabung". 409 dipetakan ke [AlreadyApplied] (bukan error). */
sealed interface JoinOutcome {
    data class Applied(val status: MemberStatus) : JoinOutcome
    data object AlreadyApplied : JoinOutcome
}
