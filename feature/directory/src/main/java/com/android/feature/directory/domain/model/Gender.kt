package com.android.feature.directory.domain.model

enum class Gender(val apiValue: String, val label: String) {
    MALE("MALE", "Laki-laki"),
    FEMALE("FEMALE", "Perempuan");

    companion object {
        fun fromApi(value: String?): Gender? =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) }
    }
}
