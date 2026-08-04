package com.android.core.common.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The leak these cover is not theoretical: signing out of a teacher account and into a student one
 * on the same device served the teacher's data to the student for as long as the TTL lasted, and
 * switching schools served the previous school's announcements — the repositories are singletons
 * and logging out does not restart the process.
 */
class SessionScopedCacheTest {

    private var scope = "https://sims.sman1samarinda.sch.id/|token-guru"
    private var clock = 0L

    private val cache = SessionScopedCache<String, String>(
        ttlMillis = 2_000L,
        now = { clock },
        scope = { scope }
    )

    @Test
    fun `serves what it stored within the same session`() {
        cache.put("1-5", "surat guru")

        assertEquals("surat guru", cache.get("1-5"))
    }

    @Test
    fun `a new session on the same school does not see the previous account's data`() {
        cache.put("1-5", "surat guru")

        scope = "https://sims.sman1samarinda.sch.id/|token-siswa"

        assertNull(cache.get("1-5"))
    }

    @Test
    fun `switching schools does not see the previous school's data`() {
        scope = "https://staging-sims.sman1samarinda.sch.id/|token-guru"
        cache.put("1-5", "pengumuman staging")

        scope = "https://sims.sman1samarinda.sch.id/|token-guru"

        assertNull(cache.get("1-5"))
    }

    @Test
    fun `signing out empties the cache even though the process lives on`() {
        cache.put("1-5", "surat guru")

        scope = "null|null" // clearSession() nulls both the school and the token

        assertNull(cache.get("1-5"))
    }

    @Test
    fun `still expires on its own TTL inside one session`() {
        cache.put("1-5", "surat guru")

        clock = 2_000L

        assertNull(cache.get("1-5"))
    }

    @Test
    fun `keys stay independent`() {
        cache.put("1-5", "halaman satu")
        cache.put("2-5", "halaman dua")

        assertEquals("halaman satu", cache.get("1-5"))
        assertEquals("halaman dua", cache.get("2-5"))
    }

    @Test
    fun `clear drops everything`() {
        cache.put("1-5", "surat guru")

        cache.clear()

        assertNull(cache.get("1-5"))
    }

    @Test
    fun `the single-value form is scoped the same way`() {
        val value = SessionScopedValue<String>(ttlMillis = 2_000L, now = { clock }, scope = { scope })
        value.put("profil guru")

        scope = "https://sims.sman1samarinda.sch.id/|token-siswa"

        assertNull(value.get())
    }
}
