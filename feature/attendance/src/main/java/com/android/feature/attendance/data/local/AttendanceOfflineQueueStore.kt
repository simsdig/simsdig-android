package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.first

/**
 * Persists queued day-attendance punches as a single JSON blob in a feature-local DataStore —
 * the same "flat store, JSON-blob-in-a-string-key" convention as [com.android.core.common.session.AuthPreferences],
 * just with Gson instead of a hand-rolled format (Gson is already this app's one JSON library).
 *
 * The queue belongs to the account that filled it (see [UserScopedKey]): a replay carries no
 * identity of its own, so it lands under whichever session the worker finds — which is how one
 * account's punch could be recorded against another's on a shared device.
 */
class AttendanceOfflineQueueStore(
    private val dataStore: DataStore<Preferences>,
    currentUserId: suspend () -> String?
) {
    private val gson = Gson()
    private val queueKey = UserScopedKey("pending_punches", currentUserId)

    private companion object {
        val LIST_TYPE = object : TypeToken<List<AttendancePendingPunch>>() {}.type
    }

    suspend fun getAll(): List<AttendancePendingPunch> {
        val key = queueKey.current()
        val raw = queueKey.read(dataStore.data.first(), key) ?: return emptyList()
        return decode(raw)
    }

    /**
     * Every account's queued punches. Only for the photo sweep — a punch waiting for its own
     * account to sign back in still owns the file it points at, and the account signed in now
     * cannot see it through [getAll].
     */
    suspend fun getAllForEveryUser(): List<AttendancePendingPunch> =
        queueKey.readAll(dataStore.data.first()).flatMap(::decode)

    suspend fun add(entry: AttendancePendingPunch) {
        val key = queueKey.current()
        dataStore.edit { prefs ->
            queueKey.adoptShared(prefs, key)
            val current = prefs[key]?.let(::decode) ?: emptyList()
            prefs[key] = gson.toJson(current + entry)
        }
    }

    suspend fun remove(clientRequestId: String) {
        val key = queueKey.current()
        dataStore.edit { prefs ->
            queueKey.adoptShared(prefs, key)
            val current = prefs[key]?.let(::decode) ?: emptyList()
            prefs[key] = gson.toJson(current.filterNot { it.clientRequestId == clientRequestId })
        }
    }

    private fun decode(raw: String): List<AttendancePendingPunch> {
        return runCatching { gson.fromJson<List<AttendancePendingPunch>>(raw, LIST_TYPE) }.getOrDefault(emptyList())
    }
}
