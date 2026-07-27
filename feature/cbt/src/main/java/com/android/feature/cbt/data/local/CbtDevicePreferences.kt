package com.android.feature.cbt.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Stable per-device identifier for exam attempt device binding (CR-422). Generated once and
 * persisted forever: regenerating it on every launch would make a student's own device look like
 * a different one on their next visit and wrongly trip the 409 device-binding guard.
 *
 * Reuses the shared DataStore instance from `core.common.di.dataStoreModule` (no extra file) —
 * intentionally left out of `AuthPreferences.clear()`, since a device identifier must survive
 * logout/login, unlike session data.
 */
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
