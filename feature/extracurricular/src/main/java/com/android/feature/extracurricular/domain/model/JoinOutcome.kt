package com.android.feature.extracurricular.domain.model

enum class MemberStatus {
    PENDING, APPROVED, REJECTED;

    companion object {
        fun fromApiKey(key: String?): MemberStatus =
            entries.find { it.name.equals(key, true) } ?: PENDING
    }
}

sealed interface JoinOutcome {
    data class Applied(val status: MemberStatus) : JoinOutcome
    data object AlreadyApplied : JoinOutcome
}
