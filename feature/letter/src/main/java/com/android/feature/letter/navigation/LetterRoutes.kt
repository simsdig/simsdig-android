package com.android.feature.letter.navigation

object LetterRoutes {
    const val LIST = "letter/list"
    const val CREATE = "letter/create"
    const val DETAIL = "letter/detail/{letterId}"
    const val REVISE = "letter/revise/{letterId}"

    const val OUTGOING_LETTER_ID_ARG = "outgoingLetterId"
    const val OUTGOING_DETAIL = "letter/outgoing/{$OUTGOING_LETTER_ID_ARG}"

    fun detail(letterId: String) = "letter/detail/$letterId"
    fun revise(letterId: String) = "letter/revise/$letterId"

    fun outgoingDetail(outgoingLetterId: String) = "letter/outgoing/$outgoingLetterId"
}
