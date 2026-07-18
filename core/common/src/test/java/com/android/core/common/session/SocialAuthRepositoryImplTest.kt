package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.session.remote.SocialAuthApiService
import com.android.core.common.session.remote.dto.response.SocialSignInResponse
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class SocialAuthRepositoryImplTest {

    private val api = mockk<SocialAuthApiService>()
    private val repository = SocialAuthRepositoryImpl(api)

    @Test
    fun `returns bearer token on success`() = runTest {
        coEvery { api.signInSocial(any()) } returns
            Response.success(SocialSignInResponse(token = "bearer-123"))

        val result = repository.signInWithGoogle("google-id-token")

        assertTrue(result is Resource.Success)
        assertEquals("bearer-123", result.data)
    }

    @Test
    fun `maps 401 to account-not-linked error`() = runTest {
        val body = "{\"message\":\"unauthorized\"}"
            .toResponseBody("application/json".toMediaTypeOrNull())
        coEvery { api.signInSocial(any()) } returns Response.error(401, body)

        val result = repository.signInWithGoogle("google-id-token")

        assertTrue(result is Resource.Error)
        assertTrue(result.message?.contains("belum tertaut") == true)
    }

    @Test
    fun `maps blank token to error`() = runTest {
        coEvery { api.signInSocial(any()) } returns
            Response.success(SocialSignInResponse(token = null))

        val result = repository.signInWithGoogle("google-id-token")

        assertTrue(result is Resource.Error)
    }
}
