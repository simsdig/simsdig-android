package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.android.feature.attendance.util.DateUtils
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

    suspend fun getForDate(date: String): List<AttendancePunchEvidence> {
        val day = DateUtils.toCalendarDate(date)
        return read().filter { it.day() == day }
    }

    /** Replaces any earlier evidence for the same date, slot and gate — a re-punch supersedes it. */
    suspend fun save(entry: AttendancePunchEvidence) {
        val normalized = entry.copy(date = DateUtils.toCalendarDate(entry.date))
        dataStore.edit { prefs ->
            val current = prefs[EVIDENCE_KEY]?.let(::decode).orEmpty()
            val (superseded, kept) = current.partition {
                it.day() == normalized.date && it.slotId == normalized.slotId && it.isCheckIn == normalized.isCheckIn
            }
            superseded.forEach { old ->
                old.photoFilePath?.takeIf { it != normalized.photoFilePath }?.let(photoFileStore::delete)
            }
            prefs[EVIDENCE_KEY] = gson.toJson(kept + normalized)
        }
    }

    /**
     * Drops everything that isn't [keepDate], deleting the photos it held.
     *
     * Yesterday's evidence has nowhere left to be shown — the screen only ever renders today — so
     * keeping it would just grow a folder of full-resolution JPEGs forever.
     */
    suspend fun pruneOtherDates(keepDate: String) {
        val keep = DateUtils.toCalendarDate(keepDate)
        dataStore.edit { prefs ->
            val current = prefs[EVIDENCE_KEY]?.let(::decode).orEmpty()
            val (kept, stale) = current.partition { it.day() == keep }
            if (stale.isEmpty()) return@edit
            stale.forEach { entry -> entry.photoFilePath?.let(photoFileStore::delete) }
            prefs[EVIDENCE_KEY] = gson.toJson(kept)
        }
    }

    /**
     * Every date this store compares goes through here, including the ones already on disk.
     *
     * The mapper now hands over a plain `yyyy-MM-dd`, but builds before it filed evidence under the
     * raw `DateTime @db.Date` the API returns ("2026-07-31T00:00:00.000Z"). Comparing those two
     * spellings literally is what made [pruneOtherDates] read today's own entry as stale and delete
     * the photo behind it, so the entries an upgrade inherits are matched by day too rather than
     * swept on first launch.
     */
    private fun AttendancePunchEvidence.day(): String = DateUtils.toCalendarDate(date)

    private suspend fun read(): List<AttendancePunchEvidence> {
        val raw = dataStore.data.first()[EVIDENCE_KEY] ?: return emptyList()
        return decode(raw)
    }

    private fun decode(raw: String): List<AttendancePunchEvidence> =
        runCatching { gson.fromJson<List<AttendancePunchEvidence>>(raw, LIST_TYPE) }.getOrDefault(emptyList())
}
