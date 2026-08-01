package com.android.feature.directory.data.mapper

import com.android.core.common.user.mapper.CurrentUserMapper
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.remote.dto.response.Profile
import com.android.core.common.user.remote.dto.response.ProfileStaff
import com.android.core.common.user.remote.dto.response.ProfileStudent
import com.android.core.common.user.remote.dto.response.ProfileTeacher
import com.android.feature.directory.data.remote.dto.DirectoryAccountDto
import com.android.feature.directory.data.remote.dto.DirectoryClassDetailDto
import com.android.feature.directory.data.remote.dto.DirectoryRoleDto
import com.android.feature.directory.domain.model.DirectoryAccount
import com.android.feature.directory.domain.model.DirectoryClass
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryRole
import com.google.gson.Gson
import com.google.gson.JsonObject

fun DirectoryAccountDto?.toDomain(fallbackId: String): DirectoryAccount = DirectoryAccount(
    id = this?.id?.takeIf { it.isNotBlank() } ?: fallbackId,
    name = this?.name.orEmpty(),
    nickname = this?.nickname?.takeIf { it.isNotBlank() },
    email = this?.email?.takeIf { it.isNotBlank() },
    secondaryEmail = this?.secondaryEmail?.takeIf { it.isNotBlank() },
    image = this?.image?.takeIf { it.isNotBlank() },
    emailVerified = this?.emailVerified,
    // Absent means "not told", and a screen that shouts "nonaktif" at an account it simply
    // wasn't told about would be worse than useless — so default to active.
    active = this?.active ?: true,
    mustChangePassword = this?.mustChangePassword,
    createdAt = this?.createdAt,
    updatedAt = this?.updatedAt,
)

fun DirectoryRoleDto.toDomain(): DirectoryRole? {
    val id = id?.takeIf { it.isNotBlank() } ?: return null
    return DirectoryRole(
        id = id,
        name = name.orEmpty().ifBlank { "Tanpa nama" },
        color = color?.takeIf { it.isNotBlank() },
        icon = icon?.takeIf { it.isNotBlank() },
    )
}

fun DirectoryClassDetailDto?.toDomain(): DirectoryClass? {
    val id = this?.id?.takeIf { it.isNotBlank() } ?: return null
    return DirectoryClass(
        id = id,
        name = name.orEmpty().ifBlank { "-" },
        grade = grade,
        academicYear = academicYear?.takeIf { it.isNotBlank() },
    )
}

fun directoryKindOf(type: String?): DirectoryKind? = when (type?.uppercase()) {
    "STUDENT" -> DirectoryKind.STUDENT
    "TEACHER" -> DirectoryKind.TEACHER
    "STAFF" -> DirectoryKind.STAFF
    else -> null
}

/**
 * Turns the raw `profile` object into the shared [UserProfile] model, reusing `:core:common`'s
 * mapper rather than restating 200 lines of field copying. [kind] decides which DTO the JSON is
 * read as — it is the caller's `type`, or the directory the record was opened from when the
 * endpoint does not report one.
 *
 * A malformed profile degrades to [UserProfile.General] rather than failing the screen: the
 * account section above it is still worth showing.
 */
fun Gson.toUserProfile(kind: DirectoryKind?, json: JsonObject?): UserProfile {
    if (json == null || kind == null) return UserProfile.General
    return runCatching {
        val profile = when (kind) {
            DirectoryKind.STUDENT -> Profile.Student(fromJson(json, ProfileStudent::class.java))
            DirectoryKind.TEACHER -> Profile.Teacher(fromJson(json, ProfileTeacher::class.java))
            DirectoryKind.STAFF -> Profile.Staff(fromJson(json, ProfileStaff::class.java))
        }
        CurrentUserMapper.toDomainProfile(profile)
    }.getOrDefault(UserProfile.General)
}
