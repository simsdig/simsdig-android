package com.android.feature.extracurricular.ui

import com.android.feature.extracurricular.domain.model.MemberStatus

enum class JoinState {
    Idle,

    Pending,

    Joined,

    Rejected,
}

fun MemberStatus.toJoinState(): JoinState = when (this) {
    MemberStatus.APPROVED -> JoinState.Joined
    MemberStatus.PENDING -> JoinState.Pending
    MemberStatus.REJECTED -> JoinState.Rejected
}

fun MemberStatus?.toJoinStateOrNull(): JoinState? = this?.toJoinState()
