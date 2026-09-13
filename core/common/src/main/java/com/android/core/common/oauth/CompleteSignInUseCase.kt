package com.android.core.common.oauth

import android.util.Log
import com.android.core.common.Resource

/** What a link arriving on the callback host turned out to be. */
sealed interface SignInOutcome {

    /** Tokens are stored. [baseUrl] is the school they belong to, which the caller has to record. */
    data class SignedIn(val baseUrl: String) : SignInOutcome

    /** The user backed out, or the school refused. Nothing is stored and nothing is retried. */
    data class Refused(val message: String) : SignInOutcome

    /**
     * Not this app's business: an ordinary deep link, a `state` that does not match, or a callback
     * arriving with no sign-in in flight. Silently ignored — showing an error would let anyone who
     * can send the device to an https link put a message on the sign-in screen.
     */
    data object Ignored : SignInOutcome

    /** The callback was ours and the exchange failed. Worth telling the user about. */
    data class Failed(val message: String) : SignInOutcome
}

/**
 * Turns the link the browser came back with into a stored session (SG-4).
 *
 * Nothing here trusts the link. Any app and any web page can send this device to the callback URL,
 * so it is matched against the `state` this device generated before a code is believed, and the
 * code is worthless to anyone who does not also hold the verifier this device kept.
 */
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

            // A forged or stale callback must not cancel the sign-in the user is in the middle of,
            // so what is pending stays pending and the real callback is still accepted.
            CallbackResult.Mismatch -> {
                Log.w(TAG, "a callback arrived carrying somebody else's state, ignoring it")
                SignInOutcome.Ignored
            }

            CallbackResult.NotACallback -> SignInOutcome.Ignored
        }
    }

    /**
     * The code is spent exactly once: what is pending is cleared before the exchange, not after.
     * The server refuses a reused code and deletes the tokens it already issued for it, so a second
     * attempt with the same code would not recover a failed sign-in — it would destroy a successful
     * one.
     */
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
