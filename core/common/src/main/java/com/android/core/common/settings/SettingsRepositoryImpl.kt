package com.android.core.common.settings

import com.android.core.common.settings.remote.SettingsApiService
import com.android.core.common.Constant
import com.android.core.common.Resource
import com.android.core.common.settings.SchoolSettings
import com.android.core.common.settings.SettingsRepository

class SettingsRepositoryImpl(
    private val apiService: SettingsApiService
) : SettingsRepository {

    override suspend fun getSchoolSettings(): Resource<SchoolSettings> {
        return try {
            val response = apiService.getSettings()

            if (response.success == true && response.result != null) {
                val result = response.result
                val settings = SchoolSettings(
                    schoolName = result.schoolName ?: "",
                    appShortName = result.appShortName ?: "",
                    logoUrl = result.logo?.let { Constant.getAssetUrl(it) },
                    activeAcademicYear = result.activeAcademicYear
                )
                Resource.Success(settings)
            } else {
                Resource.Error(response.message ?: "Gagal memuat pengaturan sekolah")
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Terjadi kesalahan")
        }
    }
}
