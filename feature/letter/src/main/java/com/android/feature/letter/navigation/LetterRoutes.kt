package com.android.feature.letter.navigation

/**
 * Public navigation surface of the letter feature. :app consumes [letterNavGraph], which registers
 * all four full-screen destinations, without referencing any internal screen/ViewModel.
 *
 * Route strings are kept identical to the legacy :app `Screen.Letter*` ("letter/list",
 * "letter/detail/{letterId}", "letter/create", "letter/revise/{letterId}") so existing callers
 * (home menu, list -> detail, detail -> revise) keep working.
 */
object LetterRoutes {
    const val LIST = "letter/list"
    const val CREATE = "letter/create"
    const val DETAIL = "letter/detail/{letterId}"
    const val REVISE = "letter/revise/{letterId}"

    fun detail(letterId: String) = "letter/detail/$letterId"
    fun revise(letterId: String) = "letter/revise/$letterId"
}
