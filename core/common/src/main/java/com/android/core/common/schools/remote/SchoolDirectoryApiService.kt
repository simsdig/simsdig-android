package com.android.core.common.schools.remote

import com.android.core.common.schools.remote.dto.SchoolDirectoryResponse
import retrofit2.http.GET

/** Served by the central host, so unlike every other ApiService this path is NOT relative to the selected school. */
interface SchoolDirectoryApiService {

    @GET("schools")
    suspend fun getSchools(): SchoolDirectoryResponse
}
