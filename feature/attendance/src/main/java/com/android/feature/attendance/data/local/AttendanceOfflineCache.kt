package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.core.common.session.SignOutCleanup
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import java.time.YearMonth

/**
 * Copies of what the server last answered, kept so Presensi and its history open without a
 * connection (KB SG-A-12 rules 101 to 104).
 *
 * One JSON blob per entry, per account: an entry is written under `<entry>_<userId>` and read back
 * only by the account that wrote it, the same scoping [UserScopedKey] gives the punch stores. Unlike
 * those stores there is no shared, pre-upgrade key to inherit and nothing is read or written while
 * no one is signed in — a copy is only ever the server's answer to one account, and showing it to
 * anyone else is the one thing it must never do.
 *
 * A file of its own, separate from the punch queue, because the two follow opposite rules: this is
 * refreshed by every successful read and deleted whole on sign-out ([onSignedOut]), every account at
 * once, while an unsent punch outlives the sign-out of the account that made it (SG-163).
 *
 * The entries are named by the callers ([Entry]), so another offline copy — the weekly schedule and
 * the holidays, for instance — is one more name here rather than another store, and is deleted on
 * sign-out with the rest.
 */
class AttendanceOfflineCache(
    private val dataStore: DataStore<Preferences>,
    private val currentUserId: suspend () -> String?
) : SignOutCleanup {

    private val gson = Gson()

    /** The names the copies are saved under. */
    object Entry {
        /** The last `/me/config` answer — see [CachedAttendanceConfig]. */
        const val CONFIG = "config"

        /**
         * One month of the own history, as `history_yyyy-MM`: the `/me/history` answer for that month
         * as the server sent it ([com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse]).
         */
        fun historyMonth(month: YearMonth): String = "history_$month"

        /**
         * The last `/me/schedule` answer: the weekly schedule and the holidays (SG-200), as the
         * server sent it ([com.android.feature.attendance.data.remote.dto.AttendanceWeekResponse]).
         */
        const val WEEK = "week"
    }

    /**
     * The signed-in account's copy of [entry], or null: no one is signed in, nothing was saved, or
     * what was saved no longer decodes as [type]. A copy that cannot be read is no copy.
     */
    suspend fun <T : Any> read(entry: String, type: Class<T>): T? {
        val key = keyFor(entry) ?: return null
        val raw = dataStore.data.first()[key] ?: return null
        return runCatching { gson.fromJson(raw, type) }.getOrNull()
    }

    /** Replaces the signed-in account's copy of [entry]. Does nothing while no one is signed in. */
    suspend fun write(entry: String, value: Any) {
        val key = keyFor(entry) ?: return
        val raw = gson.toJson(value)
        dataStore.edit { prefs -> prefs[key] = raw }
    }

    /** Every copy, of every account. */
    suspend fun clear() {
        dataStore.edit { prefs -> prefs.clear() }
    }

    override suspend fun onSignedOut() = clear()

    private suspend fun keyFor(entry: String): Preferences.Key<String>? {
        val userId = currentUserId()?.takeIf { it.isNotBlank() } ?: return null
        return stringPreferencesKey("${entry}_$userId")
    }
}
