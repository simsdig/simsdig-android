package com.android.feature.directory.domain.model

import com.android.core.common.user.model.UserProfile

/**
 * A person's full record, assembled from up to two endpoints:
 *
 * - the **role-scoped** detail (`GET /api/students|teachers|staff/{id}`), gated on the same
 *   permission that opened the list, so it is always reachable — it carries the profile, the
 *   rombel for a student, and a thin `user`;
 * - **`GET /api/users/{userId}`**, gated on `manage:user`, which adds the full account record and
 *   the roles the person holds.
 *
 * Core's seeder grants the Operator role everything *except* `manage:user`, so the second call is
 * genuinely optional: when it is not permitted (or fails) the screen still renders, minus the
 * account extras and the roles section — [rolesAvailable] says which case the reader is looking at.
 */
data class DirectoryUserDetail(
    val kind: DirectoryKind,
    val profileId: String,
    val account: DirectoryAccount,
    /**
     * `null` means the account has no role profile attached at all. There is no `type` column —
     * Core derives it from which profile row exists — so this is a real, reachable state.
     */
    val type: DirectoryKind?,
    val profile: UserProfile,
    /** Siswa only, and only from the role-scoped endpoint. */
    val schoolClass: DirectoryClass?,
    val roles: List<DirectoryRole>,
    /** False when the account/roles call was not made or did not succeed. */
    val rolesAvailable: Boolean,
)

data class DirectoryAccount(
    val id: String,
    val name: String,
    val nickname: String?,
    val email: String?,
    val secondaryEmail: String?,
    val image: String?,
    val emailVerified: Boolean?,
    val active: Boolean,
    val mustChangePassword: Boolean?,
    val createdAt: String?,
    val updatedAt: String?,
)

data class DirectoryClass(
    val id: String,
    val name: String,
    val grade: Int?,
    val academicYear: String?,
)

/**
 * A role the person holds. Read-only here: membership is written on the role resource
 * (`POST /api/roles/{roleId}/members`) under `manage:role`, which stays on the web.
 *
 * [color] is a web CSS colour name/hex and [icon] a web icon id ("tabler-user"); neither maps onto
 * an Android resource, so the chip renders the colour when it parses and ignores the icon.
 */
data class DirectoryRole(
    val id: String,
    val name: String,
    val color: String?,
    val icon: String?,
)
