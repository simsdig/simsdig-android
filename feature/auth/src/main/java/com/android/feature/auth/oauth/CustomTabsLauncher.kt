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
 * System browser, not a WebView: Turnstile refuses a WebView, passkeys are unavailable and Google/Apple redirects cannot land back in it (RFC 8252).
 * Browser is [chooseSignInBrowser]'s pick: one that does not hand the callback back strands the user (SG-222).
 * Session: Chrome hands a script-driven navigation to an app only within ~15 s of the tap, unless the tab came from a CustomTabsSession. [connect] binds early; [open] rebinds if needed.
 * Launched into the caller's task, never FLAG_ACTIVITY_NEW_TASK: MainActivity is singleTask and the returning App Link clears the tab off the top.
 * Binding and callbacks run on the main thread.
 */
internal class CustomTabsLauncher(private val appContext: Context) {

    private var connection: SessionConnection? = null
    private val session = MutableStateFlow<SessionState>(SessionState.Waiting)

    fun connect() {
        connectTo(chooseBrowser())
    }

    fun disconnect() {
        connection?.let { runCatching { appContext.unbindService(it) } }
        connection = null
        session.value = SessionState.Waiting
    }

    /** Returns false only when the device cannot open [url] at all; no Custom Tabs provider falls back to a plain link. */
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
                .setShowTitle(false)
                .setDefaultColorSchemeParams(
                    CustomTabColorSchemeParams.Builder()
                        .setToolbarColor(toolbarColor)
                        .build()
                )
                .setUrlBarHidingEnabled(false)
                .build()
                .apply {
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

    private fun connectTo(browser: String?): Boolean {
        connection?.let { if (it.browser == browser && !it.isDead) return true }
        disconnect()
        if (browser == null) return false

        val fresh = SessionConnection(browser)
        val bound = runCatching { CustomTabsClient.bindCustomTabsService(appContext, browser, fresh) }
            .getOrDefault(false)
        if (!bound) {
            runCatching { appContext.unbindService(fresh) }
            return false
        }
        connection = fresh
        return true
    }

    private fun chooseBrowser(): String? {
        val packageManager = appContext.packageManager
        // Both queries need the <queries> entries in this module's manifest from Android 11; without them every browser is invisible.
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

        var isDead = false
            private set

        override fun onCustomTabsServiceConnected(name: ComponentName, client: CustomTabsClient) {
            if (connection !== this) return
            client.warmup(0L)
            session.value = client.newSession(null)
                ?.let(SessionState::Ready)
                ?: SessionState.Unavailable
        }

        override fun onServiceDisconnected(name: ComponentName) {
            if (connection === this) session.value = SessionState.Waiting
        }

        override fun onBindingDied(name: ComponentName) {
            isDead = true
            if (connection === this) session.value = SessionState.Unavailable
        }

        override fun onNullBinding(name: ComponentName) {
            onBindingDied(name)
        }
    }

    private sealed interface SessionState {
        data object Waiting : SessionState

        class Ready(val session: CustomTabsSession) : SessionState

        data object Unavailable : SessionState
    }

    private companion object {
        const val TAG = "CustomTabsLauncher"

        const val SESSION_WAIT_MILLIS = 3_000L
    }
}

/** Binds through the application context: the binding must not hold the activity, which the browser covers. */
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
