package com.android.data.repository

import com.android.data.mapper.AnnouncementMapper
import com.android.data.source.remote.retrofit.AnnouncementApiService
import com.android.domain.common.Resource
import com.android.domain.model.announcement.Announcement
import com.android.domain.repository.AnnouncementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.HttpException
import java.io.IOException

class AnnouncementRepositoryImpl(
    private val apiService: AnnouncementApiService
) : AnnouncementRepository {

    override fun getAnnouncements(page: Int, perPage: Int, search: String?): Flow<Resource<List<Announcement>>> = flow {
        emit(Resource.Loading())
        try {
            val response = apiService.getAnnouncements(page = page, perPage = perPage, search = search)
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    emit(Resource.Success(AnnouncementMapper.toDomainList(body)))
                } else {
                    emit(Resource.Error("Data tidak ditemukan"))
                }
            } else {
                emit(Resource.Error("Terjadi kesalahan: ${response.code()}"))
            }
        } catch (e: IOException) {
            emit(Resource.Error("Masalah koneksi internet"))
        } catch (e: HttpException) {
            emit(Resource.Error("Terjadi kesalahan server"))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Terjadi kesalahan tidak terduga"))
        }
    }

    override fun getAnnouncementById(id: Int): Flow<Resource<Announcement>> = flow {
        emit(Resource.Loading())
        try {
            val response = apiService.getAnnouncementById(id)
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    emit(Resource.Success(AnnouncementMapper.toDomain(body)))
                } else {
                    emit(Resource.Error("Data tidak ditemukan"))
                }
            } else {
                emit(Resource.Error("Terjadi kesalahan: ${response.code()}"))
            }
        } catch (e: IOException) {
            emit(Resource.Error("Masalah koneksi internet"))
        } catch (e: HttpException) {
            emit(Resource.Error("Terjadi kesalahan server"))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Terjadi kesalahan tidak terduga"))
        }
    }
}
