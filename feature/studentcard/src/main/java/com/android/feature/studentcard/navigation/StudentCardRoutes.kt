package com.android.feature.studentcard.navigation

/**
 * Public navigation surface of the student-card feature: one destination, plus the one :app-owned
 * route it pushes.
 */
object StudentCardRoutes {

    /** The Kartu Pelajar screen. Reached from the Layanan Utama grid on Beranda; students only. */
    const val CARD = "student-card"

    /**
     * The profile form, where the completeness fields and the photo are filled in.
     *
     * Written out rather than imported: a feature may not depend on another feature, so the two
     * route tables are duplicated on purpose — the same arrangement `ProfileRoutes.EXTERNAL_*`
     * already uses in the other direction. Keep this string identical to `ProfileRoutes.EDIT`.
     */
    const val EXTERNAL_PROFILE_EDIT = "profile/edit"
}
