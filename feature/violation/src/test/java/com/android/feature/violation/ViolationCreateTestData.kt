package com.android.feature.violation

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.time.ServerClock
import com.android.core.common.upload.Presigned
import com.android.feature.violation.domain.model.StudentOption
import com.android.feature.violation.domain.model.ViolationType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.time.Instant

val STUDENT_ANDI = StudentOption("stu_1", "Andi Saputra", "0012345678", "X IPA 1")
val STUDENT_BUDI = StudentOption("stu_2", "Budi Santoso", "0012345679", null)

val TYPE_LATE = ViolationType("vt_1", "Terlambat", 5)
val TYPE_UNIFORM = ViolationType("vt_2", "Tanpa seragam", 10)

/** 17:00 UTC is already the next day in the school's UTC+8 zone, so UTC and school "today" differ. */
val NEAR_MIDNIGHT_UTC: Instant = Instant.parse("2026-12-15T17:00:00Z")

fun fixedClock(now: Instant = NEAR_MIDNIGHT_UTC) = ServerClock(elapsedRealtime = { 0L }, wallClock = { now.toEpochMilli() })

fun jpeg(name: String = "bukti.jpg", size: Int = 16) =
    PickedFile.Read(name, "image/jpeg", ByteArray(size) { it.toByte() })

fun presigned(key: String = "staging/VIOLATION/k1/bukti.jpg") =
    Presigned(success = true, uploadUrl = "https://storage.test/put/$key", previewUrl = null, key = key)

fun <T> error(
    message: String,
    code: String? = null,
    fieldErrors: List<FieldError> = emptyList()
): Resource<T> = Resource.Error(message = message, code = code, fieldErrors = fieldErrors)

@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.recordEffects(flow: Flow<T>): MutableList<T> {
    val seen = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { seen += it } }
    return seen
}
