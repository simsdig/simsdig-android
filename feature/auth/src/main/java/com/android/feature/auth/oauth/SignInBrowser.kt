package com.android.feature.auth.oauth

/** Chrome's stable channel, the browser the sign-in page goes to first. */
internal const val CHROME_PACKAGE = "com.android.chrome"

/**
 * Picks the browser the sign-in page opens in (SG-222).
 *
 * The callback only comes back to the app when the browser hands `https://…/callback` over to it,
 * and whether it does is up to the browser, not Android. Chrome does it for a verified App Link,
 * while a vendor browser such as the one Vivo ships simply loads the page, which leaves the user on
 * "Lanjutkan di aplikasi SIMSDIG". So Chrome comes first whenever it can host a Custom Tab, and the
 * default browser second when it can.
 *
 * Nothing further down the list is chosen on the user's behalf. Any app can declare a Custom Tabs
 * service, and this page asks for a password, so a browser the user did not pick is never handed
 * it. Null sends the page to the default browser as a plain link, or to the system chooser when no
 * default is set, which is how it went before SG-222.
 *
 * [customTabsProviders] are the packages that offer a Custom Tabs service. [defaultBrowser] is the
 * package that opens web links by default: the system chooser's when none is set, which never
 * offers Custom Tabs, or null when nothing resolves at all.
 */
internal fun chooseSignInBrowser(customTabsProviders: List<String>, defaultBrowser: String?): String? =
    when {
        CHROME_PACKAGE in customTabsProviders -> CHROME_PACKAGE
        defaultBrowser != null && defaultBrowser in customTabsProviders -> defaultBrowser
        else -> null
    }
