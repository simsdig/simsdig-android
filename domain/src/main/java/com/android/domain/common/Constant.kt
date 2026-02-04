package com.android.domain.common

object Constant {
    const val BASE_URL = "http://10.10.4.34:3000/"
    const val BASE_URL_S3 = "https://cdn01-sgp.janjianaja.net/"

    fun getAssetUrl(path: String): String {
        return if (path.startsWith("http")) path else "$BASE_URL_S3$path"
    }
}