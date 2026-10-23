package com.android.core.common.schools

import com.android.core.common.Resource

interface SchoolDirectoryRepository {

    suspend fun getSchools(): Resource<List<School>>
}
