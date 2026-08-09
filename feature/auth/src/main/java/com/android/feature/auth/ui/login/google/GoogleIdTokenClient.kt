package com.android.feature.auth.ui.login.google

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/** Outcome of a Credential Manager Google sign-in attempt. */
sealed interface GoogleIdResult {
    data class Success(val idToken: String) : GoogleIdResult
    data object Cancelled : GoogleIdResult
    data object NoAccount : GoogleIdResult
    data class Error(val message: String) : GoogleIdResult
}

/**
 * Obtains a Google ID token via Credential Manager (the modern replacement for the deprecated
 * GoogleSignIn API). [webClientId] is the WEB OAuth client ID passed as `serverClientId` so the
 * token's audience is trusted by the backend.
 *
 * UX: the first pass filters to already-authorized accounts with auto-select enabled (frictionless
 * returning-user sign-in / Credential Manager bottom sheet); if no such account exists it falls back
 * to a second pass listing every Google account on the device.
 *
 * This is stage 1 of three, and logs under the shared [TAG] every other stage uses (AND-101): the
 * sign-in is intermittently failing for reasons outside the known buckets, and `adb logcat -s
 * GoogleSignIn` on a `productionDebug` build has to say which stage broke before anyone can guess
 * at why. Never logs the ID token itself — it is a credential.
 */
class GoogleIdTokenClient(
    private val webClientId: String
) {

    suspend fun getIdToken(context: Context): GoogleIdResult {
        Log.d(TAG, "$STAGE requesting a Google ID token")

        // Pass 1: returning users (authorized accounts only), allow auto sign-in.
        val authorized = requestToken(
            context = context,
            filterByAuthorizedAccounts = true,
            autoSelect = true
        )
        if (authorized !is GoogleIdResult.NoAccount) return authorized.also { log(it) }

        // Pass 2: no previously-authorized account — show every Google account on the device.
        return requestToken(
            context = context,
            filterByAuthorizedAccounts = false,
            autoSelect = false
        ).also { log(it) }
    }

    /** One line per attempt naming the outcome, so a capture shows whether this stage completed. */
    private fun log(result: GoogleIdResult) = when (result) {
        is GoogleIdResult.Success -> Log.d(TAG, "$STAGE got an ID token, handing it to the exchange")
        is GoogleIdResult.Cancelled -> Log.d(TAG, "$STAGE dismissed by the user")
        is GoogleIdResult.NoAccount -> Log.w(TAG, "$STAGE no credential — falling back to the legacy client")
        is GoogleIdResult.Error -> Log.w(TAG, "$STAGE failed: ${result.message}")
    }

    private suspend fun requestToken(
        context: Context,
        filterByAuthorizedAccounts: Boolean,
        autoSelect: Boolean
    ): GoogleIdResult {
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(filterByAuthorizedAccounts)
            .setAutoSelectEnabled(autoSelect)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return try {
            val result = CredentialManager.create(context).getCredential(context, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleIdResult.Success(googleCredential.idToken)
            } else {
                GoogleIdResult.Error(UNEXPECTED_CREDENTIAL)
            }
        } catch (e: GetCredentialCancellationException) {
            GoogleIdResult.Cancelled
        } catch (e: NoCredentialException) {
            // Not only "device has no Google account" — also fires when Google can't mint an ID
            // token for this app (Android OAuth client for this package+SHA-1 not registered, device
            // without Google Play services, etc.). Log so the real cause is visible in logcat.
            Log.w(
                TAG,
                "$STAGE no Google credential (filterByAuthorizedAccounts=$filterByAuthorizedAccounts): ${e.message}",
                e
            )
            GoogleIdResult.NoAccount
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "$STAGE failed to parse the Google ID token", e)
            GoogleIdResult.Error(TOKEN_PARSE_ERROR)
        } catch (e: GetCredentialException) {
            Log.e(TAG, "$STAGE Credential Manager error: ${e.type}", e)
            GoogleIdResult.Error(SIGN_IN_FAILED)
        }
    }

    private companion object {
        // Shared with the exchange and session stages so one `logcat -s GoogleSignIn` follows the
        // whole flow.
        const val TAG = "GoogleSignIn"
        const val STAGE = "[1/3 credential-manager]"
        const val UNEXPECTED_CREDENTIAL = "Kredensial Google tidak dikenali"
        const val TOKEN_PARSE_ERROR = "Gagal membaca token Google"
        const val SIGN_IN_FAILED = "Gagal masuk dengan Google, coba lagi"
    }
}
