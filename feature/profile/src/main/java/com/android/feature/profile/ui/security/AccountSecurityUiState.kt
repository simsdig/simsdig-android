package com.android.feature.profile.ui.security

import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.LinkProvider
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.model.Passkey

data class AccountSecurityUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val sessions: List<ActiveSession> = emptyList(),
    val passkeys: List<Passkey>? = null,
    val linkedAccounts: List<LinkedAccount>? = null,
    val isWorking: Boolean = false,
    val dialog: SecurityDialog? = null,
) {
    val hasOtherSessions: Boolean
        get() = sessions.any { !it.current }

    val showPasskeys: Boolean
        get() = passkeys != null

    val showLinkedAccounts: Boolean
        get() = linkedAccounts != null

    val isLastPasskey: Boolean
        get() = passkeys?.size == 1

    fun linksFor(provider: LinkProvider): List<LinkedAccount> =
        linkedAccounts.orEmpty().filter { it.provider == provider }
}

sealed interface SecurityDialog {
    data class RevokeSession(val session: ActiveSession) : SecurityDialog
    data object RevokeOthers : SecurityDialog
    data class RenamePasskey(val passkey: Passkey, val name: String) : SecurityDialog {
        val trimmed: String
            get() = name.trim()

        val canSave: Boolean
            get() = trimmed.isNotEmpty() && trimmed.length <= MAX_PASSKEY_NAME

        companion object {
            const val MAX_PASSKEY_NAME = 50
        }
    }

    data class DeletePasskey(val passkey: Passkey) : SecurityDialog
}

enum class WebSecurityPage(val path: String) {
    SECURITY("profile/security"),
    CONNECTIONS("profile/connections"),
}

sealed interface AccountSecurityEffect {
    data class OpenWebPage(val url: String) : AccountSecurityEffect
    data object NavigateToLoginHistory : AccountSecurityEffect
    data object NavigateToLogin : AccountSecurityEffect
    data class ShowToast(val message: String, val isError: Boolean) : AccountSecurityEffect
}
