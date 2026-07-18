package com.android.core.common.settings

/**
 * User-selectable app theme preference.
 *
 * [SYSTEM] follows the device's light/dark setting; [LIGHT]/[DARK] force a mode.
 */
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
