package com.android.feature.profile.ui.components

import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.UserProfile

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
