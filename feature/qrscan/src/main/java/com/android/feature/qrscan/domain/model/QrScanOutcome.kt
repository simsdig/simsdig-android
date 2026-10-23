package com.android.feature.qrscan.domain.model

sealed interface QrScanOutcome {

    data class Resolved(val result: QrScanResult) : QrScanOutcome

    data class Refused(val refusal: QrScanRefusal) : QrScanOutcome
}

data class QrScanRefusal(
    val code: String?,
    val message: String,
    val recoverable: Boolean,
    val cooldownSeconds: Int = 0,
    val alreadyDone: Boolean = false,
)
