package com.android.feature.extracurricular.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.feature.extracurricular.domain.model.MemberStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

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

    private fun String.toMemberStatusOrNull(): MemberStatus? =
        MemberStatus.entries.find { it.name == this }

    suspend fun setStatus(userId: String, extracurricularId: String, status: MemberStatus) {
        dataStore.edit { prefs -> prefs[key(userId, extracurricularId)] = status.name }
    }

    suspend fun clearStatus(userId: String, extracurricularId: String) {
        dataStore.edit { prefs -> prefs.remove(key(userId, extracurricularId)) }
    }
}
