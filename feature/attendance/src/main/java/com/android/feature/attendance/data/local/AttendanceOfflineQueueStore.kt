package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.google.gson.Gson
import kotlinx.coroutines.flow.first

/**
 * The queue belongs to the account that filled it ([UserScopedKey]): a replay carries no identity,
 * so it lands under whichever session the worker finds.
 */
// The queue outlives sign-out (SG-163) and replays under whichever session the worker finds.
class AttendanceOfflineQueueStore(
    private val dataStore: DataStore<Preferences>,
    currentUserId: suspend () -> String?
) {
    private val gson = Gson()
    private val queueKey = UserScopedKey("pending_punches", currentUserId)

    suspend fun getAll(): List<AttendancePendingPunch> {
        val key = queueKey.current()
        val raw = queueKey.read(dataStore.data.first(), key) ?: return emptyList()
        return decode(raw)
    }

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

    suspend fun markClockChanged(isMoved: (AttendancePendingPunch) -> Boolean) {
        dataStore.edit { prefs ->
            queueKey.allKeys(prefs).forEach { key ->
                val entries = prefs[key]?.let(::decode) ?: return@forEach
                if (entries.none { !it.isClockChanged && isMoved(it) }) return@forEach
                prefs[key] = gson.toJson(
                    entries.map { entry ->
                        if (!entry.isClockChanged && isMoved(entry)) entry.copy(isClockChanged = true) else entry
                    }
                )
            }
        }
    }

    private fun decode(raw: String): List<AttendancePendingPunch> =
        gson.fromSavedList(raw, AttendancePendingPunch::class.java, "clientRequestId", "slotId")
}
