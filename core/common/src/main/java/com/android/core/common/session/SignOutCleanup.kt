package com.android.core.common.session

/**
 * Something one account left on this device that must go at sign-out; features bind it in Koin and the sign-out collects every binding.
 * Not for unsent punches (SG-163), which survive. Must never throw: a sign-out cannot fail on a cache.
 */
interface SignOutCleanup {

    suspend fun onSignedOut()
}
