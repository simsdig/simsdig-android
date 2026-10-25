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

    /** Called on every resume: a passkey or link made in the Custom Tab shows only after a re-read. */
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
     * The newest load wins: a refresh cancels the one it replaces, so two in flight never write the
     * lists out of order.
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

    fun onRevokeSessionClick(session: ActiveSession) {
        _uiState.update { it.copy(dialog = SecurityDialog.RevokeSession(session)) }
    }

    fun onRevokeOthersClick() {
        _uiState.update { it.copy(dialog = SecurityDialog.RevokeOthers) }
    }

    /**
     * This phone's own session ends through the app's sign-out, which revokes the refresh token;
     * deleting the row too would end the grant twice.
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
     * Run past cancellation: leaving half-way would skip `clearSession()`, leaving the tokens gone and
     * the session still cached.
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

    fun onAddPasskeyClick() = openWebPage(WebSecurityPage.SECURITY)

    fun onRenamePasskeyClick(passkey: Passkey) {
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

    fun onLinkedAccountsClick() = openWebPage(WebSecurityPage.CONNECTIONS)

    fun onLoginHistoryClick() {
        _effect.trySend(AccountSecurityEffect.NavigateToLoginHistory)
    }

    fun dismissDialog() {
        _uiState.update { it.copy(dialog = null) }
    }

    /**
     * The web page carries no app session (the OAuth token means nothing to the browser), so the user
     * signs in there first (KB SG-A-6).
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
     * A read still in flight is dropped first: landing after the change would put a signed-out device
     * or deleted passkey back.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> perform(action: Flow<Resource<T>>, onSuccess: (T) -> Unit) {
        if (_uiState.value.isWorking) return
        loadJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, isRefreshing = false) }
            when (val result = action.settled()) {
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
