package com.android.feature.achievement.ui.components

/** The verifier's server-side filter; [apiKey] is the `status` query value, absent for [ALL]. */
enum class AchievementStatusFilter(val label: String, val apiKey: String?) {
    ALL("Semua", null),
    PENDING("Menunggu", "PENDING"),
    APPROVED("Disetujui", "APPROVED"),
    REJECTED("Ditolak", "REJECTED")
}
