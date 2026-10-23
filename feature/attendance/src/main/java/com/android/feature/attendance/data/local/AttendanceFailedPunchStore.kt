package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.google.gson.Gson
import kotlinx.coroutines.flow.first

class AttendanceFailedPunchStore(
    private val dataStore: DataStore<Preferences>,
    private val photoFileStore: AttendancePhotoFileStore,
    currentUserId: suspend () -> String?
) {
    private val gson = Gson()
    private val failuresKey = UserScopedKey("failed_punches", currentUserId)

    suspend fun getAll(): List<AttendanceFailedPunch> {
        val key = failuresKey.current()
        val raw = failuresKey.read(dataStore.data.first(), key) ?: return emptyList()
        return decode(raw)
    }

    suspend fun getAllForEveryUser(): List<AttendanceFailedPunch> =
        failuresKey.readAll(dataStore.data.first()).flatMap(::decode)

    suspend fun add(entry: AttendanceFailedPunch) {
        val key = failuresKey.current()
        dataStore.edit { prefs ->
            failuresKey.adoptShared(prefs, key)
            val current = prefs[key]?.let(::decode).orEmpty()
            val kept = current.filterNot { it.clientRequestId == entry.clientRequestId }
            prefs[key] = gson.toJson(kept + entry)
        }
    }

    suspend fun remove(clientRequestId: String) {
        val key = failuresKey.current()
        dataStore.edit { prefs ->
            failuresKey.adoptShared(prefs, key)
            val current = prefs[key]?.let(::decode).orEmpty()
            val (dropped, kept) = current.partition { it.clientRequestId == clientRequestId }
            if (dropped.isEmpty()) return@edit
            dropped.forEach { entry -> entry.photoFilePath?.let(photoFileStore::delete) }
            prefs[key] = gson.toJson(kept)
        }
    }

    private fun decode(raw: String): List<AttendanceFailedPunch> =
        gson.fromSavedList(raw, AttendanceFailedPunch::class.java, "clientRequestId", "slotId")
}
