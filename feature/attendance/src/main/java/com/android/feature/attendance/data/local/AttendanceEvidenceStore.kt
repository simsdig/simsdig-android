package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.android.feature.attendance.util.DateUtils
import com.google.gson.Gson
import kotlinx.coroutines.flow.first

class AttendanceEvidenceStore(
    private val dataStore: DataStore<Preferences>,
    private val photoFileStore: AttendancePhotoFileStore,
    currentUserId: suspend () -> String?
) {
    private val gson = Gson()
    private val evidenceKey = UserScopedKey("punch_evidence", currentUserId)

    suspend fun getForDate(date: String): List<AttendancePunchEvidence> {
        val day = DateUtils.toCalendarDate(date)
        return read().filter { it.day() == day }
    }

    suspend fun getAllForEveryUser(): List<AttendancePunchEvidence> =
        evidenceKey.readAll(dataStore.data.first()).flatMap(::decode)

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

    private fun AttendancePunchEvidence.day(): String = DateUtils.toCalendarDate(date)

    private suspend fun read(): List<AttendancePunchEvidence> {
        val key = evidenceKey.current()
        val raw = evidenceKey.read(dataStore.data.first(), key) ?: return emptyList()
        return decode(raw)
    }

    private fun decode(raw: String): List<AttendancePunchEvidence> =
        gson.fromSavedList(raw, AttendancePunchEvidence::class.java, "date", "slotId")
}
