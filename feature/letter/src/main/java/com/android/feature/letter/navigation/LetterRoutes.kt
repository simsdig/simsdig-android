package com.android.feature.letter.navigation

object LetterRoutes {
    const val LIST = "letter/list"
    const val CREATE = "letter/create"
    const val DETAIL = "letter/detail/{letterId}"
    const val REVISE = "letter/revise/{letterId}"

    fun detail(letterId: String) = "letter/detail/$letterId"
    fun revise(letterId: String) = "letter/revise/$letterId"
}
