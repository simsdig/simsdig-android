package com.android.feature.profile.ui.components

import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.UserProfile

/**
 * Single-line identity subtitle shown under the user's name — "NISN 1234 · Siswa", "NIP 5678 · Guru".
 *
 * Shared by the profile tab header and the edit-profile form so both read identically. Falls back to
 * the bare role when the identifying number is missing, and to the email for accounts with no
 * role-specific profile.
 *
 * Class/rombel is deliberately absent: [UserProfile.Student] carries no class field.
 */
internal fun identityLine(currentUser: CurrentUser): String =
    when (val profile = currentUser.profile) {
        is UserProfile.Student ->
            profile.nisn?.takeIf { it.isNotBlank() }?.let { "NISN $it · Siswa" } ?: "Siswa"

        is UserProfile.Teacher ->
            (profile.nip ?: profile.nuptk)?.takeIf { it.isNotBlank() }?.let { "NIP $it · Guru" }
                ?: "Guru"

        is UserProfile.Staff ->
            (profile.nip ?: profile.nuptk)?.takeIf { it.isNotBlank() }?.let { "NIP $it · Staf" }
                ?: "Tenaga Kependidikan"

        UserProfile.General -> currentUser.user.email
    }
