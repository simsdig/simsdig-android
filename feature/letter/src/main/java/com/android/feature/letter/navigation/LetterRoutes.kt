package com.android.feature.letter.navigation

object LetterRoutes {
    const val LIST = "letter/list"
    const val CREATE = "letter/create"
    const val DETAIL = "letter/detail/{letterId}"
    const val REVISE = "letter/revise/{letterId}"

    const val INCOMING_LETTER_ID_ARG = "incomingLetterId"
    const val DISPOSITION_INBOX = "letter/dispositions"
    const val DISPOSITION_DETAIL = "letter/dispositions/{$INCOMING_LETTER_ID_ARG}"
    const val DISPOSITION_DISPOSE = "letter/dispositions/{$INCOMING_LETTER_ID_ARG}/dispose"
    const val DISPOSITION_FORWARD = "letter/dispositions/{$INCOMING_LETTER_ID_ARG}/forward"
    const val DISPOSITION_CLOSE = "letter/dispositions/{$INCOMING_LETTER_ID_ARG}/close"

    const val OUTGOING_LETTER_ID_ARG = "outgoingLetterId"
    const val OUTGOING_DETAIL = "letter/outgoing/{$OUTGOING_LETTER_ID_ARG}"

    /** Set on the previous back stack entry when a screen changed a disposition, so the screen below reloads. */
    const val DISPOSITION_CHANGED_KEY = "disposition_changed"

    fun detail(letterId: String) = "letter/detail/$letterId"
    fun revise(letterId: String) = "letter/revise/$letterId"

    fun outgoingDetail(outgoingLetterId: String) = "letter/outgoing/$outgoingLetterId"

    fun dispositionDetail(incomingLetterId: String) = "letter/dispositions/$incomingLetterId"
    fun dispositionDispose(incomingLetterId: String) = "letter/dispositions/$incomingLetterId/dispose"
    fun dispositionForward(incomingLetterId: String) = "letter/dispositions/$incomingLetterId/forward"
    fun dispositionClose(incomingLetterId: String) = "letter/dispositions/$incomingLetterId/close"
}
