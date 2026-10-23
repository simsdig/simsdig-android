package com.android.core.common

import java.util.concurrent.atomic.AtomicReference

/** Thread-safe holder of the selected school's base URL, read by DynamicBaseUrlInterceptor. */
object SchoolProvider {

    private val currentBaseUrl = AtomicReference<String?>(null)

    fun setCurrentBaseUrl(url: String?) {
        currentBaseUrl.set(url)
    }

    fun getCurrentBaseUrl(): String? {
        return currentBaseUrl.get()
    }
}
