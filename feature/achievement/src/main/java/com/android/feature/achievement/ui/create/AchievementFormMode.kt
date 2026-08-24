package com.android.feature.achievement.ui.create

/**
 * Which of the two jobs the achievement form is doing.
 *
 * One form serves both because the rules CR-727 tightened only make sense stated once: the
 * documentation photo is required at [Create] and unremovable at [Edit], the certificate is
 * optional in both and clearable by a verifier only, and the date window is identical. Splitting
 * the screen in two would mean writing each rule twice and letting the halves drift.
 */
sealed interface AchievementFormMode {

    /** The record being amended, or null while filing a new one. */
    val achievementId: String?

    val isEdit: Boolean get() = achievementId != null

    /** Filing a new achievement. */
    data object Create : AchievementFormMode {
        override val achievementId: String? = null
    }

    /** Amending an existing one. */
    data class Edit(override val achievementId: String) : AchievementFormMode
}
