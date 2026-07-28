package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.first

/**
 * Persists queued day-attendance punches as a single JSON blob in a feature-local DataStore —
 * the same "flat store, JSON-blob-in-a-string-key" convention as [com.android.core.common.session.AuthPreferences],
 * just with Gson instead of a hand-rolled format (Gson is already this app's one JSON library).
 */
class AttendanceOfflineQueueStore(
    private val dataStore: DataStore<Preferences>
) {
    private val gson = Gson()

    private companion object {
        val QUEUE_KEY = stringPreferencesKey("pending_punches")
        val LIST_TYPE = object : TypeToken<List<AttendancePendingPunch>>() {}.type
    }

    suspend fun getAll(): List<AttendancePendingPunch> {
        val raw = dataStore.data.first()[QUEUE_KEY] ?: return emptyList()
        return decode(raw)
    }

    suspend fun add(entry: AttendancePendingPunch) {
        dataStore.edit { prefs ->
            val current = prefs[QUEUE_KEY]?.let(::decode) ?: emptyList()
            prefs[QUEUE_KEY] = gson.toJson(current + entry)
        }
    }

    suspend fun remove(clientRequestId: String) {
        dataStore.edit { prefs ->
            val current = prefs[QUEUE_KEY]?.let(::decode) ?: emptyList()
            prefs[QUEUE_KEY] = gson.toJson(current.filterNot { it.clientRequestId == clientRequestId })
        }
    }

    private fun decode(raw: String): List<AttendancePendingPunch> {
        return runCatching { gson.fromJson<List<AttendancePendingPunch>>(raw, LIST_TYPE) }.getOrDefault(emptyList())
    }
}
