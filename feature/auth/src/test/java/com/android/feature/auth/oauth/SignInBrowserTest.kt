package com.android.feature.auth.oauth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SignInBrowserTest {

    private val vivoBrowser = "com.vivo.browser"
    private val firefox = "org.mozilla.firefox"
    private val samsungInternet = "com.sec.android.app.sbrowser"

    @Test
    fun `chrome is chosen over a default browser that also offers custom tabs`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = listOf(firefox, CHROME_PACKAGE),
            defaultBrowser = firefox
        )

        assertEquals(CHROME_PACKAGE, chosen)
    }

    @Test
    fun `chrome is chosen when the default browser cannot host a custom tab`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = listOf(CHROME_PACKAGE),
            defaultBrowser = vivoBrowser
        )

        assertEquals(CHROME_PACKAGE, chosen)
    }

    @Test
    fun `without chrome the default browser is chosen when it offers custom tabs`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = listOf(samsungInternet, firefox),
            defaultBrowser = firefox
        )

        assertEquals(firefox, chosen)
    }

    @Test
    fun `without chrome the first provider is chosen when the default browser offers none`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = listOf(samsungInternet, firefox),
            defaultBrowser = vivoBrowser
        )

        assertEquals(samsungInternet, chosen)
    }

    @Test
    fun `without chrome the first provider is chosen when no default browser is set`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = listOf(firefox, samsungInternet),
            defaultBrowser = null
        )

        assertEquals(firefox, chosen)
    }

    @Test
    fun `nothing is chosen when no browser offers custom tabs, so the page goes out as a plain link`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = emptyList(),
            defaultBrowser = vivoBrowser
        )

        assertNull(chosen)
    }
}
