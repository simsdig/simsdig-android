package com.android.core.common.device

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException
import java.util.UUID

/**
 * The per-install id an exam attempt (CR-422) or a one-device quiz attempt (SG-731) is bound to, one for both.
 * Survives logout: regenerating it makes the student's own device trip the 409 binding guard.
 */
class DevicePreferences(
    private val dataStore: DataStore<Preferences>,
) {
    /**
     * Null when the preferences file cannot be read or the new id cannot be written (a full disk).
     * An unsaved id is not handed out: the next start would mint another and trip the binding guard.
     * Any failure is caught, not only IOException: a throw here would close the app at the start.
     */
    suspend fun getOrCreateDeviceId(): String? = try {
        dataStore.data.first()[DEVICE_ID_KEY] ?: createDeviceId()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Device id could not be read or saved", e)
        null
    }

    // Decided inside one edit, so two first starts at once still end up with the same stored id.
    private suspend fun createDeviceId(): String {
        val generated = UUID.randomUUID().toString()
        val saved = dataStore.edit { prefs ->
            if (prefs[DEVICE_ID_KEY] == null) prefs[DEVICE_ID_KEY] = generated
        }
        return checkNotNull(saved[DEVICE_ID_KEY])
    }

    private companion object {
        const val TAG = "DevicePreferences"
        // Keeps its exam name: attempts already bound are bound to the value saved under it.
        val DEVICE_ID_KEY = stringPreferencesKey("cbt_device_id")
    }
}
