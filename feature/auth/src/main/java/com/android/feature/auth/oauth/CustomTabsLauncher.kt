package com.android.feature.auth.oauth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.annotation.ColorInt
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent

/**
 * Opens the school's sign-in page in the system browser.
 *
 * **Why not a WebView.** Cloudflare Turnstile refuses a WebView, passkeys are unavailable in one,
 * and a Google or Apple redirect cannot land back inside it. All three work in the system browser,
 * which is also what RFC 8252 requires of a native OAuth client: the app never sees the password,
 * and the browser's own cookie jar is what the user recognises as being signed in.
 *
 * **On the task stack.** The tab is deliberately launched into the caller's task when the caller is
 * an [Activity]. `MainActivity` is `singleTask`, so the App Link arriving back from the browser
 * brings it forward and clears the tab off the top on its way. Adding `FLAG_ACTIVITY_NEW_TASK`
 * there would put the tab in a task of its own, and it would still be sitting behind the app after
 * a successful sign-in.
 *
 * This is a thin wrapper on purpose. There is no branch here worth a unit test that a JVM test
 * could reach; what it wraps is entirely `Intent` dispatch, which only a device exercises.
 */
object CustomTabsLauncher {

    private const val TAG = "CustomTabsLauncher"

    /**
     * Returns false when the device could not be made to open [url] at all, which is the one case
     * the caller has to show something for. A device with no Custom Tabs provider is *not* that
     * case: [CustomTabsIntent] resolves to an ordinary `ACTION_VIEW`, so the default browser takes
     * it, and the explicit fallback below covers the rest.
     *
     * [toolbarColor] is the app theme's surface, resolved by the caller: the browser paints the
     * toolbar from an ARGB int and picks its own light or dark glyphs to suit it, which is how the
     * tab follows the theme without this object knowing which theme is on.
     */
    fun open(context: Context, url: String, @ColorInt toolbarColor: Int): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false

        val launched = runCatching {
            CustomTabsIntent.Builder()
                // Domain only, as the design has it: the page's own <title> would put a second
                // line of text under the address for no gain.
                .setShowTitle(false)
                .setDefaultColorSchemeParams(
                    CustomTabColorSchemeParams.Builder()
                        .setToolbarColor(toolbarColor)
                        .build()
                )
                // The user has to be able to read the school's domain to trust the page they are
                // typing a password into, so the URL bar stays put.
                .setUrlBarHidingEnabled(false)
                .build()
                .apply { if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                .launchUrl(context, uri)
            true
        }.getOrElse { cause ->
            Log.w(TAG, "no custom tabs provider took the sign-in page, falling back", cause)
            false
        }
        if (launched) return true

        return runCatching {
            val fallback = Intent(Intent.ACTION_VIEW, uri)
                .apply { if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(fallback)
            true
        }.getOrElse { cause ->
            Log.e(TAG, "this device has no browser to sign in with", cause)
            false
        }
    }
}
