package com.android.core.common.access

/**
 * A typed `(action, subject)` permission requirement a UI surface gates on, mirroring the
 * backend's `action:subject` permission ids (and the web's CASL ability). Keeps call sites free
 * of stringly-typed typos — see the [Access] catalog members in [AccessCatalog].
 */
data class Access(val action: String, val subject: String)

/** A single resolved permission rule: an `action` on a `subject`. */
data class AccessRule(val action: String, val subject: String)
