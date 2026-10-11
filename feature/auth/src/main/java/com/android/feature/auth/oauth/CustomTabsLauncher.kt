package com.android.feature.auth.oauth

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.annotation.ColorInt
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.browser.customtabs.CustomTabsService
import androidx.browser.customtabs.CustomTabsServiceConnection
import androidx.browser.customtabs.CustomTabsSession
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Opens the school's sign-in page in the system browser.
 *
 * **Why not a WebView.** Cloudflare Turnstile refuses a WebView, passkeys are unavailable in one,
 * and a Google or Apple redirect cannot land back inside it. All three work in the system browser,
 * which is also what RFC 8252 requires of a native OAuth client: the app never sees the password,
 * and the browser's own cookie jar is what the user recognises as being signed in.
 *
 * **Which browser.** The one [chooseSignInBrowser] picks, which is Chrome whenever it can host a
 * Custom Tab, not simply the default browser: a browser that does not hand the callback back to the
 * app strands the user on the callback page (SG-222).
 *
 * **Why a session.** Core's login page signs in with a `fetch` and then moves to the callback from
 * script. Chrome hands such a navigation to an app only while the tap that started it is recent, and
 * not at all after about 15 seconds, so a slow phone or network leaves the user on the callback page.
 * A tab opened through a [CustomTabsSession] tells Chrome which app opened it, and Chrome then sends a
 * link that app owns back to it without those limits. The session needs a bound Custom Tabs service,
 * which is why this is an object with a lifetime: [connect] binds while the sign-in screen is shown,
 * so the session is normally ready before the user taps Masuk, and [open] binds again on the spot
 * when the browser has been stopped, updated or swapped since.
 *
 * **On the task stack.** The tab is deliberately launched into the caller's task when the caller is
 * an [Activity]. `MainActivity` is `singleTask`, so the App Link arriving back from the browser
 * brings it forward and clears the tab off the top on its way. Adding `FLAG_ACTIVITY_NEW_TASK`
 * there would put the tab in a task of its own, and it would still be sitting behind the app after
 * a successful sign-in.
 *
 * Everything here is `PackageManager` queries, service binding and `Intent` dispatch, which only a
 * device exercises. The one decision worth a unit test, which browser, is [chooseSignInBrowser].
 * Binding and the callbacks all run on the main thread.
 */
internal class CustomTabsLauncher(private val appContext: Context) {

    private var connection: SessionConnection? = null
    private val session = MutableStateFlow<SessionState>(SessionState.Waiting)

    /** Binds to the browser [open] would use, unless it is bound to it already. */
    fun connect() {
        connectTo(chooseBrowser())
    }

    fun disconnect() {
        connection?.let { runCatching { appContext.unbindService(it) } }
        connection = null
        session.value = SessionState.Waiting
    }

