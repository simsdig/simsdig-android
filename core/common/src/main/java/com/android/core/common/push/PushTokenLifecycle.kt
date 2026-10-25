package com.android.core.common.push

/**
 * Ties the FCM token to the session (CR-673), so a logged-out device stops receiving the previous user's pushes.
 * Declared here so :core:common need not depend on :core:notification. Both calls are best-effort and must never throw.
 */
interface PushTokenLifecycle {

    suspend fun onSignedIn()

    /** Called before the local session is cleared: once the bearer is gone the request is unauthenticated and the row survives. */
    suspend fun onSignedOut()
}
