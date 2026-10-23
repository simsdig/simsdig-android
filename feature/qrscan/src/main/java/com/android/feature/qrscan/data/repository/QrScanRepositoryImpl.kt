package com.android.feature.qrscan.data.repository

import android.util.Log
import com.android.core.common.error.ApiErrorEnvelope
import com.android.feature.qrscan.data.mapper.toDomain
import com.android.feature.qrscan.data.remote.QrScanApiService
import com.android.feature.qrscan.data.remote.dto.QrScanRequest
import com.android.feature.qrscan.domain.model.QrScanOutcome
import com.android.feature.qrscan.domain.repository.QrScanRepository
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class QrScanRepositoryImpl(
    private val apiService: QrScanApiService,
) : QrScanRepository {

    override suspend fun scan(payload: String): QrScanOutcome {
        return try {
            val response = apiService.scan(QrScanRequest(payload = payload))

            if (!response.isSuccessful) return refused(response)

            val body = response.body()

            if (body?.success == false) {
                return QrScanOutcome.Refused(
                    QrScanErrors.fallbackFor(serverMessage = body.message, httpCode = response.code())
                )
            }

            QrScanOutcome.Resolved(body?.result.toDomain())
        } catch (e: IOException) {
            Log.w(TAG, "scan failed: no connection", e)
            QrScanOutcome.Refused(QrScanErrors.fallbackFor(serverMessage = null, httpCode = null))
        } catch (e: HttpException) {
            Log.e(TAG, "scan failed: http ${e.code()}", e)
            QrScanOutcome.Refused(QrScanErrors.fallbackFor(serverMessage = null, httpCode = e.code()))
        } catch (e: Exception) {
            Log.e(TAG, "scan failed", e)
            QrScanOutcome.Refused(
                QrScanErrors.fallbackFor(serverMessage = QrScanErrors.UNEXPECTED_MESSAGE, httpCode = -1)
            )
        }
    }

    private fun refused(response: Response<*>): QrScanOutcome {
        val httpCode = response.code()
        val raw = response.errorBody()?.string()

        val envelope = ApiErrorEnvelope.parse(raw)
        val firstError = envelope.errors.firstOrNull()
        val code = firstError?.code
        val serverMessage = firstError?.message ?: envelope.message

        Log.w(TAG, "scan refused http=$httpCode code=$code message=$serverMessage")

        return QrScanOutcome.Refused(
            QrScanErrors.refusalFor(code = code, serverMessage = serverMessage, httpCode = httpCode)
        )
    }

    private companion object {
        const val TAG = "QrScanRepository"
    }
}
