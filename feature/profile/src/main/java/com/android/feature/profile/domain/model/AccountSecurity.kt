package com.android.feature.profile.domain.model

import java.time.Instant

/**
 * One device the account is signed in on. [current] is the server's own marker for the session
 * that made the request, so the app never has to recognise itself by comparing device strings.
 */
data class ActiveSession(
    val id: String,
    val current: Boolean,
    /** Null when the server recorded no address (it sends an empty string for that). */
    val ip: String?,
    val browserName: String?,
    val osName: String?,
    val deviceType: String?,
    val deviceVendor: String?,
    val deviceModel: String?,
    val signedInAt: Instant,
    /** Refreshed by the server at most once a day, so this is a coarse "last active". */
    val lastActiveAt: Instant,
) {
    val deviceLabel: String
        get() = DeviceIdentity.label(vendor = deviceVendor, model = deviceModel, osName = osName, browser = browserName)

    val kind: DeviceKind
        get() = DeviceIdentity.kind(deviceType = deviceType, osName = osName)
}

data class Passkey(
    val id: String,
    /** Null until the user names it: the browser may supply nothing at registration. */
    val name: String?,
    /** The authenticator, e.g. `Google Password Manager`. Null when the server could not tell. */
    val provider: String?,
    val createdAt: Instant,
    val lastUsedAt: Instant?,
) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() } ?: provider?.takeIf { it.isNotBlank() } ?: UNNAMED

    private companion object {
        const val UNNAMED = "Passkey tanpa nama"
    }
}

enum class LinkProvider { GOOGLE, APPLE }

data class LinkedAccount(
    val provider: LinkProvider,
    val email: String?,
    val linkedAt: Instant,
)

enum class SignInMethod(val label: String) {
    PASSWORD("Kata Sandi"),
    PASSKEY("Passkey"),
    GOOGLE("Google"),
    APPLE("Apple"),
}

data class LoginHistoryEntry(
    val id: String,
    val ip: String?,
    val country: String?,
    val browserName: String?,
    val osName: String?,
    val osVersion: String?,
    val deviceType: String?,
    val deviceVendor: String?,
    val deviceModel: String?,
    /** Null for rows recorded before the method was tracked, or a method this app does not know. */
    val method: SignInMethod?,
    val timestamp: Instant,
) {
    val deviceLabel: String
        get() = DeviceIdentity.label(
            vendor = deviceVendor,
            model = deviceModel,
            osName = osName,
            osVersion = osVersion,
            browser = browserName,
        )

    val kind: DeviceKind
        get() = DeviceIdentity.kind(deviceType = deviceType, osName = osName)
}

/**
 * One page of the history and how many rows the server holds in all. [fetched] is how many rows
 * the server sent before the mapper dropped the unreadable ones: only a page the server sent empty
 * is the end of the history.
 */
data class LoginHistoryPage(
    val entries: List<LoginHistoryEntry>,
    val total: Int,
    val fetched: Int = entries.size,
)

enum class DeviceKind { PHONE, TABLET, COMPUTER }

/**
 * How a device is named, so one phone reads identically in the sessions list and in Riwayat Masuk:
 * vendor and model, else the operating system, else the browser. The precedence is iOS's
 * (`DeviceIdentity.swift`), except that the placeholder model Chrome reports is skipped here, so a
 * sign-in through Chrome on Android reads "Android" rather than "K".
 */
object DeviceIdentity {
    const val UNKNOWN_DEVICE = "Perangkat tidak dikenal"

    /**
     * The model Chrome's reduced user agent reports for every Android phone (`Linux; Android 10; K`),
     * so it names no device and is read as no model at all.
     */
    private const val REDUCED_UA_MODEL = "K"

    fun label(
        vendor: String?,
        model: String?,
        osName: String?,
        osVersion: String? = null,
        browser: String?,
    ): String = joined(listOf(vendor, model?.takeUnless { it.trim() == REDUCED_UA_MODEL }))
        ?: joined(listOf(osName, osVersion))
        ?: joined(listOf(browser))
        ?: UNKNOWN_DEVICE

    /**
     * The server reports a desktop by leaving [deviceType] out, so null means a computer, unless
     * the operating system says it is a phone: the native apps send an OS and no device type.
     */
    fun kind(deviceType: String?, osName: String?): DeviceKind {
        when (deviceType?.trim()?.lowercase()) {
            "mobile" -> return DeviceKind.PHONE
            "tablet" -> return DeviceKind.TABLET
        }
        val os = osName?.lowercase().orEmpty()
        return when {
            // Before the phone check: "iPadOS" does not contain "ios", and an iPad is no phone.
            os.contains("ipad") -> DeviceKind.TABLET
            os.contains("android") || os.contains("ios") -> DeviceKind.PHONE
            else -> DeviceKind.COMPUTER
        }
    }

    /** The non-blank parts, trimmed and joined, or null when none is left. */
    fun joined(parts: List<String?>, separator: String = " "): String? =
        parts.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
            .joinToString(separator)
            .takeIf { it.isNotEmpty() }
}
