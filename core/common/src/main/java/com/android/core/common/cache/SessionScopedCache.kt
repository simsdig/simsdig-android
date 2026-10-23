package com.android.core.common.cache

import com.android.core.common.AuthTokenProvider
import com.android.core.common.SchoolProvider
import java.util.concurrent.ConcurrentHashMap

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

private fun currentSessionScope(): String =
    "${SchoolProvider.getCurrentBaseUrl()}|${AuthTokenProvider.getToken()}"
