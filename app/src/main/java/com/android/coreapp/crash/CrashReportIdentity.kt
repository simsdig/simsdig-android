package com.android.coreapp.crash

import com.android.core.common.session.SessionIdentity
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Where a crash report learns whose session it came from. Crashlytics in the app, a fake in the unit tests, which have no FirebaseApp. */
interface CrashReportKeys {

    fun setUserId(id: String)

    fun setSchool(host: String)
}

class CrashlyticsReportKeys : CrashReportKeys {

    override fun setUserId(id: String) = FirebaseCrashlytics.getInstance().setUserId(id)

    override fun setSchool(host: String) = FirebaseCrashlytics.getInstance().setCustomKey(SCHOOL_KEY, host)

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
 */
class CrashReportIdentity(
    private val identity: Flow<SessionIdentity>,
    private val keys: CrashReportKeys
) {

    suspend fun follow() {
        identity
            .map { if (it.userId.isNullOrBlank()) SIGNED_OUT else it.userId.orEmpty() to it.schoolHost.orEmpty() }
            .distinctUntilChanged()
            .collect { (id, school) ->
                keys.setUserId(id)
                keys.setSchool(school)
            }
    }

    private companion object {
        val SIGNED_OUT = "" to ""
    }
}
