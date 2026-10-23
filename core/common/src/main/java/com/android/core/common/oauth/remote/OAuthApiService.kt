package com.android.core.common.oauth.remote

import com.android.core.common.oauth.remote.dto.OpenIdConfigurationDto
import com.android.core.common.oauth.remote.dto.TokenResponseDto
import retrofit2.Response
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * Every call takes a full [Url] from the discovery document, so nothing is rewritten to whichever school is selected.
 * Bound to `named("oauthRetrofit")`: no session, since these calls create it.
 */
interface OAuthApiService {

    @GET
    suspend fun discover(@Url url: String): Response<OpenIdConfigurationDto>

    /** Form encoding is required: the provider plugin accepts only `application/x-www-form-urlencoded`, whatever the OpenAPI text says. */
    @FormUrlEncoded
    @POST
    suspend fun token(
        @Url url: String,
        @FieldMap fields: Map<String, String>
    ): Response<TokenResponseDto>

    @FormUrlEncoded
    @POST
    suspend fun revoke(
        @Url url: String,
        @FieldMap fields: Map<String, String>
    ): Response<Unit>
}
