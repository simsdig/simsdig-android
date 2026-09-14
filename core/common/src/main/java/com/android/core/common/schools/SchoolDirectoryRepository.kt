package com.android.core.common.schools

import com.android.core.common.Resource

interface SchoolDirectoryRepository {

    /** The schools the central host currently lists, newest state each time it is called. */
    suspend fun getSchools(): Resource<List<School>>
}
