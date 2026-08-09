package com.android.feature.auth.ui.login.google

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException

/**
 * Legacy Google Sign-In (play-services-auth), used only as a fallback when [GoogleIdTokenClient]
 * (Credential Manager) reports [GoogleIdResult.NoAccount]. Some OEM builds — e.g. Xiaomi HyperOS —
 * never register Google as an OS-level Credential Manager provider even though the device has
 * Google accounts and current Play Services, so Credential Manager fails with `NoCredentialException`
 * regardless. This client talks to Play Services directly (the pre-Credential-Manager API), bypassing
 * the OS Credential Manager service entirely, so it isn't affected by that OEM gap.
 */
class GoogleLegacySignInClient(
    private val webClientId: String
) {
    /** Intent to launch via `ActivityResultContracts.StartActivityForResult()`. */
    fun buildSignInIntent(context: Context): Intent {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(context, options).signInIntent
    }

    /** Call with the `data` Intent from the launched sign-in intent's ActivityResult. */
    fun handleSignInResult(data: Intent?): GoogleIdResult {
        return try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(data)
                .getResult(ApiException::class.java)
            val idToken = account?.idToken
            if (idToken.isNullOrBlank()) {
                Log.w(TAG, "$STAGE Play Services returned an account with no ID token")
                GoogleIdResult.Error(EMPTY_TOKEN)
            } else {
                Log.d(TAG, "$STAGE got an ID token, handing it to the exchange")
                GoogleIdResult.Success(idToken)
            }
        } catch (e: ApiException) {
            if (e.statusCode == GoogleSignInStatusCodes.SIGN_IN_CANCELLED) {
                Log.d(TAG, "$STAGE dismissed by the user")
                GoogleIdResult.Cancelled
            } else {
                Log.w(TAG, "$STAGE failed: ${e.statusCode}", e)
                GoogleIdResult.Error("$SIGN_IN_FAILED (${e.statusCode})")
            }
        }
    }

    private companion object {
        // Same tag and stage as GoogleIdTokenClient — this is the same stage, reached by the other
        // route, and a capture should read as one flow (AND-101).
        const val TAG = "GoogleSignIn"
        const val STAGE = "[1/3 legacy-play-services]"
        const val EMPTY_TOKEN = "Token Google kosong"
        const val SIGN_IN_FAILED = "Gagal masuk dengan Google"
    }
}
