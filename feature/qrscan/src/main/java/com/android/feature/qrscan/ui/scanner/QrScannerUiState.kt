package com.android.feature.qrscan.ui.scanner

import com.android.feature.qrscan.domain.model.QrScanRefusal
import com.android.feature.qrscan.domain.model.QrScanResult

data class QrScannerUiState(
    val isSubmitting: Boolean = false,
    val torchOn: Boolean = false,
    val hint: String? = null,
    val cooldownSeconds: Int = 0,
    val outcome: QrScannerOutcome? = null,
) {
    val isPaused: Boolean get() = isSubmitting || outcome != null || cooldownSeconds > 0
}

sealed interface QrScannerOutcome {

    data class Resolved(val result: QrScanResult) : QrScannerOutcome

    data class Blocked(val refusal: QrScanRefusal) : QrScannerOutcome
}
