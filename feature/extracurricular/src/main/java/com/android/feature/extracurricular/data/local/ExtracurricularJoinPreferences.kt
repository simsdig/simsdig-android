package com.android.feature.extracurricular.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.feature.extracurricular.domain.model.MemberStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Remembers the outcome of a student's join request, keyed by user + club.
 *
 * The backend gives a student no way to read their own membership back:
 *  - the public detail lists APPROVED members by name only, with no user id to match on;
 *  - the authenticated record (`GET api/extracurriculars/{id}`) is the management view
 *    and is forbidden for students;
 *  - there is no "my memberships" endpoint.
 *
 * The join response is therefore the only membership signal a student ever receives, and
 * it dies with the screen. Recording it here is what stops the button resetting to
 * "Ajukan Bergabung" on the next visit. This is a client-side stand-in, not a source of
 * truth: [com.android.feature.extracurricular.domain.usecase.GetMembershipStatusUseCase]
 * overrides it whenever the authenticated record is actually readable.
 */
class ExtracurricularJoinPreferences(
    private val dataStore: DataStore<Preferences>,
) {
    /** Scoped by user id so a shared device never shows one student another's state. */
    private fun keyPrefix(userId: String) = "ekskul_join_${userId}_"

    private fun key(userId: String, extracurricularId: String) =
        stringPreferencesKey(keyPrefix(userId) + extracurricularId)

    suspend fun getStatus(userId: String, extracurricularId: String): MemberStatus? {
        val raw = dataStore.data.first()[key(userId, extracurricularId)] ?: return null
        return raw.toMemberStatusOrNull()
    }

    /**
     * Every club this user has a recorded status for, as club id -> status. Backed by the
     * DataStore flow, so a join recorded on the detail screen reaches the list card without
     * the list needing to reload.
     */
    fun statusesFlow(userId: String): Flow<Map<String, MemberStatus>> {
        val prefix = keyPrefix(userId)
        return dataStore.data.map { prefs ->
            prefs.asMap().mapNotNull { (key, value) ->
                if (!key.name.startsWith(prefix)) return@mapNotNull null
                val status = (value as? String)?.toMemberStatusOrNull() ?: return@mapNotNull null
                key.name.removePrefix(prefix) to status
            }.toMap()
        }
    }

    // Exact match only — unlike MemberStatus.fromApiKey, an unreadable value here means
    // "nothing recorded", not "pending".
    private fun String.toMemberStatusOrNull(): MemberStatus? =
        MemberStatus.entries.find { it.name == this }

    suspend fun setStatus(userId: String, extracurricularId: String, status: MemberStatus) {
        dataStore.edit { prefs -> prefs[key(userId, extracurricularId)] = status.name }
    }

    suspend fun clearStatus(userId: String, extracurricularId: String) {
        dataStore.edit { prefs -> prefs.remove(key(userId, extracurricularId)) }
    }
}
