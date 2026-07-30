package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.first

/**
 * Keeps the evidence sent with each of today's punches so the attendance screen can show it back —
 * see [AttendancePunchEvidence] for why the server cannot supply it.
 *
 * Same "flat store, JSON-blob-in-a-string-key" convention as [AttendanceOfflineQueueStore], with one
 * addition: it owns the photo files it points at. An entry is only ever replaced or pruned through
 * here, and both paths delete the file they orphan — which is also what finally cleans up after the
 * punch flow, since a successful punch used to drop its `localPhotoFilePath` from state without ever
 * deleting the file behind it.
 */
class AttendanceEvidenceStore(
    private val dataStore: DataStore<Preferences>,
    private val photoFileStore: AttendancePhotoFileStore
) {
    private val gson = Gson()

    private companion object {
        val EVIDENCE_KEY = stringPreferencesKey("punch_evidence")
        val LIST_TYPE = object : TypeToken<List<AttendancePunchEvidence>>() {}.type
    }

    suspend fun getForDate(date: String): List<AttendancePunchEvidence> =
        read().filter { it.date == date }

    /** Replaces any earlier evidence for the same date, slot and gate — a re-punch supersedes it. */
    suspend fun save(entry: AttendancePunchEvidence) {
        dataStore.edit { prefs ->
            val current = prefs[EVIDENCE_KEY]?.let(::decode).orEmpty()
            val (superseded, kept) = current.partition {
                it.date == entry.date && it.slotId == entry.slotId && it.isCheckIn == entry.isCheckIn
            }
            superseded.forEach { old ->
                old.photoFilePath?.takeIf { it != entry.photoFilePath }?.let(photoFileStore::delete)
            }
            prefs[EVIDENCE_KEY] = gson.toJson(kept + entry)
        }
    }

    /**
     * Drops everything that isn't [keepDate], deleting the photos it held.
     *
     * Yesterday's evidence has nowhere left to be shown — the screen only ever renders today — so
     * keeping it would just grow a folder of full-resolution JPEGs forever.
     */
    suspend fun pruneOtherDates(keepDate: String) {
        dataStore.edit { prefs ->
            val current = prefs[EVIDENCE_KEY]?.let(::decode).orEmpty()
            val (kept, stale) = current.partition { it.date == keepDate }
            if (stale.isEmpty()) return@edit
            stale.forEach { entry -> entry.photoFilePath?.let(photoFileStore::delete) }
            prefs[EVIDENCE_KEY] = gson.toJson(kept)
        }
    }

    private suspend fun read(): List<AttendancePunchEvidence> {
        val raw = dataStore.data.first()[EVIDENCE_KEY] ?: return emptyList()
        return decode(raw)
    }

    private fun decode(raw: String): List<AttendancePunchEvidence> =
        runCatching { gson.fromJson<List<AttendancePunchEvidence>>(raw, LIST_TYPE) }.getOrDefault(emptyList())
}
