package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.first

/**
 * Refused replays, kept until the reader acknowledges them — the one thing standing between a
 * silently discarded punch and a day recorded as Alpa. See [AttendanceFailedPunch].
 *
 * Same "flat store, JSON-blob-in-a-string-key" convention as [AttendanceOfflineQueueStore], scoped
 * to the signed-in user the same way ([UserScopedKey]) — a refusal is an account's own punch coming
 * back, not something to show whoever signs in next — and it owns its photos the way
 * [AttendanceEvidenceStore] does: only [remove] deletes one, so nothing throws away the evidence
 * before it has been shown.
 *
 * Nothing prunes this by date. A failure is not stale information the way yesterday's evidence is —
 * it's the reason a day looks empty — so it stays until dismissed.
 */
class AttendanceFailedPunchStore(
    private val dataStore: DataStore<Preferences>,
    private val photoFileStore: AttendancePhotoFileStore,
    currentUserId: suspend () -> String?
) {
    private val gson = Gson()
    private val failuresKey = UserScopedKey("failed_punches", currentUserId)

    private companion object {
        val LIST_TYPE = object : TypeToken<List<AttendanceFailedPunch>>() {}.type
    }

    suspend fun getAll(): List<AttendanceFailedPunch> {
        val key = failuresKey.current()
        val raw = failuresKey.read(dataStore.data.first(), key) ?: return emptyList()
        return decode(raw)
    }

    /** Every account's failures, for the photo sweep — see [AttendanceOfflineQueueStore.getAllForEveryUser]. */
    suspend fun getAllForEveryUser(): List<AttendanceFailedPunch> =
        failuresKey.readAll(dataStore.data.first()).flatMap(::decode)

    /** Replaces any earlier failure carrying the same idempotency key — one replay, one record. */
    suspend fun add(entry: AttendanceFailedPunch) {
        val key = failuresKey.current()
        dataStore.edit { prefs ->
            failuresKey.adoptShared(prefs, key)
            val current = prefs[key]?.let(::decode).orEmpty()
            val kept = current.filterNot { it.clientRequestId == entry.clientRequestId }
            prefs[key] = gson.toJson(kept + entry)
        }
    }

    /** Acknowledgement: drops the record and, with it, the photo it was holding on to. */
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
        runCatching { gson.fromJson<List<AttendanceFailedPunch>>(raw, LIST_TYPE) }.getOrDefault(emptyList())
}
