package com.android.feature.auth.oauth

/** Chrome's stable channel, the browser the sign-in page goes to first. */
internal const val CHROME_PACKAGE = "com.android.chrome"

/**
 * Picks the browser the sign-in page opens in (SG-222).
 *
 * The callback only comes back to the app when the browser hands `https://…/callback` over to it,
 * and whether it does is up to the browser, not Android. Chrome does it for a verified App Link,
 * while a vendor browser such as the one Vivo ships simply loads the page, which leaves the user on
 * "Lanjutkan di aplikasi SIMSDIG". So the default browser is not taken as it is: Chrome comes first
 * whenever it can host a Custom Tab, then the default browser when it can, then any other Custom
 * Tabs provider.
 *
 * [customTabsProviders] are the packages that offer a Custom Tabs service, in the order the system
 * lists them. [defaultBrowser] is the package set to open web links, or null when none is set.
 * Returns null when no installed browser offers Custom Tabs: the page then goes to the default
 * browser as a plain link, which is all there is left to try.
 */
internal fun chooseSignInBrowser(customTabsProviders: List<String>, defaultBrowser: String?): String? =
    when {
        CHROME_PACKAGE in customTabsProviders -> CHROME_PACKAGE
        defaultBrowser != null && defaultBrowser in customTabsProviders -> defaultBrowser
        else -> customTabsProviders.firstOrNull()
    }
