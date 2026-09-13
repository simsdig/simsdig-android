package com.android.core.common.schools

import com.android.core.common.Resource
import com.android.core.common.schools.remote.SchoolDirectoryApiService
import com.android.core.common.schools.remote.dto.SchoolDirectoryItem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException

class SchoolDirectoryRepositoryImpl(
    private val apiService: SchoolDirectoryApiService
) : SchoolDirectoryRepository {

    override suspend fun getSchools(): Resource<List<School>> {
        return try {
            val response = apiService.getSchools()

            if (response.success == true && response.result != null) {
                Resource.Success(response.result.mapNotNull { it.toDomainOrNull() })
            } else {
                Resource.Error(response.message.orEmpty().ifBlank { LOAD_FAILED })
            }
        } catch (e: IOException) {
            Resource.Error(CONNECTION_ERROR)
        } catch (e: Exception) {
            Resource.Error(LOAD_FAILED)
        }
    }

    private companion object {
        const val LOAD_FAILED = "Gagal memuat daftar sekolah"
        const val CONNECTION_ERROR = "Masalah koneksi internet"
    }
}

/**
 * One listed school, or null when the entry cannot be signed into.
 *
 * An entry is dropped rather than repaired, because everything here is the address the app would
 * send a session to: a row without a usable `baseUrl` would sit in the picker and fail at the first
 * request, and one without an `npsn` could not be recognised again on the next launch. The list is
 * hand-maintained on the central host, so a typo is a real possibility and it must cost that one
 * school rather than the whole list.
 */
private fun SchoolDirectoryItem?.toDomainOrNull(): School? {
    val npsn = this?.npsn?.trim().orEmpty()
    val name = this?.name?.trim().orEmpty()
    val baseUrl = this?.baseUrl?.trim().orEmpty().toBaseUrlOrNull()

    if (npsn.isEmpty() || name.isEmpty() || baseUrl == null) return null

    return School(
        npsn = npsn,
        name = name,
        baseUrl = baseUrl,
        logoUrl = this?.logoUrl?.trim()?.takeIf { it.isNotEmpty() }
    )
}

/**
 * The value as an absolute http(s) base URL ending in `/`, or null when it is neither.
 *
 * The trailing slash is not cosmetic: every path the app builds on top of this is relative
 * (`api/auth/...`), so a host saved without it would swallow its last segment. The list is written
 * by hand and today answers `https://sims.sman1samarinda.sch.id`, without one.
 */
private fun String.toBaseUrlOrNull(): String? {
    val parsed = toHttpUrlOrNull() ?: return null

    return parsed.toString().let { if (it.endsWith("/")) it else "$it/" }
}
