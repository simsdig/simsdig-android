package com.android.feature.letter.domain.model.request

import java.time.LocalDate

/** One answer of a request form; the server addresses it by the field key. */
sealed interface RequestFieldValue {
    /** TEXT, TEXTAREA, SELECT, EMAIL and PHONE. */
    data class Text(val value: String) : RequestFieldValue
    data class Number(val value: Long) : RequestFieldValue
    data class Date(val value: LocalDate) : RequestFieldValue
    data class DateRange(val start: LocalDate, val end: LocalDate) : RequestFieldValue
    /** `HH:mm`. */
    data class Time(val value: String) : RequestFieldValue
}
