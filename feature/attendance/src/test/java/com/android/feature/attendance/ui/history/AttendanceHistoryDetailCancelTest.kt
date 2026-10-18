package com.android.feature.attendance.ui.history

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.Resource
import com.android.core.common.files.AssetUrlResolver
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.feature.attendance.FakeAttendanceRepository
import com.android.feature.attendance.TODAY
import com.android.feature.attendance.attendanceRecord
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.domain.usecase.CancelAttendanceSubmissionUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.navigation.AttendanceRoutes
import com.android.feature.attendance.silenceAndroidLog
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A declared day's page: the letter or the evidence behind it, and withdrawing an own filing (rule 80). */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceHistoryDetailCancelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAttendanceRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun TestScope.opened(date: String = TODAY) = AttendanceHistoryDetailViewModel(
        savedStateHandle = SavedStateHandle(mapOf(AttendanceRoutes.DATE_ARG to date)),
        getAttendanceRecordsUseCase = GetAttendanceRecordsUseCase(repository),
        getAttendanceConfigUseCase = GetAttendanceConfigUseCase(repository),
        cancelAttendanceSubmissionUseCase = CancelAttendanceSubmissionUseCase(repository),
        resolveAssetUrl = ResolveAssetUrlUseCase(object : AssetUrlResolver {
            override suspend fun resolve(reference: String): Resource<String> = Resource.Success("https://files.test/$reference")
        }),
        evidenceForDate = { emptyList() }
    ).also { advanceUntilIdle() }

    private fun ownSick(date: String = TODAY) = attendanceRecord(
        date = date,
        outcome = AttendanceOutcome.SICK,
        checkInAt = null,
        statusSource = StatusSource.SELF
    ).copy(evidenceKey = "core/attendance/ab/surat.pdf")

    @Test
    fun `an own filing shows its evidence and may be withdrawn while its date has not passed`() = runTest {
        repository.historyAnswer = { Resource.Success(listOf(ownSick())) }

        val detail = opened().uiState.value.detail!!

        assertEquals("https://files.test/core/attendance/ab/surat.pdf", detail.evidence)
        assertTrue(detail.isEvidencePdf)
        assertTrue(detail.canCancel)
    }

    @Test
    fun `a letter's day names its letter and cannot be withdrawn`() = runTest {
        repository.historyAnswer = {
            Resource.Success(
                listOf(
                    attendanceRecord(
                        outcome = AttendanceOutcome.OFFICIAL_DUTY,
                        checkInAt = null,
                        statusSource = StatusSource.LETTER,
                        letterNumber = "ST/041/IX/2026"
                    )
                )
            )
        }

        val detail = opened().uiState.value.detail!!

        assertEquals("ST/041/IX/2026", detail.letterNumber)
        assertFalse(detail.canCancel)
    }

    @Test
    fun `Batalkan withdraws the date and closes the page`() = runTest {
        repository.historyAnswer = { Resource.Success(listOf(ownSick())) }
        val vm = opened()
        val effects = mutableListOf<AttendanceHistoryDetailEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effect.toList(effects) }

        vm.requestCancel()
        assertTrue(vm.uiState.value.isConfirmingCancel)
        vm.confirmCancel()
        advanceUntilIdle()

        assertEquals(listOf(TODAY), repository.cancelledDates)
        assertEquals(listOf(AttendanceHistoryDetailEffect.Cancelled), effects)
        assertFalse(vm.uiState.value.isConfirmingCancel)
    }

    @Test
    fun `a refused withdrawal says why and keeps the page`() = runTest {
        repository.historyAnswer = { Resource.Success(listOf(ownSick())) }
        repository.cancelAnswer = { Resource.Error("Tanggal sudah lewat. (E-170057)") }
        val vm = opened()

        vm.requestCancel()
        vm.confirmCancel()
        advanceUntilIdle()

        assertEquals("Tanggal sudah lewat. (E-170057)", vm.uiState.value.cancelError)
        assertFalse(vm.uiState.value.isCancelling)
    }
}
