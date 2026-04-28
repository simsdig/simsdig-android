package com.android.domain.common

import java.util.concurrent.atomic.AtomicReference

/**
 * Thread-safe provider for the currently selected school's base URL.
 * Used by DynamicBaseUrlInterceptor to dynamically route API requests.
 */
object SchoolProvider {

    private val currentBaseUrl = AtomicReference<String?>(null)

    fun setCurrentBaseUrl(url: String?) {
        currentBaseUrl.set(url)
    }

    fun getCurrentBaseUrl(): String? {
        return currentBaseUrl.get()
    }
}
