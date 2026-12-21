package com.android.feature.violation.domain.model

/** What the form holds and what Core would refuse, checked before sending with the web's wording. */
data class PointReductionForm(
    val pointsText: String = "",
    val reason: String = "",
    val achievementId: String? = null
) {
    fun pointsError(currentTotal: Int): String? {
        val text = pointsText.trim()
        if (text.isEmpty()) return "Poin pengurangan wajib diisi"
        if (!text.all(Char::isDigit)) return "Poin pengurangan harus berupa angka bulat"
        val points = text.toIntOrNull() ?: return "Poin pengurangan maksimal $currentTotal"
        if (points < 1) return "Poin pengurangan minimal 1"
        if (points > currentTotal) return "Poin pengurangan maksimal $currentTotal"
        return null
    }

    fun reasonError(): String? {
        val text = reason.trim()
        if (text.isEmpty()) return "Alasan wajib diisi"
        if (text.length > ViolationRules.MAX_REDUCTION_REASON_LENGTH) {
            return "Alasan maksimal ${ViolationRules.MAX_REDUCTION_REASON_LENGTH} karakter"
        }
        return null
    }

    fun toReduction(currentTotal: Int, idempotencyKey: String, linkable: Boolean): NewPointReduction? {
        if (pointsError(currentTotal) != null || reasonError() != null) return null
        return NewPointReduction(
            points = pointsText.trim().toInt(),
            reason = reason.trim(),
            // Nothing is linkable once the options come back empty, even if a pick was made before.
            achievementId = achievementId?.takeIf { linkable && it.isNotBlank() },
            idempotencyKey = idempotencyKey
        )
    }
}
