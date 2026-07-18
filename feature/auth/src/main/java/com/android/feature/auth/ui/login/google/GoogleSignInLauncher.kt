package com.android.feature.auth.ui.login.google

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Returns a click action that runs the Credential Manager Google sign-in and routes the outcome:
 * a Google ID token to [onIdToken], a user-facing message to [onError], and a silent no-op on
 * cancellation. The [GoogleIdTokenClient] is resolved from Koin; the Activity context comes from
 * [LocalContext] (Credential Manager needs it to show its UI).
 */
@Composable
fun rememberGoogleSignInAction(
    onIdToken: (String) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = koinInject<GoogleIdTokenClient>()

    return {
        scope.launch {
            when (val result = client.getIdToken(context)) {
                is GoogleIdResult.Success -> onIdToken(result.idToken)
                is GoogleIdResult.Cancelled -> Unit // user dismissed — no error
                is GoogleIdResult.NoAccount -> onError("Tidak ada akun Google di perangkat ini")
                is GoogleIdResult.Error -> onError(result.message)
            }
        }
    }
}
