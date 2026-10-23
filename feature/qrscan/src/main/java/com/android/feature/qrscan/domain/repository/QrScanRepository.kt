package com.android.feature.qrscan.domain.repository

import com.android.feature.qrscan.domain.model.QrScanOutcome

interface QrScanRepository {

    /** Posts [payload] verbatim; never parse or validate it, the format belongs to the server. */
    suspend fun scan(payload: String): QrScanOutcome
}
