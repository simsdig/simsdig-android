package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.core.common.session.SignOutCleanup
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import java.time.YearMonth

class AttendanceOfflineCache(
    private val dataStore: DataStore<Preferences>,
    private val currentUserId: suspend () -> String?
) : SignOutCleanup {

    private val gson = Gson()

    object Entry {
        const val CONFIG = "config"

        fun historyMonth(month: YearMonth): String = "history_$month"

        const val WEEK = "week"
    }

    suspend fun <T : Any> read(entry: String, type: Class<T>): T? {
        val key = keyFor(entry) ?: return null
        val raw = dataStore.data.first()[key] ?: return null
        return runCatching { gson.fromJson(raw, type) }.getOrNull()
    }

    suspend fun write(entry: String, value: Any) {
        val key = keyFor(entry) ?: return
        val raw = gson.toJson(value)
        dataStore.edit { prefs -> prefs[key] = raw }
    }

    suspend fun clear() {
        dataStore.edit { prefs -> prefs.clear() }
    }

    override suspend fun onSignedOut() = clear()

    private suspend fun keyFor(entry: String): Preferences.Key<String>? {
        val userId = currentUserId()?.takeIf { it.isNotBlank() } ?: return null
        return stringPreferencesKey("${entry}_$userId")
    }
}
