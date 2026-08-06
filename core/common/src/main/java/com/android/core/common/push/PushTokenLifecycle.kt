package com.android.core.common.push

/**
 * Ties the FCM device token to the **session** rather than to the app install (CR-673): a token
 * left registered after logout keeps delivering the previous user's notifications to a device that
 * is no longer authenticated as them.
 *
 * Declared here, in the module that owns the session, so [com.android.core.common.session.SignOutUseCase]
 * and the auth ViewModels can call it without depending on `:core:notification` — which depends on
 * this module, and which supplies the only real implementation.
 *
 * Both calls are best-effort and must never throw: push is the optional surface, and neither
 * signing in nor signing out may fail because Firebase or the network did.
 */
interface PushTokenLifecycle {

    /** Called once a session is confirmed live — a fresh login, or a restored one on relaunch. */
    suspend fun onSignedIn()

    /**
     * Called **before** the local session is cleared. Once the bearer is gone the request is
     * unauthenticated and the row would survive on the backend, so ordering is the whole point.
     */
    suspend fun onSignedOut()
}
