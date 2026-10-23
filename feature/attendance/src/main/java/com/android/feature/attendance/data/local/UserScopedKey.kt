package com.android.feature.attendance.data.local

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey

internal class UserScopedKey(
    private val name: String,
    private val currentUserId: suspend () -> String?
) {
    private val sharedKey = stringPreferencesKey(name)

    suspend fun current(): Preferences.Key<String> {
        // No session falls back to the shared key; a bucket named after nobody would strand what lands in it.
        val userId = currentUserId()?.takeIf { it.isNotBlank() } ?: return sharedKey
        return stringPreferencesKey("${name}_$userId")
    }

    fun read(prefs: Preferences, key: Preferences.Key<String>): String? = prefs[key] ?: prefs[sharedKey]

    // Only for the photo sweep, which must see past the scoping.
    fun readAll(prefs: Preferences): List<String> =
        prefs.asMap().mapNotNull { (key, value) ->
            if (key.name == name || key.name.startsWith("${name}_")) value as? String else null
        }

    fun allKeys(prefs: Preferences): List<Preferences.Key<String>> =
        prefs.asMap().keys.mapNotNull { key ->
            if (key.name == name || key.name.startsWith("${name}_")) stringPreferencesKey(key.name) else null
        }

    fun adoptShared(prefs: MutablePreferences, key: Preferences.Key<String>) {
        if (key == sharedKey) return

        val inherited = prefs.remove(sharedKey) ?: return
        if (prefs[key] == null) prefs[key] = inherited
    }
}
