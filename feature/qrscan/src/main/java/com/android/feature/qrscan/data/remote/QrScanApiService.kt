package com.android.feature.qrscan.data.remote

import com.android.feature.qrscan.data.remote.dto.QrScanRequest
import com.android.feature.qrscan.data.remote.dto.QrScanResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface QrScanApiService {

    /**
     * The single endpoint every Core QR scanner posts to (CR-392).
     *
     * One endpoint for every feature that issues a code: the app sends the decoded string and the
     * server works out what it meant, so a new QR feature ships server-side without an app release.
     * There is deliberately no per-feature scan path to call instead.
     */
    @POST("api/qr/scan")
    suspend fun scan(@Body request: QrScanRequest): Response<QrScanResponse>
}
