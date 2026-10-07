package com.android.core.common.session

/**
 * Something one account left on this device that has to go when it signs out — a copy of server
 * data kept for offline use, for instance (KB SG-A-12 rule 104).
 *
 * Declared here, beside [SignOutUseCase], so a feature can register what it keeps without the
 * session depending on that feature: a feature binds its store to this type in its Koin module, and
 * the sign-out collects every binding with `getAll()`. Nothing to remember to wire by hand when a
 * feature adds one more copy.
 *
 * Not for anything the user still owes the server. Unsent punches are kept per account on purpose
 * (SG-163) and survive a sign-out, so they never bind to this.
 *
 * Must never throw: a sign-out is not allowed to fail because a cache could not be emptied. The
 * caller still guards each call, so one store that does throw cannot stop the others.
 */
interface SignOutCleanup {

    /** Deletes what this store holds. Called during sign-out, while the session is still known. */
    suspend fun onSignedOut()
}
