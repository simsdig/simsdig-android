package com.android.core.common.cache

import com.android.core.common.AuthTokenProvider
import com.android.core.common.SchoolProvider
import java.util.concurrent.ConcurrentHashMap

/**
 * An in-memory cache whose entries belong to one session on one school, on top of the usual TTL.
 *
 * Repositories are Koin singletons and logging out does not restart the process, so a plain
 * TTL cache outlives the session that filled it: signing out of a teacher account and into a
 * student one within the TTL served the teacher's letters and profile to the student, and picking
 * a different school served the previous school's announcements — the request host changes
 * ([SchoolProvider]), the repository holding the response does not.
 *
 * Rather than another thing to remember to clear on the way out (the sign-out path already forgot
 * the 401 case), an entry records the identity it was fetched under and a mismatch simply reads as
 * a miss. Both halves of that identity already move on their own: [SchoolProvider] on school
 * selection, and the session token on every sign-in and sign-out.
 */
class SessionScopedCache<K : Any, V : Any>(
    private val ttlMillis: Long,
    private val now: () -> Long = System::currentTimeMillis,
    private val scope: () -> String = ::currentSessionScope
) {
    private val entries = ConcurrentHashMap<K, Entry<V>>()

    fun get(key: K): V? {
        val entry = entries[key] ?: return null

        if (entry.scope != scope() || now() - entry.storedAt >= ttlMillis) {
            entries.remove(key, entry)
            return null
        }

        return entry.value
    }

    fun put(key: K, value: V) {
        entries[key] = Entry(value, scope(), now())
    }

    fun clear() {
        entries.clear()
    }

    private class Entry<V>(val value: V, val scope: String, val storedAt: Long)
}

/** [SessionScopedCache] for a repository that caches a single value rather than a keyed set. */
class SessionScopedValue<V : Any>(
    ttlMillis: Long,
    now: () -> Long = System::currentTimeMillis,
    scope: () -> String = ::currentSessionScope
) {
    private val entries = SessionScopedCache<Unit, V>(ttlMillis, now, scope)

    fun get(): V? = entries.get(Unit)

    fun put(value: V) = entries.put(Unit, value)

    fun clear() = entries.clear()
}

/**
 * Who the cached data belongs to: the school it was fetched from and the session it was fetched
 * with. The token stands in for the user — it is replaced on every sign-in and cleared on sign-out,
 * including the 401 path, which is the case a manual "clear on logout" hook keeps missing.
 */
private fun currentSessionScope(): String =
    "${SchoolProvider.getCurrentBaseUrl()}|${AuthTokenProvider.getToken()}"
