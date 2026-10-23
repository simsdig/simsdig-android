package com.android.core.common.oauth

interface TokenStore {

    suspend fun load(): OAuthTokens?

    suspend fun save(tokens: OAuthTokens)

    suspend fun clear()
}
