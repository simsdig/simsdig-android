package com.android.coreapp.ui.screen.profile.edit

import com.android.domain.model.currentuser.LocationItem

internal fun resolveCountrySelection(
    code: String?,
    fallbackName: String? = null,
    availableCountries: List<LocationItem>
): LocationItem? {
    val normalizedCode = code?.takeIf { it.isNotBlank() } ?: return null
    val matched = availableCountries.find { it.code.equals(normalizedCode, ignoreCase = true) }
    if (matched != null) return matched
    val name = fallbackName?.takeIf { it.isNotBlank() } ?: normalizedCode
    return LocationItem(code = normalizedCode, name = name)
}

internal fun reconcileCountrySelection(
    selected: LocationItem?,
    countries: List<LocationItem>
): LocationItem? {
    val code = selected?.code?.takeIf { it.isNotBlank() } ?: return null
    return countries.find { it.code.equals(code, ignoreCase = true) } ?: selected
}
