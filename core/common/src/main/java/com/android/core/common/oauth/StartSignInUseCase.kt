package com.android.core.common.oauth

import com.android.core.common.Resource

/**
 * Prepares one sign-in: reads the school's endpoints, mints a PKCE pair and a `state`, remembers
 * both, and answers with the URL to open in the browser (SG-4).
 *
 * The pair is written down before the caller is given the URL, deliberately. The browser can hand
 * the callback back at any moment after that — including to a process Android restarted in the
 * meantime — and a code that arrives before its verifier was stored could not be exchanged at all.
 */
class StartSignInUseCase(
    private val repository: OAuthRepository,
    private val pendingAuthorizations: PendingAuthorizationStore,
    private val now: () -> Long = System::currentTimeMillis,
) {

    suspend operator fun invoke(baseUrl: String): Resource<String> {
        val resolved = repository.endpoints(baseUrl)
        val endpoints = resolved.data
            ?: return Resource.Error(resolved.message ?: UNAVAILABLE)

        val pkce = PkceChallenge.generate()
        val state = PkceChallenge.randomState()

        val url = OAuthAuthorization.authorizeUrl(
            authorizationEndpoint = endpoints.authorizationEndpoint,
            pkce = pkce,
            state = state,
        ) ?: return Resource.Error(UNAVAILABLE)

        pendingAuthorizations.save(
            PendingAuthorization(
                state = state,
                codeVerifier = pkce.verifier,
                baseUrl = baseUrl,
                startedAtMillis = now(),
            )
        )

        return Resource.Success(url)
    }

    private companion object {
        const val UNAVAILABLE = "Sekolah ini belum bisa menerima proses masuk dari aplikasi"
    }
}
