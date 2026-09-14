package com.android.core.common.oauth.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * The school's discovery document, `GET <school>/api/auth/.well-known/openid-configuration`.
 *
 * Only the four values the app acts on are read. Everything else the document carries — the
 * supported scopes, the grant types, the signing algorithms — describes what this client already
 * knows it is doing, and reading it would only invite the app to change behaviour on a server's say
 * so.
 *
 * The document is served at the issuer path rather than at the domain root, because the
 * authorization server is mounted under `/api/auth`. It is not the API envelope: no `success`, no
 * `result` — these fields are at the top level.
 */
data class OpenIdConfigurationDto(

    @field:SerializedName("issuer")
    val issuer: String? = null,

    @field:SerializedName("authorization_endpoint")
    val authorizationEndpoint: String? = null,

    @field:SerializedName("token_endpoint")
    val tokenEndpoint: String? = null,

    /**
     * Where a sign-out hands the refresh token back. Optional in the type only because a document
     * without it is a server this build cannot revoke against; the app then clears its own copy and
     * says nothing, rather than refusing to sign the user out.
     */
    @field:SerializedName("revocation_endpoint")
    val revocationEndpoint: String? = null
)
