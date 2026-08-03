package com.android.feature.qrscan.domain.usecase

import com.android.feature.qrscan.domain.model.QrScanOutcome
import com.android.feature.qrscan.domain.repository.QrScanRepository

class ScanQrUseCase(
    private val repository: QrScanRepository,
) {
    suspend operator fun invoke(payload: String): QrScanOutcome = repository.scan(payload)
}
