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

/** An entry without a usable `baseUrl` or `npsn` is dropped, not repaired: the list is hand-maintained, and a typo must cost one school, not the list. */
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

private fun String.toBaseUrlOrNull(): String? {
    val parsed = toHttpUrlOrNull() ?: return null

    return parsed.toString().let { if (it.endsWith("/")) it else "$it/" }
}
