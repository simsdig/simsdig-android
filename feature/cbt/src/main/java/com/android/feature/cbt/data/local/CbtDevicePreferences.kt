package com.android.feature.cbt.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import java.util.UUID

// Survives logout: regenerating it makes the student's own device trip the 409 binding guard (CR-422).
class CbtDevicePreferences(
    private val dataStore: DataStore<Preferences>,
) {
    suspend fun getOrCreateDeviceId(): String {
        val existing = dataStore.data.first()[DEVICE_ID_KEY]
        if (existing != null) return existing

        val generated = UUID.randomUUID().toString()
        dataStore.edit { prefs -> prefs[DEVICE_ID_KEY] = generated }
        return generated
    }

    private companion object {
        val DEVICE_ID_KEY = stringPreferencesKey("cbt_device_id")
    }
}
