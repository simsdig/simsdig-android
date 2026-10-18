package com.android.feature.profile.ui.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SignOutUseCase
import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.model.Passkey
import com.android.feature.profile.domain.usecase.DeletePasskeyUseCase
import com.android.feature.profile.domain.usecase.GetActiveSessionsUseCase
import com.android.feature.profile.domain.usecase.GetLinkedAccountsUseCase
import com.android.feature.profile.domain.usecase.GetPasskeysUseCase
import com.android.feature.profile.domain.usecase.RenamePasskeyUseCase
import com.android.feature.profile.domain.usecase.RevokeOtherSessionsUseCase
import com.android.feature.profile.domain.usecase.RevokeSessionUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Keamanan Akun (KB SG-A-6, SG-13): the devices the account is signed in on, its passkeys and its
 * Google and Apple links, plus the actions that change them. Adding a passkey and linking a
 * provider open the web page in a Custom Tab, because both run in the browser there.
 *
 * Two error channels, the same split iOS makes: [AccountSecurityUiState.error] is what stopped the
 * screen from loading and replaces the lists, a toast is one action or re-read that failed over
 * lists that are still good.
 */
class AccountSecurityViewModel(
    private val getActiveSessions: GetActiveSessionsUseCase,
    private val revokeSession: RevokeSessionUseCase,
    private val revokeOtherSessions: RevokeOtherSessionsUseCase,
    private val getPasskeys: GetPasskeysUseCase,
    private val renamePasskey: RenamePasskeyUseCase,
    private val deletePasskey: DeletePasskeyUseCase,
    private val getLinkedAccounts: GetLinkedAccountsUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val sessionRepository: SessionRepository,
    private val schoolBaseUrl: () -> String? = SchoolProvider::getCurrentBaseUrl,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountSecurityUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AccountSecurityEffect>()
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null
    private var hasLoaded = false

    /**
     * Called on every resume, which covers the first open and the return from the Custom Tab: the
     * passkey or link made in the browser is only in these lists after a re-read.
     */
    fun onResume() = load()

    fun onRefresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        load()
    }

    fun onRetry() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        load()
    }

    /**
     * The three reads run side by side and the newest load wins: a refresh cancels the one it
     * replaces, so two in flight never write the lists in the wrong order.
     */
    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val sessions = async { getActiveSessions().settled() }
            val passkeys = async { getPasskeys().settled() }
            val accounts = async { getLinkedAccounts().settled() }
            applySessions(sessions.await())
            applyPasskeys(passkeys.await())
            applyLinkedAccounts(accounts.await())
            _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
        }
    }

    /** The session list is the screen's spine: its failure, and only its failure, blanks the screen. */
    private fun applySessions(result: Resource<List<ActiveSession>>) {
        when (result) {
            is Resource.Success -> {
                hasLoaded = true
                _uiState.update { it.copy(sessions = result.data.orEmpty(), error = null) }
            }

            is Resource.Error -> {
                val message = result.message ?: LOAD_ERROR
                if (hasLoaded) toast(message) else _uiState.update { it.copy(error = message) }
            }

            else -> Unit
        }
    }

    /** A failed re-read keeps the list already on screen; null from the server hides the section. */
    private fun applyPasskeys(result: Resource<List<Passkey>?>) {
        when (result) {
            is Resource.Success -> _uiState.update { it.copy(passkeys = result.data) }
            is Resource.Error -> if (hasLoaded && _uiState.value.passkeys != null) toast(result.message ?: LOAD_ERROR)
            else -> Unit
        }
    }

    private fun applyLinkedAccounts(result: Resource<List<LinkedAccount>?>) {
        when (result) {
            is Resource.Success -> _uiState.update { it.copy(linkedAccounts = result.data) }
            is Resource.Error -> if (hasLoaded && _uiState.value.linkedAccounts != null) toast(result.message ?: LOAD_ERROR)
            else -> Unit
        }
    }

    // ---- Perangkat ----

    fun onRevokeSessionClick(session: ActiveSession) {
        _uiState.update { it.copy(dialog = SecurityDialog.RevokeSession(session)) }
    }

    fun onRevokeOthersClick() {
        _uiState.update { it.copy(dialog = SecurityDialog.RevokeOthers) }
    }

    /**
     * Ending the session this phone holds is a sign-out, so it takes the app's own sign-out path,
     * which hands the refresh token back to `oauth2/revoke`. Deleting the row as well would end the
     * same grant twice.
     */
    fun onConfirmRevokeSession() {
        val session = (_uiState.value.dialog as? SecurityDialog.RevokeSession)?.session ?: return
        dismissDialog()
        if (session.current) {
            signOut()
            return
        }
        perform(revokeSession(session.id)) {
            _uiState.update { state -> state.copy(sessions = state.sessions.filterNot { it.id == session.id }) }
            toast(SESSION_REVOKED, isError = false)
        }
    }

    fun onConfirmRevokeOthers() {
        if (_uiState.value.dialog != SecurityDialog.RevokeOthers) return
        dismissDialog()
        perform(revokeOtherSessions()) {
            _uiState.update { state -> state.copy(sessions = state.sessions.filter { it.current }) }
            toast(OTHERS_REVOKED, isError = false)
        }
    }

    /**
     * The same three steps as Profil's Keluar (`ProfileViewModel.performLogout`). Run past
     * cancellation: leaving the screen half-way would otherwise skip `clearSession()`, and the app
     * would be left with the tokens gone and the session still cached.
     */
    private fun signOut() {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true) }
            withContext(NonCancellable) {
                try {
                    signOutUseCase()
                } finally {
                    sessionRepository.clearSession()
                    SchoolProvider.setCurrentBaseUrl(null)
                }
            }
            _uiState.update { it.copy(isWorking = false) }
            _effect.trySend(AccountSecurityEffect.NavigateToLogin)
        }
    }

    // ---- Passkey ----

    fun onAddPasskeyClick() = openWebPage(WebSecurityPage.SECURITY)

    fun onRenamePasskeyClick(passkey: Passkey) {
        // Seeded with the stored name, not the display name: an unnamed passkey opens on an
        // empty field rather than on the words the list stands in for it.
        _uiState.update { it.copy(dialog = SecurityDialog.RenamePasskey(passkey, passkey.name.orEmpty())) }
    }

    fun onRenameValueChange(value: String) {
        _uiState.update { state ->
            val dialog = state.dialog as? SecurityDialog.RenamePasskey ?: return@update state
            state.copy(dialog = dialog.copy(name = value))
        }
    }

    fun onConfirmRename() {
        val dialog = _uiState.value.dialog as? SecurityDialog.RenamePasskey ?: return
        if (!dialog.canSave) return
        dismissDialog()
        perform(renamePasskey(dialog.passkey.id, dialog.trimmed)) { renamed ->
            // The server's own row when it sent one, else the name as sent: the save went through.
            val shown = renamed ?: dialog.passkey.copy(name = dialog.trimmed)
            _uiState.update { state ->
                state.copy(passkeys = state.passkeys?.map { if (it.id == shown.id) shown else it })
            }
        }
    }

    fun onDeletePasskeyClick(passkey: Passkey) {
        _uiState.update { it.copy(dialog = SecurityDialog.DeletePasskey(passkey)) }
    }

    fun onConfirmDeletePasskey() {
        val passkey = (_uiState.value.dialog as? SecurityDialog.DeletePasskey)?.passkey ?: return
        dismissDialog()
        perform(deletePasskey(passkey.id)) {
            _uiState.update { state -> state.copy(passkeys = state.passkeys?.filterNot { it.id == passkey.id }) }
            toast(PASSKEY_DELETED, isError = false)
        }
    }

    // ---- Akun Terhubung, Riwayat Masuk ----

    fun onLinkedAccountsClick() = openWebPage(WebSecurityPage.CONNECTIONS)

    fun onLoginHistoryClick() {
        _effect.trySend(AccountSecurityEffect.NavigateToLoginHistory)
    }

    fun dismissDialog() {
        _uiState.update { it.copy(dialog = null) }
    }

    /**
     * The school's own web page. It carries no app session (the OAuth token means nothing to the
     * browser), so the user signs in there first (KB SG-A-6, rule 12).
     */
    private fun openWebPage(page: WebSecurityPage) {
        val base = schoolBaseUrl()?.trim()?.trimEnd('/')
        if (base.isNullOrEmpty()) {
            toast(NO_SCHOOL)
            return
        }
        _effect.trySend(AccountSecurityEffect.OpenWebPage("$base/${page.path}"))
    }

    /**
     * Runs one action, refusing a second while it is in flight; its failure is a toast.
     *
     * A read still in flight is dropped first: it was asked before this change, and landing after
     * it would put a signed-out device or a deleted passkey back on screen.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> perform(action: Flow<Resource<T>>, onSuccess: (T) -> Unit) {
        if (_uiState.value.isWorking) return
        loadJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, isRefreshing = false) }
            when (val result = action.settled()) {
                // A successful write may carry no data (a rename the server stored without echoing
                // the row), so the callback is typed to take that null.
                is Resource.Success -> onSuccess(result.data as T)
                is Resource.Error -> toast(result.message ?: ACTION_ERROR)
                else -> Unit
            }
            _uiState.update { it.copy(isWorking = false) }
        }
    }

    private fun toast(message: String, isError: Boolean = true) {
        _effect.trySend(AccountSecurityEffect.ShowToast(message, isError))
    }

    /** The answer a repository flow settles on, past its `Loading`. */
    private suspend fun <T> Flow<Resource<T>>.settled(): Resource<T> = first { it !is Resource.Loading }

    private companion object {
        const val LOAD_ERROR = "Gagal memuat keamanan akun"
        const val ACTION_ERROR = "Gagal menyimpan perubahan"
        const val NO_SCHOOL = "Server sekolah belum dipilih"
        const val SESSION_REVOKED = "Perangkat sudah dikeluarkan"
        const val OTHERS_REVOKED = "Semua perangkat lain sudah dikeluarkan"
        const val PASSKEY_DELETED = "Passkey sudah dihapus"
    }
}
