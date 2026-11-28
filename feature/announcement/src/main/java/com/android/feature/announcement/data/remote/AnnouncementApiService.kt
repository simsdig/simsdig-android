package com.android.feature.announcement.data.remote

import com.android.feature.announcement.data.remote.dto.AnnouncementDetailResponse
import com.android.feature.announcement.data.remote.dto.AnnouncementFeedResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface AnnouncementApiService {
    @GET("api/posts/feed")
    suspend fun getPosts(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 15
    ): Response<AnnouncementFeedResponse>

    @GET("api/posts/feed/{slug}")
    suspend fun getPostBySlug(
        @Path("slug") slug: String
    ): Response<AnnouncementDetailResponse>

    // Keyed by id because a post is re-slugged when its title changes, which a stored notification outlives.
    @GET("api/posts/{postId}/feed")
    suspend fun getPostById(
        @Path("postId") postId: String
    ): Response<AnnouncementDetailResponse>
}
