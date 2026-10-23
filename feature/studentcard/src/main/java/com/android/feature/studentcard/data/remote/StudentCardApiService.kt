package com.android.feature.studentcard.data.remote

import com.android.feature.studentcard.data.remote.dto.StudentCardEligibilityResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Streaming

interface StudentCardApiService {

    @GET("api/student-card/me")
    suspend fun getEligibility(): Response<StudentCardEligibilityResponse>

    @Streaming
    @GET("api/student-card/me/pdf")
    suspend fun getCardPdf(): Response<ResponseBody>
}
