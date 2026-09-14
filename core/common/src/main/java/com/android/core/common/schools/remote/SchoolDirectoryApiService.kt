package com.android.core.common.schools.remote

import com.android.core.common.schools.remote.dto.SchoolDirectoryResponse
import retrofit2.http.GET

/**
 * The school list, served by the central host and not by any school (SG-4).
 *
 * Bound to `named("schoolDirectoryRetrofit")`, whose base URL is that host — unlike every other
 * ApiService in the app, this path is NOT relative to the selected school.
 */
interface SchoolDirectoryApiService {

    @GET("schools")
    suspend fun getSchools(): SchoolDirectoryResponse
}
