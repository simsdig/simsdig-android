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
 * The school's OAuth2 endpoints (SG-4).
 *
 * Every call takes a full [Url] rather than a path relative to the Retrofit base URL: the token and
 * revocation addresses are read out of the school's own discovery document, and the app must send
 * the code exactly where that document says. It also keeps this service independent of
 * `DynamicBaseUrlInterceptor` — nothing here is rewritten, so a request cannot silently end up at
 * whichever school happens to be selected.
 *
 * Bound to `named("oauthRetrofit")`, whose client carries no session and no cookie. These calls are
 * what *creates* the session; sending the previous one along would be handing an old credential to
 * whichever school is being signed into.
 */
interface OAuthApiService {

    @GET
    suspend fun discover(@Url url: String): Response<OpenIdConfigurationDto>

    /**
     * Both grants. `application/x-www-form-urlencoded` is not a preference: the OpenAPI text
     * mentions JSON, but SG-2's own schema declares only the form encoding and the provider plugin
     * accepts only that media type, so a JSON body is refused.
     */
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
