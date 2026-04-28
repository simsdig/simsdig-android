package com.android.data.repository

import com.android.data.source.remote.retrofit.SettingsApiService
import com.android.domain.common.Constant
import com.android.domain.common.Resource
import com.android.domain.model.schoolsettings.SchoolSettings
import com.android.domain.repository.SettingsRepository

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
