package com.android.feature.attendance.data.local

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey

/**
 * The key one of the attendance stores writes under, namespaced by the signed-in user.
 *
 * These three stores hold a punch the device made, not something the server can re-derive: a queued
 * punch replays with whatever token is current, and the evidence and refusal records are read back
 * as "what you sent today". Under one shared key on a device two people sign into — a teacher's
 * phone lent to a student, the same phone after a role change — a punch queued by one account was
 * replayed under the other's session, recording attendance for the wrong person.
 *
 * A store therefore reads and writes under `<name>_<userId>`, and nothing else can see it.
 *
 * The key without a user id is what every build before this one wrote to. It is inherited by the
 * first signed-in user to touch the store afterwards, rather than dropped: what is in there is an
 * unsent punch, and discarding it loses attendance the user believes they have already recorded.
 * On the shared device that inheritance can hand the entry to the wrong account exactly once,
 * during the upgrade — which is still strictly better than the shared key, where it happened on
 * every switch.
 */
internal class UserScopedKey(
    private val name: String,
    private val currentUserId: suspend () -> String?
) {
    private val sharedKey = stringPreferencesKey(name)

    /**
     * The key for the user signed in right now. Falls back to the shared key while no one is —
     * an attendance screen or a replay without a session is not a case that reaches here, and a
     * bucket named after nobody would just strand whatever landed in it.
     */
    suspend fun current(): Preferences.Key<String> {
        val userId = currentUserId()?.takeIf { it.isNotBlank() } ?: return sharedKey
        return stringPreferencesKey("${name}_$userId")
    }

    /** Reads [key], falling back to a pre-upgrade value no write has moved over yet. */
    fun read(prefs: Preferences, key: Preferences.Key<String>): String? = prefs[key] ?: prefs[sharedKey]

    /**
     * Every account's blob, for the one caller that must see past the scoping: the photo sweep
     * deletes files nothing points at, and another account's pending punch still points at one.
     */
    fun readAll(prefs: Preferences): List<String> =
        prefs.asMap().mapNotNull { (key, value) ->
            if (key.name == name || key.name.startsWith("${name}_")) value as? String else null
        }

    /** Every account's key, for a write that has to reach past the scoping the same way [readAll] reads. */
    fun allKeys(prefs: Preferences): List<Preferences.Key<String>> =
        prefs.asMap().keys.mapNotNull { key ->
            if (key.name == name || key.name.startsWith("${name}_")) stringPreferencesKey(key.name) else null
        }

    /** Call first inside every `edit`: moves the pre-upgrade value over, once. */
    fun adoptShared(prefs: MutablePreferences, key: Preferences.Key<String>) {
        if (key == sharedKey) return

        val inherited = prefs.remove(sharedKey) ?: return
        if (prefs[key] == null) prefs[key] = inherited
    }
}
