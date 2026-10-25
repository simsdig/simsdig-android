package com.android.core.common.oauth

import android.util.Log
import com.android.core.common.Resource

sealed interface SignInOutcome {

    data class SignedIn(val baseUrl: String) : SignInOutcome

    data class Refused(val message: String) : SignInOutcome

    data object Ignored : SignInOutcome

    data class Failed(val message: String) : SignInOutcome
}

/** Turns the browser callback into a stored session (SG-4). Nothing here trusts the link: `state` is matched before the code is believed. */
class CompleteSignInUseCase(
    private val session: OAuthSessionManager,
    private val pendingAuthorizations: PendingAuthorizationStore,
    private val now: () -> Long = System::currentTimeMillis,
) {

    suspend operator fun invoke(callbackUrl: String): SignInOutcome {
        val pending = pendingAuthorizations.load(now()) ?: return SignInOutcome.Ignored

        return when (val result = OAuthAuthorization.parseCallback(callbackUrl, pending.state)) {
            is CallbackResult.Code -> exchange(pending, result.code)

            is CallbackResult.Denied -> {
                Log.w(TAG, "the school refused the sign-in: ${result.error} ${result.description.orEmpty()}")
                pendingAuthorizations.clear()
                SignInOutcome.Refused(refusalMessage(result.error))
            }

            // A forged or stale callback must not cancel the sign-in in progress, so what is pending stays pending.
            CallbackResult.Mismatch -> {
                Log.w(TAG, "a callback arrived carrying somebody else's state, ignoring it")
                SignInOutcome.Ignored
            }

            CallbackResult.NotACallback -> SignInOutcome.Ignored
        }
    }

    private suspend fun exchange(pending: PendingAuthorization, code: String): SignInOutcome {
        pendingAuthorizations.clear()

        return when (val result = session.signIn(pending.baseUrl, code, pending.codeVerifier)) {
            is Resource.Success -> SignInOutcome.SignedIn(pending.baseUrl)
            else -> SignInOutcome.Failed(result.message ?: SIGN_IN_FAILED)
        }
    }

    private fun refusalMessage(error: String): String = when (error) {
        "access_denied" -> CANCELLED
        else -> REFUSED
    }

    private companion object {
        const val TAG = "CompleteSignIn"
        const val CANCELLED = "Proses masuk dibatalkan"
        const val REFUSED = "Sekolah menolak permintaan masuk ini"
        const val SIGN_IN_FAILED = "Gagal menyelesaikan proses masuk"
    }
}
