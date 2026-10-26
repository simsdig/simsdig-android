package com.android.core.common.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionIdentityTest {

    private fun hostOf(baseUrl: String?) = SessionIdentity(userId = "u1", schoolBaseUrl = baseUrl).schoolHost

    @Test
    fun `the school is cut to its host, without path or query`() {
        assertEquals("sims.sman1samarinda.sch.id", hostOf("https://sims.sman1samarinda.sch.id/api/v1?q=Budi"))
    }

    /** java.net.URI gives no host for these, while OkHttp, which every request goes through, reaches them. */
    @Test
    fun `a host with an underscore is kept, as the network layer reads it`() {
        assertEquals("sims_sman3.sch.id", hostOf("https://sims_sman3.sch.id/"))
    }

    @Test
    fun `an unreadable or missing base URL has no host`() {
        assertNull(hostOf("not a url"))
        assertNull(hostOf(null))
    }
}