    /**
     * Returns false when the device could not be made to open [url] at all, which is the one case
     * the caller has to show something for. A device with no Custom Tabs provider is *not* that
     * case: the page goes to the default browser as a plain link, and the explicit fallback below
     * covers the rest.
     *
     * Waits up to [SESSION_WAIT_MILLIS] for the session when the browser has only just been bound,
     * and opens the tab without one after that, or at once when the binding is known to be dead,
     * rather than leave the user waiting on the button.
     *
     * [toolbarColor] is the app theme's surface, resolved by the caller: the browser paints the
     * toolbar from an ARGB int and picks its own light or dark glyphs to suit it, which is how the
     * tab follows the theme without this object knowing which theme is on.
     */
    suspend fun open(context: Context, url: String, @ColorInt toolbarColor: Int): Boolean {
        val uri = runCatching { url.toUri() }.getOrNull() ?: return false
        val browser = chooseBrowser()
        val tabSession = if (connectTo(browser)) {
            withTimeoutOrNull(SESSION_WAIT_MILLIS) {
                (session.first { it != SessionState.Waiting } as? SessionState.Ready)?.session
            }
        } else {
            null
        }
        if (browser != null && tabSession == null) {
            Log.w(TAG, "no custom tabs session from $browser, opening the sign-in page without one")
        }

        val launched = runCatching {
            CustomTabsIntent.Builder(tabSession)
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
                .apply {
                    // A session already names its browser. Without one the system would pick the
                    // default browser, so the chosen one is named here instead.
                    if (tabSession == null && browser != null) intent.setPackage(browser)
                    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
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

    /**
     * Makes sure [browser]'s Custom Tabs service is bound, and says whether a session can be
     * expected from it. False when there is no browser to bind or the bind is refused, so [open]
     * does not wait for a session that will never come.
     */
    private fun connectTo(browser: String?): Boolean {
        connection?.let { if (it.browser == browser && !it.isDead) return true }
        disconnect()
        if (browser == null) return false

        val fresh = SessionConnection(browser)
        val bound = runCatching { CustomTabsClient.bindCustomTabsService(appContext, browser, fresh) }
            .getOrDefault(false)
        if (!bound) {
            // Android asks for an unbind even when bindService returned false.
            runCatching { appContext.unbindService(fresh) }
            return false
        }
        connection = fresh
        return true
    }

    private fun chooseBrowser(): String? {
        val packageManager = appContext.packageManager
        // Both queries need the <queries> entries in this module's manifest from Android 11 on;
        // without them every browser is invisible and the page would always go out as a plain link.
        val providers = packageManager
            .queryIntentServices(Intent(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION), 0)
            .map { it.serviceInfo.packageName }
            .distinct()
        val defaultBrowser = packageManager
            .resolveActivity(
                Intent(Intent.ACTION_VIEW, "https://".toUri()).addCategory(Intent.CATEGORY_BROWSABLE),
                PackageManager.MATCH_DEFAULT_ONLY
            )
            ?.activityInfo
            ?.packageName
        return chooseSignInBrowser(providers, defaultBrowser)
    }

    private inner class SessionConnection(val browser: String) : CustomTabsServiceConnection() {

        /** The binding will never connect again, so the next [connectTo] has to make a new one. */
        var isDead = false
            private set

        override fun onCustomTabsServiceConnected(name: ComponentName, client: CustomTabsClient) {
            if (connection !== this) return
            // Starts the browser's process early, so the tab opens without a cold start.
            client.warmup(0L)
            session.value = client.newSession(null)
                ?.let(SessionState::Ready)
                ?: SessionState.Unavailable
        }

        // The browser's process died. Android binds again by itself once the service restarts, and
        // that connect brings a fresh session; until then the old one is no use.
        override fun onServiceDisconnected(name: ComponentName) {
            if (connection === this) session.value = SessionState.Waiting
        }

        // The browser was force-stopped, updated or disabled. No session is coming from this
        // binding, so a tap waiting on one is let go at once.
        override fun onBindingDied(name: ComponentName) {
            isDead = true
            if (connection === this) session.value = SessionState.Unavailable
        }

        // The browser declared the service but returned nothing to bind to.
        override fun onNullBinding(name: ComponentName) {
            onBindingDied(name)
        }
    }

    /** Where the session of the current binding stands. */
    private sealed interface SessionState {
        /** Bound, or about to be bound again after the browser's process died. */
        data object Waiting : SessionState

        class Ready(val session: CustomTabsSession) : SessionState

        /** The binding is dead or the browser refused a session: none is coming. */
        data object Unavailable : SessionState
    }

    private companion object {
        const val TAG = "CustomTabsLauncher"

        /**
         * Long enough for a browser that a low-memory phone has just killed to start again, which
         * the sign-in needs the session for. The Masuk button shows its spinner meanwhile.
         */
        const val SESSION_WAIT_MILLIS = 3_000L
    }
}

/**
 * A [CustomTabsLauncher] bound for as long as the calling screen is shown, so that the session is
 * ready by the time the user taps Masuk. It binds through the application context: the binding must
 * not hold the activity, which the browser covers for the whole sign-in.
 */
@Composable
internal fun rememberCustomTabsLauncher(): CustomTabsLauncher {
    val appContext = LocalContext.current.applicationContext
    val launcher = remember(appContext) { CustomTabsLauncher(appContext) }
    DisposableEffect(launcher) {
        launcher.connect()
        onDispose { launcher.disconnect() }
    }
    return launcher
}
