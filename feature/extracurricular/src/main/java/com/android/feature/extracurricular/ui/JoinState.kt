package com.android.feature.extracurricular.ui

import com.android.feature.extracurricular.domain.model.MemberStatus

/**
 * The current student's relationship to a club, as the UI shows it. Shared by the list
 * card and the detail screen so both read a membership the same way.
 */
enum class JoinState {
    /** Not a member — the "Ajukan Bergabung" button is offered. */
    Idle,

    /** Join request submitted, awaiting advisor approval (PENDING). */
    Pending,

    /** Approved member (APPROVED). */
    Joined,

    /**
     * Application turned down (REJECTED). Not the same as [Idle]: the member row survives the
     * rejection, so a second request is refused with 409 — offering the button again would only
     * walk the student into that error.
     */
    Rejected,
}

fun MemberStatus.toJoinState(): JoinState = when (this) {
    MemberStatus.APPROVED -> JoinState.Joined
    MemberStatus.PENDING -> JoinState.Pending
    MemberStatus.REJECTED -> JoinState.Rejected
}

fun MemberStatus?.toJoinStateOrNull(): JoinState? = this?.toJoinState()
