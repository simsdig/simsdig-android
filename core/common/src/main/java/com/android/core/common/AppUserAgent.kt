package com.android.core.common

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import okhttp3.OkHttp

/**
 * The product token this app sends on every native request (AND-101) and appends to the login WebView's own.
 * Shape: `SIMSDIG/2.0.2 (Android 16; SM-A546E; com.simsdig.app)`. Core's UA parser reads the comment for the login-history OS/device,
 * and its `Bots` extension flags a leading `okhttp/` token as a bot, so the app's own token must come first.
 * Version and package come from the installed package so flavor suffixes are reported as installed.
 */
object AppUserAgent {

    private const val PRODUCT = "SIMSDIG"
    private const val UNKNOWN = "unknown"

    @Volatile
    private var cached: String? = null

    fun forOkHttp(context: Context): String = "${token(context)} okhttp/${OkHttp.VERSION}"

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
     * Every part is reduced to printable ASCII without comment delimiters: OkHttp rejects non-ASCII headers,
     * and an OEM's `;` or `)` in `Build.MODEL` must not split the token.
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
        null
    }
}
