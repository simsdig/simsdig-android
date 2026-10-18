package com.android.feature.profile.ui.security

import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.LinkProvider
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.model.Passkey

data class AccountSecurityUiState(
    /** True only until the first load lands; a refresh keeps the rows under [isRefreshing]. */
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /** What stopped the screen from loading at all. Shown in place of the lists. */
    val error: String? = null,
    val sessions: List<ActiveSession> = emptyList(),
    /** Null while the school's server has no passkey route, or before the list was ever read. */
    val passkeys: List<Passkey>? = null,
    /** Null while the school's server has no linked-accounts route, or before it was ever read. */
    val linkedAccounts: List<LinkedAccount>? = null,
    /** An action in flight: the buttons wait for it rather than queueing a second one. */
    val isWorking: Boolean = false,
    val dialog: SecurityDialog? = null,
) {
    /** Whether "keluar dari semua perangkat lain" is offered at all. */
    val hasOtherSessions: Boolean
        get() = sessions.any { !it.current }

    val showPasskeys: Boolean
        get() = passkeys != null

    val showLinkedAccounts: Boolean
        get() = linkedAccounts != null

    /** Deleting the last passkey takes a whole sign-in method away, so it says what is left. */
    val isLastPasskey: Boolean
        get() = passkeys?.size == 1

    fun linksFor(provider: LinkProvider): List<LinkedAccount> =
        linkedAccounts.orEmpty().filter { it.provider == provider }
}

/** The one confirmation or form on screen. */
sealed interface SecurityDialog {
    data class RevokeSession(val session: ActiveSession) : SecurityDialog
    data object RevokeOthers : SecurityDialog
    data class RenamePasskey(val passkey: Passkey, val name: String) : SecurityDialog {
        val trimmed: String
            get() = name.trim()

        /** The server's own bound, so the button refuses exactly what the server would. */
        val canSave: Boolean
            get() = trimmed.isNotEmpty() && trimmed.length <= MAX_PASSKEY_NAME

        companion object {
            const val MAX_PASSKEY_NAME = 50
        }
    }

    data class DeletePasskey(val passkey: Passkey) : SecurityDialog
}

/** Which web page a Custom Tab opens: a passkey is added on Keamanan, a link made on Koneksi. */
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
