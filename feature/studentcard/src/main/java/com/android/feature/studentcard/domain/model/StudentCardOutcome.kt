package com.android.feature.studentcard.domain.model

/**
 * What a card request came back with.
 *
 * A plain outcome rather than the usual `Flow<Resource<T>>` for the same reason `:feature:qrscan`
 * uses one: the interesting failures here are refusals the screen has to *render*, carrying a code
 * it branches on, and `Resource.Error` has room for a string and nothing else. Loading is the
 * ViewModel's own flag — both calls are single-shot reads with no stream worth modelling.
 */
sealed interface StudentCardOutcome<out T> {

    data class Success<T>(val value: T) : StudentCardOutcome<T>

    data class Refused(val reason: StudentCardRefusal) : StudentCardOutcome<Nothing>
}
