package com.android.feature.profile.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri

/**
 * Opens one of the school's web pages in a Custom Tab, or in whatever browser is there when no
 * browser can host one.
 *
 * Unlike sign-in (`CustomTabsLauncher` in :feature:auth) nothing comes back from this page through a
 * link, so no Custom Tabs session is needed: the user returns with Back and the screen re-reads.
 *
 * @return false when nothing installed can open a web page.
 */
fun Context.openSchoolWebPage(url: String): Boolean = try {
    CustomTabsIntent.Builder()
        .setShowTitle(true)
        .build()
        .launchUrl(this, url.toUri())
    true
} catch (e: ActivityNotFoundException) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
