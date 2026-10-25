package com.android.feature.qrscan.data.remote

import com.android.feature.qrscan.data.remote.dto.QrScanRequest
import com.android.feature.qrscan.data.remote.dto.QrScanResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface QrScanApiService {

    @POST("api/qr/scan")
    suspend fun scan(@Body request: QrScanRequest): Response<QrScanResponse>
}
