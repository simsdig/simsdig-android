package com.android.feature.studentcard.data.repository

import android.util.Log
import com.android.feature.studentcard.data.mapper.toDomain
import com.android.feature.studentcard.data.remote.StudentCardApiService
import com.android.feature.studentcard.domain.model.StudentCardDocument
import com.android.feature.studentcard.domain.model.StudentCardEligibility
import com.android.feature.studentcard.domain.model.StudentCardOutcome
import com.android.feature.studentcard.domain.repository.StudentCardRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class StudentCardRepositoryImpl(
    private val apiService: StudentCardApiService,
) : StudentCardRepository {

    override suspend fun getEligibility(): StudentCardOutcome<StudentCardEligibility> = guard("eligibility") {
        val response = apiService.getEligibility()
        if (!response.isSuccessful) return@guard refused(response)

        StudentCardOutcome.Success(response.body()?.result.toDomain())
    }

    override suspend fun getCard(): StudentCardOutcome<StudentCardDocument> = guard("card") {
        val response = apiService.getCardPdf()
        if (!response.isSuccessful) return@guard refused(response)

        val body = response.body()
            ?: return@guard StudentCardOutcome.Refused(
                StudentCardErrors.transportRefusal(StudentCardErrors.UNEXPECTED_MESSAGE),
            )

        // Buffered once, off the main thread. The same bytes render both sides on screen and become
        // the file written to Downloads, so viewing then downloading costs one request.
        val bytes = withContext(Dispatchers.IO) { body.byteStream().use { it.readBytes() } }

        StudentCardOutcome.Success(
            StudentCardDocument(bytes = bytes, fileName = fileNameFrom(response) ?: DEFAULT_FILE_NAME),
        )
    }

    private fun <T> refused(response: Response<*>): StudentCardOutcome<T> {
        val httpCode = response.code()
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()
        val refusal = StudentCardErrors.refusalFor(httpCode = httpCode, body = raw)

        Log.w(TAG, "student card refused http=$httpCode code=${refusal.code}")

        return StudentCardOutcome.Refused(refusal)
    }

    private suspend fun <T> guard(
        what: String,
        block: suspend () -> StudentCardOutcome<T>,
    ): StudentCardOutcome<T> = try {
        block()
    } catch (e: IOException) {
        Log.w(TAG, "$what failed: no connection", e)
        StudentCardOutcome.Refused(StudentCardErrors.transportRefusal(StudentCardErrors.CONNECTION_MESSAGE))
    } catch (e: HttpException) {
        Log.e(TAG, "$what failed: http ${e.code()}", e)
        StudentCardOutcome.Refused(StudentCardErrors.transportRefusal(StudentCardErrors.SERVER_MESSAGE))
    } catch (e: Exception) {
        Log.e(TAG, "$what failed", e)
        StudentCardOutcome.Refused(StudentCardErrors.transportRefusal(StudentCardErrors.UNEXPECTED_MESSAGE))
    }

    private fun fileNameFrom(response: Response<*>): String? {
        val header = response.headers()["Content-Disposition"] ?: return null
        return Regex("filename\\*?=\"?([^\";]+)\"?").find(header)
            ?.groupValues?.get(1)?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
    }

    private companion object {
        const val TAG = "StudentCardRepository"
        const val DEFAULT_FILE_NAME = "kartu-pelajar.pdf"
    }
}
