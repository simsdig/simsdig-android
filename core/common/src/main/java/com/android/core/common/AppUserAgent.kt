package com.android.core.common

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import okhttp3.OkHttp

/**
 * The product token this app introduces itself with — on every native request (AND-101) and,
 * appended to the browser's own, in the login WebView.
 *
 * Shape: `SIMSDIG/2.0.2 (Android 16; SM-A546E; com.simsdig.app)`. A product token followed by the
 * same parenthesised comment a browser sends, because that comment is what the backend's UA parser
 * (`@ua-parser-js/pro-personal` in Core's `src/server/utils/clientInfo.ts`) reads to fill the OS and
 * device columns of the login-history audit trail.
 *
 * Why it exists: with no `User-Agent` set, OkHttp signs every request as `okhttp/4.x`. Core
 * registers the parser's `Bots` extension, which deliberately merges libraries with crawlers, so a
 * bare library token is recorded as `isBot: true` and the login row is badged "Terdeteksi bot" —
 * at which point the audit trail can no longer tell the official app from a scripted client. That
 * extension's library patterns are anchored to the start of the string
 * (`/^(...|ok)http\/([\w\.]+)/i`), so leading with the app's own token is what clears the badge;
 * a transport token appended *after* it does not re-trigger the match.
 *
 * The version and package name are read from the installed package rather than a `BuildConfig`
 * constant, so a flavour's `versionNameSuffix` / `applicationIdSuffix` (`2.0.2-dev`,
 * `com.simsdig.app.dev`) is reported as actually installed and no module has to be kept in step
 * with `:app`'s `versionName`.
 */
object AppUserAgent {

    private const val PRODUCT = "SIMSDIG"
    private const val UNKNOWN = "unknown"

    @Volatile
    private var cached: String? = null

    /**
     * What every OkHttp caller in the app sends: the app token with OkHttp's own product token kept
     * on the end, so the transport stays visible without being mistaken for the client.
     *
     * `SIMSDIG/2.0.2 (Android 16; SM-A546E; com.simsdig.app) okhttp/4.12.0`
     *
     * One definition, so the shared clients in `:core:network` and the throwaway ones a PDF
     * download builds cannot drift apart.
     */
    fun forOkHttp(context: Context): String = "${token(context)} okhttp/${OkHttp.VERSION}"

    /**
     * The app token on its own, for a caller that is not OkHttp — the login WebView, which appends
     * it to the browser's own UA.
     *
     * Built once and cached; nothing in it changes while the process lives.
     */
    fun token(context: Context): String {
        cached?.let { return it }

        val app = context.applicationContext
        return format(
            version = versionNameOf(app),
            androidRelease = Build.VERSION.RELEASE,
            deviceModel = Build.MODEL,
            packageName = app.packageName
        ).also { cached = it }
    }

    /**
     * Assembles the token from parts already read off the device.
     *
     * Every part is reduced to printable ASCII with the comment delimiters removed: a header value
     * is ASCII-only (OkHttp throws on anything else) and `Build.MODEL` is free-form vendor text, so
     * a stray `;` or `)` from an OEM must not be able to split the token into something that parses
     * as a different client.
     */
    internal fun format(
        version: String?,
        androidRelease: String?,
        deviceModel: String?,
        packageName: String?
    ): String = "$PRODUCT/${clean(version)} " +
        "(Android ${clean(androidRelease)}; ${clean(deviceModel)}; ${clean(packageName)})"

    private fun clean(value: String?): String =
        value.orEmpty()
            .filter { it in ' '..'~' && it != '(' && it != ')' && it != ';' }
            .trim()
            .ifEmpty { UNKNOWN }

    private fun versionNameOf(app: Context): String? = try {
        val packageManager = app.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(app.packageName, 0)
        }
        info.versionName
    } catch (e: PackageManager.NameNotFoundException) {
        // Cannot happen for the running package, but the API is checked — a missing version is
        // reported as unknown rather than taking the sign-in down with it.
        null
    }
}
