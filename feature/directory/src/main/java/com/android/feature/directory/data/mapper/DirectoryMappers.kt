package com.android.feature.directory.data.mapper

import com.android.feature.directory.data.remote.dto.DirectoryListResponse
import com.android.feature.directory.data.remote.dto.DirectoryPersonnelDto
import com.android.feature.directory.data.remote.dto.DirectoryStudentDto
import com.android.feature.directory.domain.model.DirectoryPage
import com.android.feature.directory.domain.model.DirectoryPerson
import com.android.feature.directory.domain.model.Gender

fun DirectoryStudentDto.toDomain(): DirectoryPerson = DirectoryPerson(
    id = id.orEmpty(),
    userId = userId.orEmpty(),
    name = user?.name.orEmpty(),
    imageUrl = user?.image?.takeIf { it.isNotBlank() },
    email = null,
    gender = Gender.fromApi(gender),
    classId = schoolClass?.id,
    className = schoolClass?.name?.takeIf { it.isNotBlank() },
    nisn = nisn?.takeIf { it.isNotBlank() },
    nipd = nipd?.takeIf { it.isNotBlank() },
    nik = nik?.takeIf { it.isNotBlank() },
    nip = null,
    birthPlace = birthPlace?.takeIf { it.isNotBlank() },
    birthDate = null,
    employmentStatus = null,
)

fun DirectoryPersonnelDto.toDomain(): DirectoryPerson = DirectoryPerson(
    id = id.orEmpty(),
    userId = userId.orEmpty(),
    name = user?.name.orEmpty(),
    imageUrl = user?.image?.takeIf { it.isNotBlank() },
    email = user?.email?.takeIf { it.isNotBlank() },
    gender = Gender.fromApi(gender),
    classId = null,
    className = null,
    nisn = null,
    nipd = null,
    nik = null,
    nip = nip?.takeIf { it.isNotBlank() },
    birthPlace = birthPlace?.takeIf { it.isNotBlank() },
    birthDate = birthDate?.takeIf { it.isNotBlank() },
    employmentStatus = employmentStatus?.takeIf { it.isNotBlank() },
)

/**
 * Falls back to the requested page/limit when `meta` is missing, so a malformed envelope degrades
 * into "this is the last page" rather than an endless re-request of page 1.
 */
fun <T> DirectoryListResponse<T>.toPage(
    requestedPage: Int,
    requestedLimit: Int,
    map: (T) -> DirectoryPerson,
): DirectoryPage {
    val people = result?.map(map).orEmpty()
    return DirectoryPage(
        people = people,
        page = meta?.page ?: requestedPage,
        limit = meta?.limit ?: requestedLimit,
        total = meta?.total ?: ((requestedPage - 1) * requestedLimit + people.size),
    )
}
