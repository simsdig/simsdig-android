package com.android.feature.auth.oauth

internal const val CHROME_PACKAGE = "com.android.chrome"

/**
 * Chrome first when it can host a Custom Tab, then the default browser (SG-222): vendor browsers may not hand the callback back to the app.
 * Nothing further is chosen on the user's behalf: any app can declare a Custom Tabs service and this page asks for a password.
 */
internal fun chooseSignInBrowser(customTabsProviders: List<String>, defaultBrowser: String?): String? =
    when {
        CHROME_PACKAGE in customTabsProviders -> CHROME_PACKAGE
        defaultBrowser != null && defaultBrowser in customTabsProviders -> defaultBrowser
        else -> null
    }
