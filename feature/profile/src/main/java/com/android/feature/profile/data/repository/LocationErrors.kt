package com.android.feature.profile.data.repository

import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Feature-local error copy + retry helper. Mirrors the legacy `:data` `ErrorMessages` /
 * `retryWithBackoff` the location repository used, inlined here so the feature carries no
 * dependency on `:data` (matches the :feature:announcement / :feature:lms precedent of
 * self-contained repository infrastructure).
 */
internal object LocationErrors {
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
}

/**
 * Retries a suspend block with exponential backoff on IOException (network errors).
 * Non-network exceptions are thrown immediately without retry.
 */
internal suspend fun <T> retryWithBackoff(
    times: Int = 3,
    initialDelayMs: Long = 1000,
    factor: Double = 2.0,
    block: suspend () -> T
): T {
    var currentDelay = initialDelayMs
    repeat(times - 1) {
        try {
            return block()
        } catch (e: IOException) {
            delay(currentDelay)
            currentDelay = (currentDelay * factor).toLong()
        }
    }
    return block()
}
