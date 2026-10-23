package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.android.feature.attendance.util.DateUtils
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.first

/**
 * Keeps the evidence sent with each of today's punches so the attendance screen can show it back —
 * see [AttendancePunchEvidence] for why the server cannot supply it.
 *
 * Same "flat store, JSON-blob-in-a-string-key" convention as [AttendanceOfflineQueueStore] and
 * scoped to the signed-in user the same way ([UserScopedKey]) — "what you sent today" is the one
 * thing that must not be answered with someone else's selfie. One addition on top: it owns the
 * photo files it points at. An entry is only ever replaced or pruned through
 * here, and both paths delete the file they orphan — which is also what finally cleans up after the
 * punch flow, since a successful punch used to drop its `localPhotoFilePath` from state without ever
 * deleting the file behind it.
 */
class AttendanceEvidenceStore(
    private val dataStore: DataStore<Preferences>,
    private val photoFileStore: AttendancePhotoFileStore,
    currentUserId: suspend () -> String?
) {
    private val gson = Gson()
    private val evidenceKey = UserScopedKey("punch_evidence", currentUserId)

    private companion object {
        val LIST_TYPE = object : TypeToken<List<AttendancePunchEvidence>>() {}.type
    }

    suspend fun getForDate(date: String): List<AttendancePunchEvidence> {
        val day = DateUtils.toCalendarDate(date)
        return read().filter { it.day() == day }
    }

    /** Every account's evidence, for the photo sweep — see [AttendanceOfflineQueueStore.getAllForEveryUser]. */
    suspend fun getAllForEveryUser(): List<AttendancePunchEvidence> =
        evidenceKey.readAll(dataStore.data.first()).flatMap(::decode)

    /** Replaces any earlier evidence for the same date, slot and gate — a re-punch supersedes it. */
    suspend fun save(entry: AttendancePunchEvidence) {
        val normalized = entry.copy(date = DateUtils.toCalendarDate(entry.date))
        val key = evidenceKey.current()
        dataStore.edit { prefs ->
            evidenceKey.adoptShared(prefs, key)
            val current = prefs[key]?.let(::decode).orEmpty()
            val (superseded, kept) = current.partition {
                it.day() == normalized.date && it.slotId == normalized.slotId && it.isCheckIn == normalized.isCheckIn
            }
            superseded.forEach { old ->
                old.photoFilePath?.takeIf { it != normalized.photoFilePath }?.let(photoFileStore::delete)
            }
            prefs[key] = gson.toJson(kept + normalized)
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
        val key = evidenceKey.current()
        dataStore.edit { prefs ->
            evidenceKey.adoptShared(prefs, key)
            val current = prefs[key]?.let(::decode).orEmpty()
            val (kept, stale) = current.partition { it.day() == keep }
            if (stale.isEmpty()) return@edit
            stale.forEach { entry -> entry.photoFilePath?.let(photoFileStore::delete) }
            prefs[key] = gson.toJson(kept)
        }
    }

    /**
     * Every date this store compares goes through here, including the ones already on disk.
     *
     * This is about local data, not about the wire: the server honours `format: date` now (CR-608)
     * and the mapper passes a plain `yyyy-MM-dd` straight through, but builds from before that filed
     * evidence under the raw `DateTime @db.Date` the API used to return
     * ("2026-07-31T00:00:00.000Z"), and those rows outlive the upgrade. Comparing the two spellings
     * literally is what made [pruneOtherDates] read today's own entry as stale and delete the photo
     * behind it, so an inherited entry is matched by day rather than swept on first launch.
     */
    private fun AttendancePunchEvidence.day(): String = DateUtils.toCalendarDate(date)

    private suspend fun read(): List<AttendancePunchEvidence> {
        val key = evidenceKey.current()
        val raw = evidenceKey.read(dataStore.data.first(), key) ?: return emptyList()
        return decode(raw)
    }

    /**
     * Drops every row this build cannot read, which the next write then leaves out for good.
     *
     * Builds from before SG-163 saved this class under R8's renamed field names, so those rows come
     * back with `null` in fields Kotlin declares non-null (Gson never checks). One of them reaching
     * [day] crashed every punch on that phone. Its photo, if any, is no longer referenced and the
     * photo sweep removes it.
     */
    private fun decode(raw: String): List<AttendancePunchEvidence> =
        runCatching { gson.fromJson<List<AttendancePunchEvidence?>>(raw, LIST_TYPE) }
            .getOrNull()
            .orEmpty()
            .filterNotNull()
            .filter { it.isReadable() }

    @Suppress("SENSELESS_COMPARISON")
    private fun AttendancePunchEvidence.isReadable(): Boolean = date != null && slotId != null
}
