package com.android.feature.studentcard.data.remote

import com.android.feature.studentcard.data.remote.dto.StudentCardEligibilityResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Streaming

interface StudentCardApiService {

    /**
     * Whether the caller's own card can be issued right now, and what is missing when it cannot.
     *
     * `/me` only. Other students' cards, the per-class staff list and bulk download are web-only by
     * stakeholder decision (AND-106), so the app has no path to them and asks for none.
     */
    @GET("api/student-card/me")
    suspend fun getEligibility(): Response<StudentCardEligibilityResponse>

    /**
     * The card itself: one print-ready PDF, two pages, 85.6 x 54 mm — front then back.
     *
     * Generated per request and never stored server-side, so there is nothing to cache-bust and no
     * URL to keep. `@Streaming` keeps the body off the parser; the repository buffers it once and
     * the same bytes serve both the on-screen preview and the file written to Downloads.
     */
    @Streaming
    @GET("api/student-card/me/pdf")
    suspend fun getCardPdf(): Response<ResponseBody>
}
