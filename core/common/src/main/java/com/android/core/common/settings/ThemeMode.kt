package com.android.core.common.settings

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM;

    companion object {
        val DEFAULT = SYSTEM

        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}
