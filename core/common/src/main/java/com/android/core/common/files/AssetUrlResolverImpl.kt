package com.android.core.common.files

import com.android.core.common.Constant
import com.android.core.common.Resource
import com.android.core.common.files.remote.PrivateFileApiService
import retrofit2.HttpException
import java.io.IOException

internal class AssetUrlResolverImpl(
    private val apiService: PrivateFileApiService
) : AssetUrlResolver {

    override suspend fun resolve(reference: String): Resource<String> {
        val key = StorageReference.toObjectKey(reference)
            ?: return Resource.Error(ERR_INVALID)

        if (!StorageReference.isPrivate(key)) {
            return Resource.Success(Constant.getAssetUrl(reference))
        }

        return try {
            val response = apiService.resolvePrivateFile(key)
            // Nothing here reads the payload — the redirect body is empty and an error body is only
            // used for its status — so both are closed rather than leaked.
            response.body()?.close()
            response.errorBody()?.close()

            val location = response.raw().header("Location")

            when {
                !location.isNullOrBlank() -> Resource.Success(location)
                // The route is documented to redirect; a 2xx here means it streamed the bytes
                // instead, which leaves no URL to hand a plain consumer.
                response.isSuccessful -> Resource.Error(ERR_NO_REDIRECT)
                response.code() == 403 -> Resource.Error(ERR_FORBIDDEN)
                response.code() == 404 -> Resource.Error(ERR_NOT_FOUND)
                else -> Resource.Error("$ERR_PREFIX: ${response.code()}")
            }
        } catch (e: IOException) {
            Resource.Error(ERR_CONNECTION, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ERR_SERVER)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ERR_UNEXPECTED)
        }
    }

    private companion object {
        const val ERR_PREFIX = "Gagal membuka berkas"
        const val ERR_INVALID = "Berkas tidak tersedia"
        const val ERR_NO_REDIRECT = "$ERR_PREFIX: tautan unduhan tidak diberikan server"
        const val ERR_FORBIDDEN = "Tidak punya akses ke berkas ini"
        const val ERR_NOT_FOUND = "Berkas tidak ditemukan di penyimpanan"
        const val ERR_SERVER = "Terjadi kesalahan server"
        const val ERR_CONNECTION = "Masalah koneksi internet"
        const val ERR_UNEXPECTED = "Terjadi kesalahan tidak terduga"
    }
}
