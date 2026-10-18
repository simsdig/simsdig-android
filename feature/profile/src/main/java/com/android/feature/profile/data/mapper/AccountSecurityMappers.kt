package com.android.feature.profile.data.mapper

import com.android.feature.profile.data.remote.dto.ActiveSessionDto
import com.android.feature.profile.data.remote.dto.LinkedAccountDto
import com.android.feature.profile.data.remote.dto.LoginHistoryEntryDto
import com.android.feature.profile.data.remote.dto.PasskeyDto
import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.LinkProvider
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.model.LoginHistoryEntry
import com.android.feature.profile.domain.model.Passkey
import com.android.feature.profile.domain.model.SignInMethod
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

/**
 * DTO to domain for Keamanan Akun. A row without its id or its timestamps is dropped rather than
 * shown half-filled: the id is the only handle the actions take, and a row the user cannot act on
 * or date is noise.
 */
internal object AccountSecurityMappers {

    fun List<ActiveSessionDto?>?.toSessions(): List<ActiveSession> = orEmpty().mapNotNull { it?.toDomainOrNull() }

    fun ActiveSessionDto.toDomainOrNull(): ActiveSession? {
        val id = id?.takeIf { it.isNotBlank() } ?: return null
        val signedInAt = createdAt.toInstantOrNull() ?: return null
        return ActiveSession(
            id = id,
            current = current == true,
            ip = ip.blankToNull(),
            browserName = browserName.blankToNull(),
            osName = osName.blankToNull(),
            deviceType = deviceType.blankToNull(),
            deviceVendor = deviceVendor.blankToNull(),
            deviceModel = deviceModel.blankToNull(),
            signedInAt = signedInAt,
            lastActiveAt = updatedAt.toInstantOrNull() ?: signedInAt,
        )
    }

    fun List<PasskeyDto?>?.toPasskeys(): List<Passkey> = orEmpty().mapNotNull { it?.toDomainOrNull() }

    fun PasskeyDto.toDomainOrNull(): Passkey? {
        val id = id?.takeIf { it.isNotBlank() } ?: return null
        return Passkey(
            id = id,
            name = name.blankToNull(),
            provider = provider.blankToNull(),
            createdAt = createdAt.toInstantOrNull() ?: return null,
            lastUsedAt = lastUsedAt.toInstantOrNull(),
        )
    }

    /** A provider this app does not know (neither Google nor Apple) is left out. */
    fun List<LinkedAccountDto?>?.toLinkedAccounts(): List<LinkedAccount> = orEmpty().mapNotNull { dto ->
        val provider = when (dto?.provider?.trim()?.lowercase()) {
            "google" -> LinkProvider.GOOGLE
            "apple" -> LinkProvider.APPLE
            else -> return@mapNotNull null
        }
        LinkedAccount(
            provider = provider,
            email = dto.email.blankToNull(),
            linkedAt = dto.linkedAt.toInstantOrNull() ?: Instant.EPOCH,
        )
    }

    fun List<LoginHistoryEntryDto?>?.toHistory(): List<LoginHistoryEntry> = orEmpty().mapNotNull { it?.toDomainOrNull() }

    fun LoginHistoryEntryDto.toDomainOrNull(): LoginHistoryEntry? {
        val id = id?.takeIf { it.isNotBlank() } ?: return null
        return LoginHistoryEntry(
            id = id,
            ip = ip.blankToNull(),
            country = country.blankToNull(),
            browserName = browserName.blankToNull(),
            osName = osName.blankToNull(),
            osVersion = osVersion.blankToNull(),
            deviceType = deviceType.blankToNull(),
            deviceVendor = deviceVendor.blankToNull(),
            deviceModel = deviceModel.blankToNull(),
            method = method.toSignInMethod(),
            timestamp = timestamp.toInstantOrNull() ?: return null,
        )
    }

    /**
     * `password` covers both credential paths. Rows written before SG-5 said `email` and were
     * relabelled by migration, but an older server may still write it during a deploy.
     */
    fun String?.toSignInMethod(): SignInMethod? = when (this?.trim()?.lowercase()) {
        "password", "email", "credential" -> SignInMethod.PASSWORD
        "passkey" -> SignInMethod.PASSKEY
        "google" -> SignInMethod.GOOGLE
        "apple" -> SignInMethod.APPLE
        else -> null
    }

    private fun String?.blankToNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Core writes `…Z`, but an offset is valid ISO-8601 too, and `Instant.parse` on the Android 8
     * to 11 runtime refuses one, so the offset form is tried second.
     */
    private fun String?.toInstantOrNull(): Instant? = this?.let {
        try {
            Instant.parse(it)
        } catch (e: DateTimeParseException) {
            try {
                OffsetDateTime.parse(it).toInstant()
            } catch (e: DateTimeParseException) {
                null
            }
        }
    }
}
