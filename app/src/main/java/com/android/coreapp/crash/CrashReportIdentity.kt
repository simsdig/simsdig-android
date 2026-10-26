package com.android.coreapp.crash

import com.android.core.common.session.SessionIdentity
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen

/** Where a crash report learns whose session it came from. Crashlytics in the app, a fake in the unit tests, which have no FirebaseApp. */
interface CrashReportKeys {

    fun setUserId(id: String)

    fun setSchool(host: String)
}

class CrashlyticsReportKeys(private val crashlytics: FirebaseCrashlytics) : CrashReportKeys {

    override fun setUserId(id: String) = crashlytics.setUserId(id)

    override fun setSchool(host: String) = crashlytics.setCustomKey(SCHOOL_KEY, host)

    private companion object {
        const val SCHOOL_KEY = "school"
    }
}

/**
 * Tags every crash report with the signed-in account's opaque id and its school's host, and with neither once signed out (SG-316).
 * Nothing else about the account goes: a name, email or NISN never leaves the device.
 * The school stays selected after a sign-out, so it is sent only beside an account.
 *
 * The keys follow the first DataStore read, which lands after `Application.onCreate` returns, and Crashlytics starts every
 * launch without them. A crash in the first moments of a launch is therefore reported untagged; reading the store on the
 * main thread to close that gap would slow every launch.
 *
 * A failed read clears both keys and reads again, so the tags never outlive the session they name: a collector that
 * simply ended would keep tagging the old account after a sign-out or an account switch. The wait doubles on each failure
 * in a row, so a store that never reads again costs a few wake-ups an hour, not one every few seconds.
 */
class CrashReportIdentity(
    private val identity: Flow<SessionIdentity>,
    private val keys: CrashReportKeys
) {

    suspend fun follow() {
        identity
            .map { if (it.userId.isNullOrBlank()) SIGNED_OUT else it.userId.orEmpty() to it.schoolHost.orEmpty() }
            .retryWhen { _, attempt ->
                emit(SIGNED_OUT)
                delay(retryDelayMs(attempt))
                true
            }
            .distinctUntilChanged()
            .collect { (id, school) ->
                keys.setUserId(id)
                keys.setSchool(school)
            }
    }

    internal companion object {
        private val SIGNED_OUT = "" to ""

        const val RETRY_DELAY_MS = 5_000L
        const val MAX_RETRY_DELAY_MS = 5 * 60_000L

        /** 5 s after the first failure, doubling up to 5 min. */
        fun retryDelayMs(attempt: Long): Long =
            if (attempt >= 6) MAX_RETRY_DELAY_MS else minOf(RETRY_DELAY_MS shl attempt.toInt(), MAX_RETRY_DELAY_MS)
    }
}
