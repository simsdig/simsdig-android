package com.android.data.utils

object Constant {
    const val BASE_URL = "http://develop-core.janjianaja.net:3000/"
    const val BASE_URL_S3 = "https://cdn01-sgp.janjianaja.net/"
    const val BASE_URL_WP = "https://www.sman1samarinda.sch.id/"

    fun getAssetUrl(path: String): String {
        return if (path.startsWith("http")) path else "$BASE_URL_S3$path"
    }
}
