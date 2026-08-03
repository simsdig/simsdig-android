package com.android.feature.qrscan.domain.repository

import com.android.feature.qrscan.domain.model.QrScanOutcome

interface QrScanRepository {

    /**
     * Posts [payload] verbatim to `POST /api/qr/scan` and returns what the server made of it.
     *
     * The string is sent exactly as the camera decoded it — never parsed, validated or reshaped on
     * the way out. The payload format belongs to the server and will gain types this build has
     * never seen; inspecting it here would make every one of those a release.
     *
     * Returns a plain [QrScanOutcome] rather than the usual `Flow<Resource<T>>`: a refusal carries
     * the code the screen branches on (keep scanning vs. stop), which a bare error string throws
     * away, and a single-shot POST has no loading stream worth modelling.
     */
    suspend fun scan(payload: String): QrScanOutcome
}
