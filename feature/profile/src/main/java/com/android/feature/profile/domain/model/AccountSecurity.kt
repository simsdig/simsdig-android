package com.android.feature.profile.domain.model

import java.time.Instant

data class ActiveSession(
    val id: String,
    val current: Boolean,
    val ip: String?,
    val browserName: String?,
    val osName: String?,
    val deviceType: String?,
    val deviceVendor: String?,
    val deviceModel: String?,
    val signedInAt: Instant,
    val lastActiveAt: Instant,
) {
    val deviceLabel: String
        get() = DeviceIdentity.label(vendor = deviceVendor, model = deviceModel, osName = osName, browser = browserName)

    val kind: DeviceKind
        get() = DeviceIdentity.kind(deviceType = deviceType, osName = osName)
}

data class Passkey(
    val id: String,
    val name: String?,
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
 * [fetched] counts rows the server sent before the mapper dropped unreadable ones: only a page sent
 * empty is the end.
 */
data class LoginHistoryPage(
    val entries: List<LoginHistoryEntry>,
    val total: Int,
    val fetched: Int = entries.size,
)

enum class DeviceKind { PHONE, TABLET, COMPUTER }

object DeviceIdentity {
    const val UNKNOWN_DEVICE = "Perangkat tidak dikenal"

    /**
     * Chrome's reduced user agent reports this placeholder model (`Linux; Android 10; K`) for every
     * Android phone, so it names no device.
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
     * A null [deviceType] means a computer, unless the OS says phone: the native apps send an OS and
     * no device type.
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

    fun joined(parts: List<String?>, separator: String = " "): String? =
        parts.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
            .joinToString(separator)
            .takeIf { it.isNotEmpty() }
}
