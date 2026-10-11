package com.android.feature.auth.oauth

import com.android.feature.auth.FIREFOX
import com.android.feature.auth.SAMSUNG_INTERNET
import com.android.feature.auth.SYSTEM_CHOOSER
import com.android.feature.auth.VIVO_BROWSER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SignInBrowserTest {

    @Test
    fun `chrome is chosen over a default browser that also offers custom tabs`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = listOf(FIREFOX, CHROME_PACKAGE),
            defaultBrowser = FIREFOX
        )

        assertEquals(CHROME_PACKAGE, chosen)
    }

    @Test
    fun `chrome is chosen when the default browser cannot host a custom tab`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = listOf(CHROME_PACKAGE),
            defaultBrowser = VIVO_BROWSER
        )

        assertEquals(CHROME_PACKAGE, chosen)
    }

    @Test
    fun `without chrome the default browser is chosen when it offers custom tabs`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = listOf(SAMSUNG_INTERNET, FIREFOX),
            defaultBrowser = FIREFOX
        )

        assertEquals(FIREFOX, chosen)
    }

    @Test
    fun `without chrome another provider is not picked for a default browser that offers none`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = listOf(SAMSUNG_INTERNET, FIREFOX),
            defaultBrowser = VIVO_BROWSER
        )

        assertNull("the password page goes to the browser the user picked, as a plain link", chosen)
    }

    @Test
    fun `without chrome or a default browser no provider is picked, so the system chooser asks`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = listOf(FIREFOX, SAMSUNG_INTERNET),
            defaultBrowser = SYSTEM_CHOOSER
        )

        assertNull(chosen)
    }

    @Test
    fun `nothing is chosen when nothing resolves a web link at all`() {
        val chosen = chooseSignInBrowser(
            customTabsProviders = emptyList(),
            defaultBrowser = null
        )

        assertNull(chosen)
    }
}
