package com.android.coreapp.crash

import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.net.URI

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
 * Nothing else about the account goes: a name, email or NISN never leaves the device, and the school's base URL is cut to its host.
 * The school stays selected after a sign-out, so it is sent only beside an account.
 */
class CrashReportIdentity(
    private val userId: Flow<String?>,
    private val schoolBaseUrl: Flow<String?>,
    private val keys: CrashReportKeys
) {

    suspend fun follow() {
        combine(userId, schoolBaseUrl) { id, baseUrl ->
            if (id.isNullOrBlank()) SIGNED_OUT else id to schoolHost(baseUrl)
        }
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

internal fun schoolHost(baseUrl: String?): String =
    baseUrl?.let { runCatching { URI(it).host }.getOrNull() }.orEmpty()
