package com.android.domain.common

object Constant {
    const val BASE_URL = "https://staging-core.janjianaja.net/"
    const val BASE_URL_S3 = "https://cdn01-sgp.janjianaja.net/"
    const val BASE_URL_WP = "https://www.sman1samarinda.sch.id/"

    fun getAssetUrl(path: String): String {
        return if (path.startsWith("http")) path else "$BASE_URL_S3$path"
    }
}
