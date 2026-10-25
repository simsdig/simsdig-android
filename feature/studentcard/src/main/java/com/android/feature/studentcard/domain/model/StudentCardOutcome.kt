package com.android.feature.studentcard.domain.model

sealed interface StudentCardOutcome<out T> {

    data class Success<T>(val value: T) : StudentCardOutcome<T>

    data class Refused(val reason: StudentCardRefusal) : StudentCardOutcome<Nothing>
}
