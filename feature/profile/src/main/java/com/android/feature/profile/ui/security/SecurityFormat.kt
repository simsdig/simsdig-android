package com.android.feature.profile.ui.security

import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.DeviceIdentity
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.model.LoginHistoryEntry
import com.android.feature.profile.domain.model.Passkey
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The words the Keamanan Akun rows are made of. Plain functions with the clock and the zone as
 * parameters, so the wording is tested rather than eyeballed.
 */
object SecurityFormat {

    private val indonesian = Locale.forLanguageTag("id-ID")
    private val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", indonesian)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH.mm", indonesian)

    /**
     * Relative while that is still easy to compare, a date after a week. What a reader checks the
     * device list for is which device is stale, which an absolute date makes them work out.
     */
    fun relative(instant: Instant, now: Instant, zone: ZoneId = ZoneId.systemDefault()): String {
        val elapsed = Duration.between(instant, now)
        return when {
            elapsed.toMinutes() < 1 -> "baru saja"
            elapsed.toHours() < 1 -> "${elapsed.toMinutes()} menit lalu"
            elapsed.toDays() < 1 -> "${elapsed.toHours()} jam lalu"
            elapsed.toDays() < 2 -> "kemarin"
            elapsed.toDays() < 7 -> "${elapsed.toDays()} hari lalu"
            else -> dateFormatter.format(instant.atZone(zone))
        }
    }

    fun dateTime(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        dateTimeFormatter.format(instant.atZone(zone))

    /** The browser and the address, each dropped when the server did not record it. */
    fun sessionDetail(session: ActiveSession): String? =
        DeviceIdentity.joined(listOf(session.browserName, session.ip), separator = " • ")

    /** "Masuk 3 hari lalu • Aktif kemarin". The server refreshes "last active" at most once a day. */
    fun sessionActivity(session: ActiveSession, now: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        "Masuk ${relative(session.signedInAt, now, zone)} • Aktif ${relative(session.lastActiveAt, now, zone)}"

    fun passkeyActivity(passkey: Passkey, now: Instant, zone: ZoneId = ZoneId.systemDefault()): String {
        val added = "Ditambahkan ${relative(passkey.createdAt, now, zone)}"
        val used = passkey.lastUsedAt?.let { "dipakai ${relative(it, now, zone)}" } ?: "belum pernah dipakai"
        return "$added • $used"
    }

    /** "Terhubung · nama@gmail.com", or two addresses when one provider is linked twice. */
    fun linkStatus(links: List<LinkedAccount>): String {
        if (links.isEmpty()) return "Belum terhubung"
        val emails = links.mapNotNull { it.email }.distinct()
        return if (emails.isEmpty()) "Terhubung" else "Terhubung · ${emails.joinToString(", ")}"
    }

    /**
     * "Kata Sandi • Chrome • 10.3.0.1 • ID". The method is left out when the row predates it, the
     * browser when it is already the row's title.
     */
    fun historyDetail(entry: LoginHistoryEntry): String? {
        val browser = entry.browserName?.takeUnless { it.trim() == entry.deviceLabel }
        return DeviceIdentity.joined(listOf(entry.method?.label, browser, entry.ip, entry.country), separator = " • ")
    }
}
