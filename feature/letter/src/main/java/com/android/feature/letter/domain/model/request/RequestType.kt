package com.android.feature.letter.domain.model.request

import com.android.feature.letter.domain.model.LetterType

/** A letter type a request may be filed under, with what its form asks for (SG-491). */
data class RequestType(
    val id: String,
    val name: String,
    val category: RequestCategory,
    val description: String?,
    /** The kind of the older contract the type stands for; a dated kind also needs a date range and may take hours. */
    val legacyType: LetterType?,
    /** Straight to TU, with no approval first. */
    val fastLane: Boolean,
    val fulfillment: Fulfillment,
    val validityRule: ValidityRule,
    val fields: List<RequestField>,
    val uploadRequirements: List<UploadRequirement>,
    val isActive: Boolean = true,
) {
    /** DISPENSATION and DUTY_ASSIGNMENT write attendance over a date range and may carry set hours. */
    val isDated: Boolean
        get() = legacyType == LetterType.DISPENSATION || legacyType == LetterType.DUTY_ASSIGNMENT
}

enum class RequestCategory {
    STUDENT, ALUMNI, STAFF, OTHER;

    companion object {
        fun from(raw: String?): RequestCategory = entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

/** How a request ends. REVIEW is the flow of every letter filed before SG-491 and is not writable from the form. */
enum class Fulfillment {
    LETTER, APPOINTMENT, APPROVAL, SERVICE, REVIEW;

    companion object {
        /** A value this build does not know is treated as REVIEW: not offered, not misdrawn. */
        fun from(raw: String?): Fulfillment = entries.firstOrNull { it.name == raw } ?: REVIEW
    }
}

enum class ValidityRule {
    NONE, WHILE_STUDENT_ACTIVE, WHILE_STAFF_ACTIVE, UNTIL_END_DATE;

    companion object {
        fun from(raw: String?): ValidityRule = entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class FieldKind {
    TEXT, TEXTAREA, NUMBER, DATE, DATE_RANGE, TIME, SELECT, EMAIL, PHONE;

    companion object {
        fun from(raw: String?): FieldKind = entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

data class RequestField(
    val key: String,
    val label: String,
    val kind: FieldKind,
    val required: Boolean = false,
    val helperText: String? = null,
    val maxLength: Int? = null,
    val min: Long? = null,
    val max: Long? = null,
    val options: List<String> = emptyList(),
)

data class UploadRequirement(
    val key: String,
    val label: String,
    val required: Boolean = true,
    val description: String? = null,
)

/** The set hours of a dispensation or surat tugas, `HH:mm`. */
data class Hours(
    val startTime: String,
    val endTime: String,
)
