package com.android.core.common.oauth.remote.dto

import com.google.gson.annotations.SerializedName

/** `GET <school>/api/auth/.well-known/openid-configuration`. Not the API envelope: the fields are at the top level. */
data class OpenIdConfigurationDto(

    @field:SerializedName("issuer")
    val issuer: String? = null,

    @field:SerializedName("authorization_endpoint")
    val authorizationEndpoint: String? = null,

    @field:SerializedName("token_endpoint")
    val tokenEndpoint: String? = null,

    @field:SerializedName("revocation_endpoint")
    val revocationEndpoint: String? = null
)
