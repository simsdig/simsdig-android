package com.android.feature.directory.domain.model

/** Core's `VALID_GENDERS` — anything else is rejected server-side, so the filter offers only these. */
enum class Gender(val apiValue: String, val label: String) {
    MALE("MALE", "Laki-laki"),
    FEMALE("FEMALE", "Perempuan");

    companion object {
        fun fromApi(value: String?): Gender? =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) }
    }
}
