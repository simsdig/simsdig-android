package com.android.data.source.remote.retrofit

import com.android.data.source.remote.dto.response.AnnouncementResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface AnnouncementApiService {
    @GET("wp-json/wp/v2/posts")
    suspend fun getAnnouncements(
        @Query("per_page") perPage: Int = 10,
        @Query("page") page: Int = 1,
        @Query("search") search: String? = null,
        @Query("_embed") embed: Boolean = true
    ): Response<List<AnnouncementResponse>>

    @GET("wp-json/wp/v2/posts/{id}")
    suspend fun getAnnouncementById(
        @Path("id") id: Int,
        @Query("_embed") embed: Boolean = true
    ): Response<AnnouncementResponse>
}
