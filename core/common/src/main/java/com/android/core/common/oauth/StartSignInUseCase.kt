package com.android.core.common.oauth

import com.android.core.common.Resource

/** The pair is stored before the URL is returned: the callback can arrive at once, even in a restarted process. */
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
