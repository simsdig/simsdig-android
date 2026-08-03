package com.android.feature.qrscan.data.repository

import android.util.Log
import com.android.feature.qrscan.data.mapper.toDomain
import com.android.feature.qrscan.data.remote.QrScanApiService
import com.android.feature.qrscan.data.remote.dto.QrScanRequest
import com.android.feature.qrscan.domain.model.QrScanOutcome
import com.android.feature.qrscan.domain.repository.QrScanRepository
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class QrScanRepositoryImpl(
    private val apiService: QrScanApiService,
) : QrScanRepository {

    override suspend fun scan(payload: String): QrScanOutcome {
        return try {
            // Sent verbatim. Not trimmed, not parsed, not checked against a prefix — the envelope
            // is the server's to define, and a client that pre-screens it starts refusing codes
            // from features it has not been taught about yet.
            val response = apiService.scan(QrScanRequest(payload = payload))

            if (!response.isSuccessful) return refused(response)

            val body = response.body()

            if (body?.success == false) {
                return QrScanOutcome.Refused(
                    QrScanErrors.fallbackFor(serverMessage = body.message, httpCode = response.code())
                )
            }

            // No result object at all is a shape this build cannot make sense of — degraded the
            // same way an unknown type is, never as a crash.
            QrScanOutcome.Resolved(body?.result.toDomain())
        } catch (e: IOException) {
            // Never reached the server: the code may still be live, so this stays recoverable.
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

    /**
     * Reads the refusal off a non-2xx body. `errors[0]` is the specific one — it carries the stable
     * `CR-<dd><nnnn>` code (the course-attendance and generic-scan block is `CR-52xxxx`) — so it
     * wins over the generic top-level `message`.
     */
    private fun refused(response: Response<*>): QrScanOutcome {
        val httpCode = response.code()
        val raw = response.errorBody()?.string()

        val envelope = raw?.takeIf { it.isNotBlank() }?.let {
            try {
                JSONObject(it)
            } catch (_: Exception) {
                null
            }
        }
        val firstError = envelope?.optJSONArray("errors")?.optJSONObject(0)
        val code = firstError?.optString("code")?.ifBlank { null }
        val serverMessage = firstError?.optString("message")?.ifBlank { null }
            ?: envelope?.optString("message")?.ifBlank { null }

        Log.w(TAG, "scan refused http=$httpCode code=$code message=$serverMessage")

        return QrScanOutcome.Refused(
            QrScanErrors.refusalFor(code = code, serverMessage = serverMessage, httpCode = httpCode)
        )
    }

    private companion object {
        const val TAG = "QrScanRepository"
    }
}
