package com.android.feature.cbt.ui.examdetail

import com.android.core.common.Resource
import com.android.feature.cbt.FakeCbtRepository
import com.android.feature.cbt.attemptStart
import com.android.feature.cbt.data.local.CbtDevicePreferences
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.ExamAttemptStart
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.domain.model.DebugSetting
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegritySignal
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import com.android.feature.cbt.domain.usecase.StartExamAttemptUseCase
import com.android.feature.cbt.errorBody
import com.android.feature.cbt.examDetail
import com.android.feature.cbt.record
import com.android.feature.cbt.silenceAndroidLog
import com.android.feature.cbt.startRefusal
import com.android.feature.cbt.util.ExamLocation
import com.android.feature.cbt.util.ExamStartIntegrityGate
import com.android.feature.cbt.ui.components.ExamLocationAccess
import com.android.feature.cbt.util.LocationService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The exam page: what CTA it offers, and the one path from there into an attempt.
 *
 * The interesting half is the start path, which this screen shares with the passcode screen by
 * construction — both go through `ExamStartIntegrityGate` — so the two ways into an attempt cannot
 * drift apart. `ExamStartViewModelTest` asserts the same pairs on the other side.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamDetailViewModelTest {

    private val repository = FakeCbtRepository()
    private val devicePreferences = mockk<CbtDevicePreferences>()
    private val locationService = mockk<LocationService>()
    private val integrityGate = mockk<ExamStartIntegrityGate>()

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(StandardTestDispatcher())
        coEvery { devicePreferences.getOrCreateDeviceId() } returns "device-1"
        coEvery { locationService.getStartLocation() } returns ExamLocation(-0.5, 117.1)
        coEvery { integrityGate.clear(any(), any(), any()) } returns cleared()
        coEvery { integrityGate.clearOnDevice(any()) } returns cleared(token = null)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun cleared(token: String? = "token-1", signals: List<String> = emptyList()) =
        ExamStartIntegrityGate.Clearance.Cleared(signals = signals, integrityToken = token)

    private fun viewModel() = ExamDetailViewModel(
        getExamDetail = GetExamDetailUseCase(repository),
        startExamAttempt = StartExamAttemptUseCase(repository),
        devicePreferences = devicePreferences,
        locationService = locationService,
        integrityGate = integrityGate,
    )

    /** What Core answers a start sent without the code an exam needs, through the real mapper. */
    private fun passcodeRefusal(): Resource.Error<ExamAttemptStart> =
        CbtErrors.attemptStartError(400, errorBody("E-310017", field = "passcode"))

    private fun started(
        displayStatus: ExamDisplayStatus = ExamDisplayStatus.ONGOING,
        attemptStatus: ExamAttemptStatus? = null,
        attemptId: String? = null,
    ) = viewModel().also { it.start("exam-1", displayStatus, attemptStatus, attemptId) }

    // ---- the CTA table, on the state alone -------------------------------------------------------

    private fun state(
        displayStatus: ExamDisplayStatus,
        attemptStatus: ExamAttemptStatus?,
        exam: ExamDetail? = examDetail(),
    ) = ExamDetailUiState(
        isLoading = false,
        exam = exam,
        displayStatus = displayStatus,
        attemptStatus = attemptStatus,
    )

    @Test
    fun `an exam that has not loaded yet offers nothing and explains nothing`() {
        val loading = state(ExamDisplayStatus.ONGOING, null, exam = null)

        assertNull(loading.primaryAction)
        assertNull("there is nothing to explain about an exam not on screen", loading.blockedMessage)
    }

    @Test
    fun `an ongoing exam with no attempt offers a start`() {
        assertEquals(ExamDetailAction.START, state(ExamDisplayStatus.ONGOING, null).primaryAction)
    }

    @Test
    fun `an in-progress attempt offers a resume`() {
        assertEquals(
            ExamDetailAction.RESUME,
            state(ExamDisplayStatus.ONGOING, ExamAttemptStatus.IN_PROGRESS).primaryAction,
        )
    }

    /**
     * The row worth naming. The backend never auto-transitions a stuck attempt once the window
     * closes — it only stops accepting new answers — so an IN_PROGRESS attempt on a FINISHED exam
     * means the student ran out of time without submitting. Offering RESUME there would open a
     * runner whose every autosave is refused.
     */
    @Test
    fun `an in-progress attempt on a finished exam offers nothing, and says why`() {
        val stuck = state(ExamDisplayStatus.FINISHED, ExamAttemptStatus.IN_PROGRESS)

        assertNull(stuck.primaryAction)
        assertEquals(
            "Waktu pengerjaan ujian ini sudah berakhir sebelum kamu menyelesaikannya.",
            stuck.blockedMessage,
        )
    }

    @Test
    fun `a finished attempt offers its result, whatever the exam's own status says`() {
        listOf(ExamAttemptStatus.SUBMITTED, ExamAttemptStatus.GRADED, ExamAttemptStatus.LOCKED)
            .forEach { attemptStatus ->
                ExamDisplayStatus.entries.forEach { displayStatus ->
                    assertEquals(
                        "$attemptStatus on $displayStatus",
                        ExamDetailAction.VIEW_RESULT,
                        state(displayStatus, attemptStatus).primaryAction,
                    )
                }
            }
    }

    @Test
    fun `the proof is offered for a handed-in attempt only`() {
        fun proof(status: ExamAttemptStatus?, attemptId: String? = "attempt-1", exam: ExamDetail? = examDetail()) =
            state(ExamDisplayStatus.FINISHED, status, exam = exam).copy(attemptId = attemptId).proofAvailable

        assertTrue(proof(ExamAttemptStatus.SUBMITTED))
        assertTrue(proof(ExamAttemptStatus.GRADED))
        assertFalse(proof(ExamAttemptStatus.IN_PROGRESS))
        assertFalse(proof(ExamAttemptStatus.LOCKED))
        assertFalse(proof(null))
        assertFalse(proof(ExamAttemptStatus.SUBMITTED, attemptId = null))
        assertFalse(proof(ExamAttemptStatus.SUBMITTED, exam = null))
    }

    @Test
    fun `viewing the proof sends the attempt to the proof screen`() = runTest {
        val vm = started(ExamDisplayStatus.FINISHED, ExamAttemptStatus.SUBMITTED, "attempt-1")
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onViewProof()
        advanceUntilIdle()

        assertEquals(listOf<ExamDetailEffect>(ExamDetailEffect.NavigateToProof("exam-1", "attempt-1")), effects)
    }

    @Test
    fun `an attempt still in progress has no proof to view`() = runTest {
        val vm = started(ExamDisplayStatus.ONGOING, ExamAttemptStatus.IN_PROGRESS, "attempt-1")
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onViewProof()
        advanceUntilIdle()

        assertTrue(effects.isEmpty())
    }

    @Test
    fun `an exam not yet open offers nothing and names the reason`() {
        assertNull(state(ExamDisplayStatus.SCHEDULED, null).primaryAction)
        assertEquals(
            "Ujian ini belum bisa dikerjakan sebelum jadwalnya dimulai.",
            state(ExamDisplayStatus.SCHEDULED, null).blockedMessage,
        )

        assertNull(state(ExamDisplayStatus.FINISHED, null).primaryAction)
        assertEquals(
            "Waktu pengerjaan ujian ini sudah berakhir.",
            state(ExamDisplayStatus.FINISHED, null).blockedMessage,
        )

        assertNull(state(ExamDisplayStatus.NOT_STARTED, null).primaryAction)
        assertEquals("Ujian ini belum bisa dibuka.", state(ExamDisplayStatus.NOT_STARTED, null).blockedMessage)
    }

    @Test
    fun `an exam with a CTA has nothing to explain`() {
        assertNull(state(ExamDisplayStatus.ONGOING, null).blockedMessage)
        assertNull(state(ExamDisplayStatus.ONGOING, ExamAttemptStatus.IN_PROGRESS).blockedMessage)
    }

    // ---- loading -----------------------------------------------------------------------------------

    @Test
    fun `the exam is read once however many times the screen starts it`() = runTest {
        val vm = started()
        vm.start("exam-1", ExamDisplayStatus.ONGOING, null, null)
        advanceUntilIdle()

        assertEquals(listOf("exam-1"), repository.examDetailCalls)
    }

    @Test
    fun `the nav args drive the CTA before the fetch lands`() = runTest {
        repository.examDetailInFlight = CompletableDeferred()

        val vm = started(ExamDisplayStatus.ONGOING, ExamAttemptStatus.IN_PROGRESS, "attempt-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)
        assertEquals(ExamAttemptStatus.IN_PROGRESS, vm.uiState.value.attemptStatus)
        assertEquals("attempt-1", vm.uiState.value.attemptId)
        assertNull("no exam, so no CTA yet", vm.uiState.value.primaryAction)
    }

    /**
     * The nav arg is the list's snapshot, taken whenever that screen last loaded; `displayStatus` is
     * recomputed server-side against the clock, so the fetched exam's is the one the CTA follows.
     */
    @Test
    fun `the fetched status overwrites the one the list handed over`() = runTest {
        repository.examDetailAnswer = {
            Resource.Success(examDetail(displayStatus = ExamDisplayStatus.FINISHED))
        }

        val vm = started(displayStatus = ExamDisplayStatus.ONGOING)
        advanceUntilIdle()

        assertEquals(ExamDisplayStatus.FINISHED, vm.uiState.value.displayStatus)
        assertNull(vm.uiState.value.primaryAction)
    }

    @Test
    fun `a first load that fails leaves an error and no exam`() = runTest {
        repository.examDetailAnswer = { Resource.Error(CbtErrors.EXAM_NOT_FOUND) }

        val vm = started()
        advanceUntilIdle()

        assertEquals(CbtErrors.EXAM_NOT_FOUND, vm.uiState.value.error)
        assertNull(vm.uiState.value.exam)
        assertFalse(vm.uiState.value.isLoading)
    }

    /** A failed pull-to-refresh must not replace an exam already on screen with an error state. */
    @Test
    fun `a failed refresh leaves the loaded exam and its clean error slot alone`() = runTest {
        val vm = started()
        advanceUntilIdle()
        assertEquals("exam-1", vm.uiState.value.exam?.id)

        repository.examDetailAnswer = { Resource.Error("Masalah koneksi internet") }
        vm.refresh()
        advanceUntilIdle()

        assertEquals("exam-1", vm.uiState.value.exam?.id)
        assertNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.refreshing)
    }

    @Test
    fun `a refresh shows the pull-to-refresh spinner rather than the full-screen one`() = runTest {
        val vm = started()
        advanceUntilIdle()

        repository.examDetailInFlight = CompletableDeferred()
        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.refreshing)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `retry re-reads the exam`() = runTest {
        repository.examDetailAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = started()
        advanceUntilIdle()

        repository.examDetailAnswer = { Resource.Success(examDetail()) }
        vm.retry()
        advanceUntilIdle()

        assertEquals(2, repository.examDetailCalls.size)
        assertNull(vm.uiState.value.error)
    }

    // ---- what the CTA does -------------------------------------------------------------------------

    @Test
    fun `a passcode exam hands off to the passcode screen instead of starting`() = runTest {
        repository.examDetailAnswer = {
            Resource.Success(examDetail(requiresPasscode = true, requireLocation = true, enforceIntegrity = true))
        }
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(
            listOf(
                ExamDetailEffect.NavigateToPasscode(
                    "exam-1",
                    requireLocation = true,
                    enforceIntegrity = true,
                    resume = false,
                ),
            ),
            effects,
        )
        assertTrue("the attempt is not started from here", repository.startCalls.isEmpty())
    }

    @Test
    fun `an exam with no passcode starts the attempt directly`() = runTest {
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
        assertEquals(listOf(ExamDetailEffect.NavigateToRunner("exam-1", "attempt-1")), effects)
        assertFalse(vm.uiState.value.starting)
    }

    /**
     * Core checks the code on every start call, and a resume is one (SG-480), so a resume sent
     * without the code is refused as a wrong one before the student has typed anything.
     */
    @Test
    fun `a resume on a passcode exam asks for the code first, as a start does`() = runTest {
        repository.examDetailAnswer = {
            Resource.Success(examDetail(requiresPasscode = true, requireLocation = true, enforceIntegrity = true))
        }
        val vm = started(attemptStatus = ExamAttemptStatus.IN_PROGRESS, attemptId = "attempt-1")
        val effects = record(vm.effect)
        advanceUntilIdle()
        assertEquals(ExamDetailAction.RESUME, vm.uiState.value.primaryAction)

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(
            listOf(
                ExamDetailEffect.NavigateToPasscode(
                    "exam-1",
                    requireLocation = true,
                    enforceIntegrity = true,
                    resume = true,
                ),
            ),
            effects,
        )
        assertTrue("the attempt is not resumed from here without the code", repository.startCalls.isEmpty())
        assertFalse(vm.uiState.value.starting)
    }

    @Test
    fun `a resume on an exam with no passcode goes straight back into the attempt`() = runTest {
        val vm = started(attemptStatus = ExamAttemptStatus.IN_PROGRESS, attemptId = "attempt-1")
        val effects = record(vm.effect)
        advanceUntilIdle()
        assertEquals(ExamDetailAction.RESUME, vm.uiState.value.primaryAction)

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
        assertNull(repository.startCalls.single().passcode)
        assertEquals(listOf(ExamDetailEffect.NavigateToRunner("exam-1", "attempt-1")), effects)
    }

    /** The exam on screen can predate the code the proctor set; Core's refusal is what says so. */
    @Test
    fun `a start refused for its missing code goes to the code screen instead of showing the error`() =
        runTest {
            repository.startAnswer = { passcodeRefusal() }
            val vm = started()
            val effects = record(vm.effect)
            advanceUntilIdle()

            vm.onPrimaryAction()
            advanceUntilIdle()

            assertEquals(1, repository.startCalls.size)
            assertEquals(
                listOf(
                    ExamDetailEffect.NavigateToPasscode(
                        "exam-1",
                        requireLocation = false,
                        enforceIntegrity = false,
                        resume = false,
                    ),
                ),
                effects,
            )
            assertNull(vm.uiState.value.startError)
            assertFalse(vm.uiState.value.starting)
        }

    @Test
    fun `a resume refused for its missing code goes to the code screen as a resume`() = runTest {
        repository.startAnswer = { passcodeRefusal() }
        val vm = started(attemptStatus = ExamAttemptStatus.IN_PROGRESS, attemptId = "attempt-1")
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(
            listOf(
                ExamDetailEffect.NavigateToPasscode(
                    "exam-1",
                    requireLocation = false,
                    enforceIntegrity = false,
                    resume = true,
                ),
            ),
            effects,
        )
        assertNull(vm.uiState.value.startError)
    }

    /** The refresh can still carry the exam from before the proctor set the code. */
    @Test
    fun `after a refusal for the code the next tap goes straight to the code screen, a refresh between`() =
        runTest {
            repository.examDetailAnswer = { Resource.Success(examDetail(requireLocation = true)) }
            repository.startAnswer = { passcodeRefusal() }
            val vm = started()
            val effects = record(vm.effect)
            advanceUntilIdle()

            vm.onPrimaryAction()
            advanceUntilIdle()
            vm.refresh()
            advanceUntilIdle()
            assertFalse("the refreshed exam still says no code", vm.uiState.value.exam!!.requiresPasscode)
            vm.onPrimaryAction()
            advanceUntilIdle()

            assertEquals(2, effects.filterIsInstance<ExamDetailEffect.NavigateToPasscode>().size)
            assertEquals("no second start that can only be refused again", 1, repository.startCalls.size)
            coVerify(exactly = 1) { devicePreferences.getOrCreateDeviceId() }
            coVerify(exactly = 1) { locationService.getStartLocation() }
            coVerify(exactly = 1) { integrityGate.clear(any(), any(), any()) }
        }

    /** The screen navigates single top, which folds the second tap into the first only if they match. */
    @Test
    fun `a double tap on a passcode exam asks for the same code screen twice and starts nothing`() = runTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(requiresPasscode = true)) }
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(2, effects.size)
        assertEquals(effects[0], effects[1])
        assertTrue(repository.startCalls.isEmpty())
    }

    /** A server that sends no registry code still names the field, which is what reads as "Kode akses salah". */
    @Test
    fun `a refusal on the passcode field with no registry code goes to the code screen too`() = runTest {
        val noCode = """
            { "success": false, "message": "Bad Request",
              "errors": [ { "field": "passcode", "message": "Kode akses salah" } ], "result": null }
        """.trimIndent()
        repository.startAnswer = { CbtErrors.attemptStartError(400, noCode) }
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(1, effects.filterIsInstance<ExamDetailEffect.NavigateToPasscode>().size)
        assertNull(vm.uiState.value.startError)
        vm.onPrimaryAction()
        advanceUntilIdle()
        assertEquals("the exam is taken to need a code from now on", 1, repository.startCalls.size)
    }

    @Test
    fun `another refusal on the passcode field is shown here and the next tap starts again`() = runTest {
        // Only E-310017 says the exam needs a code; any other code on the field is not taken for it.
        repository.startAnswer = { CbtErrors.attemptStartError(400, errorBody("E-310099", field = "passcode")) }
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()
        assertEquals("${CbtErrors.WRONG_PASSCODE} (E-310099)", vm.uiState.value.startError)
        vm.onPrimaryAction()
        advanceUntilIdle()

        assertTrue(effects.isEmpty())
        assertEquals("the exam is not taken to need a code", 2, repository.startCalls.size)
    }

    @Test
    fun `going to the code screen clears what the last start left on the page`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
            listOf(
                ExamIntegrityFinding(
                    ExamIntegritySignal.DEBUGGING,
                    detail = "adb",
                    debugSettings = setOf(DebugSetting.USB_DEBUGGING),
                ),
            ),
        )
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()
        vm.onPrimaryAction()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.integrityRecheckable)
        assertTrue(vm.uiState.value.integrityOpensDeveloperOptions)

        repository.examDetailAnswer = { Resource.Success(examDetail(requiresPasscode = true)) }
        vm.refresh()
        advanceUntilIdle()
        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(1, effects.filterIsInstance<ExamDetailEffect.NavigateToPasscode>().size)
        assertNull(vm.uiState.value.startError)
        assertFalse(vm.uiState.value.integrityRecheckable)
        assertFalse(vm.uiState.value.integrityOpensDeveloperOptions)
    }

    @Test
    fun `viewing a result carries whether the attempt was locked`() = runTest {
        val vm = started(attemptStatus = ExamAttemptStatus.LOCKED, attemptId = "attempt-7")
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(
            listOf(ExamDetailEffect.NavigateToResult("exam-1", "attempt-7", locked = true)),
            effects,
        )
    }

    @Test
    fun `an exam with no CTA does nothing at all when the action is invoked`() = runTest {
        repository.examDetailAnswer = {
            Resource.Success(examDetail(displayStatus = ExamDisplayStatus.SCHEDULED))
        }
        val vm = started(displayStatus = ExamDisplayStatus.SCHEDULED)
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertTrue(effects.isEmpty())
        assertTrue(repository.startCalls.isEmpty())
    }

    @Test
    fun `two taps on start issue one attempt`() = runTest {
        val vm = started()
        advanceUntilIdle()

        vm.onPrimaryAction()
        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
    }

    // ---- the required location (SG-502) ----------------------------------------------------------

    @Test
    fun `a location-gated exam sends the fix it gets`() = runTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(requireLocation = true)) }
        val vm = started()
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        coVerify(exactly = 1) { locationService.getStartLocation() }
        assertEquals(-0.5, repository.startCalls.single().latitude!!, 0.0001)
        assertEquals(117.1, repository.startCalls.single().longitude!!, 0.0001)
    }

    /** Core refuses a location-required start without coordinates (E-310053), so none is sent. */
    @Test
    fun `no fix means no start, and the student is told why`() = runTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(requireLocation = true)) }
        coEvery { locationService.getStartLocation() } returns null
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertTrue(repository.startCalls.isEmpty())
        assertTrue(effects.isEmpty())
        assertFalse(vm.uiState.value.starting)
        assertEquals(CbtErrors.LOCATION_UNAVAILABLE, vm.uiState.value.startError)
    }

    @Test
    fun `a location change clears only the no-fix message, not an integrity refusal`() = runTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(requireLocation = true)) }
        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
            listOf(
                ExamIntegrityFinding(
                    ExamIntegritySignal.DEBUGGING,
                    detail = "adb",
                    debugSettings = setOf(DebugSetting.USB_DEBUGGING),
                ),
            ),
        )
        val vm = started()
        advanceUntilIdle()
        vm.onPrimaryAction()
        advanceUntilIdle()
        val refusal = vm.uiState.value.startError

        vm.onLocationAccessChange(ExamLocationAccess.SERVICE_OFF)

        assertEquals(refusal, vm.uiState.value.startError)
        assertTrue(vm.uiState.value.integrityRecheckable)

        coEvery { locationService.getStartLocation() } returns null
        coEvery { integrityGate.clear(any(), any(), any()) } returns cleared()
        vm.onLocationAccessChange(ExamLocationAccess.READY)
        vm.onPrimaryAction()
        advanceUntilIdle()
        assertEquals(CbtErrors.LOCATION_UNAVAILABLE, vm.uiState.value.startError)

        vm.onLocationAccessChange(ExamLocationAccess.SERVICE_OFF)
        assertNull(vm.uiState.value.startError)
    }

    @Test
    fun `location off or not allowed keeps the start disabled and sends nothing`() = runTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(requireLocation = true)) }
        val vm = started()
        advanceUntilIdle()

        for (access in listOf(ExamLocationAccess.SERVICE_OFF, ExamLocationAccess.PERMISSION_MISSING)) {
            vm.onLocationAccessChange(access)
            assertEquals(access, vm.uiState.value.locationBlock)
            assertFalse(vm.uiState.value.primaryActionEnabled)

            vm.onPrimaryAction()
            advanceUntilIdle()
        }

        assertTrue(repository.startCalls.isEmpty())
        coVerify(exactly = 0) { locationService.getStartLocation() }

        vm.onLocationAccessChange(ExamLocationAccess.READY)
        assertNull(vm.uiState.value.locationBlock)
        assertTrue(vm.uiState.value.primaryActionEnabled)
    }

    @Test
    fun `an exam that does not ask for a location ignores the location state and never looks one up`() = runTest {
        val vm = started()
        advanceUntilIdle()

        vm.onLocationAccessChange(ExamLocationAccess.SERVICE_OFF)
        assertNull(vm.uiState.value.locationBlock)
        vm.onPrimaryAction()
        advanceUntilIdle()

        coVerify(exactly = 0) { locationService.getStartLocation() }
        assertNull(repository.startCalls.single().latitude)
    }

    // ---- the device-integrity gate ---------------------------------------------------------------

    @Test
    fun `a blocked start never reaches the server and joins every finding it was given`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
            listOf(
                ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING),
                ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY),
            ),
        )
        val vm = started()
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertTrue(repository.startCalls.isEmpty())
        assertEquals(
            ExamIntegritySignal.DEBUGGING.message + "\n\n" + ExamIntegritySignal.EXTERNAL_DISPLAY.message,
            vm.uiState.value.startError,
        )
        assertFalse(vm.uiState.value.starting)
    }

    @Test
    fun `debugging left on names the setting and offers to open developer options`() = runTest {
        val wireless = ExamIntegrityFinding(
            ExamIntegritySignal.DEBUGGING,
            detail = "adb_wifi",
            debugSettings = setOf(DebugSetting.WIRELESS_DEBUGGING),
        )
        coEvery { integrityGate.clear(any(), any(), any()) } returns
            ExamStartIntegrityGate.Clearance.Blocked(listOf(wireless))
        val vm = started()
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(wireless.message, vm.uiState.value.startError)
        assertTrue(vm.uiState.value.integrityOpensDeveloperOptions)
    }

    /**
     * "Cek ulang" is offered only when *every* finding is one the student can act on. One rooted
     * device among two recoverable findings makes the whole refusal terminal for that device, and a
     * retry button there could only fail again.
     */
    @Test
    fun `a recheck is offered only when every finding is recoverable`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
            listOf(ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING)),
        )
        val recoverable = started()
        advanceUntilIdle()
        recoverable.onPrimaryAction()
        advanceUntilIdle()
        assertTrue(recoverable.uiState.value.integrityRecheckable)

        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
            listOf(
                ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING),
                ExamIntegrityFinding(ExamIntegritySignal.ROOT),
            ),
        )
        val terminal = started()
        advanceUntilIdle()
        terminal.onPrimaryAction()
        advanceUntilIdle()
        assertFalse(terminal.uiState.value.integrityRecheckable)
    }

    /**
     * "Cek ulang" checks the device again before the code screen, which runs the whole check with the
     * code. The Play Integrity token is single-use, so none is asked for a check that sends no start.
     */
    @Test
    fun `a recheck on a passcode exam checks only the device and stays on the page while it fails`() =
        runTest {
            coEvery { integrityGate.clearOnDevice(any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
                listOf(ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING)),
            )
            repository.examDetailAnswer = {
                Resource.Success(examDetail(requiresPasscode = true, requireLocation = true, enforceIntegrity = true))
            }
            val vm = started()
            val effects = record(vm.effect)
            advanceUntilIdle()

            vm.recheckIntegrity()
            advanceUntilIdle()

            coVerify(exactly = 1) { integrityGate.clearOnDevice(true) }
            assertTrue(effects.isEmpty())
            assertTrue(vm.uiState.value.integrityRecheckable)
            assertEquals(ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING).message, vm.uiState.value.startError)

            coEvery { integrityGate.clearOnDevice(any()) } returns cleared(token = null)
            vm.recheckIntegrity()
            advanceUntilIdle()

            coVerify(exactly = 2) { integrityGate.clearOnDevice(true) }
            coVerify(exactly = 0) { integrityGate.clear(any(), any(), any()) }
            assertEquals(
                listOf(
                    ExamDetailEffect.NavigateToPasscode(
                        "exam-1",
                        requireLocation = true,
                        enforceIntegrity = true,
                        resume = false,
                    ),
                ),
                effects,
            )
            assertTrue("the code screen sends the start, with the code", repository.startCalls.isEmpty())
            assertNull(vm.uiState.value.startError)
            assertFalse(vm.uiState.value.starting)
            coVerify(exactly = 0) { locationService.getStartLocation() }
            coVerify(exactly = 0) { devicePreferences.getOrCreateDeviceId() }
        }

    @Test
    fun `a recheck re-runs the whole start path with a fresh check`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
            listOf(ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING)),
        )
        val vm = started()
        advanceUntilIdle()
        vm.onPrimaryAction()
        advanceUntilIdle()

        coEvery { integrityGate.clear(any(), any(), any()) } returns cleared()
        vm.recheckIntegrity()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
        assertFalse(vm.uiState.value.integrityRecheckable)
        assertNull(vm.uiState.value.startError)
    }

    @Test
    fun `the gate's own evidence rides along with the start`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returns
            cleared(token = "fresh-token", signals = listOf("DEBUGGING"))
        val vm = started()
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals("fresh-token", repository.startCalls.single().integrityToken)
        assertEquals(listOf("DEBUGGING"), repository.startCalls.single().integritySignals)
        assertEquals("device-1", repository.startCalls.single().deviceId)
    }

    @Test
    fun `the gate is told whether this exam actually enforces integrity`() = runTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
        val vm = started()
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        coVerify { integrityGate.clear("exam-1", "device-1", true) }
    }

    // ---- the Play Integrity token retry ------------------------------------------------------------

    /**
     * A token is single-use — Play Integrity clears the verdicts of a token decoded twice — so the
     * second attempt has to carry a freshly minted one, which is what re-running the gate produces.
     */
    @Test
    fun `a rejected token is retried once with a freshly minted one`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returnsMany
            listOf(cleared(token = "stale-token"), cleared(token = "fresh-token"))
        repository.startAnswer = { call ->
            if (call == 1) startRefusal(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE) else Resource.Success(attemptStart())
        }
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(listOf("stale-token", "fresh-token"), repository.startCalls.map { it.integrityToken })
        assertEquals(listOf(ExamDetailEffect.NavigateToRunner("exam-1", "attempt-1")), effects)
        assertNull(vm.uiState.value.startError)
    }

    @Test
    fun `a token refusal under the legacy code prefix is retried as well`() = runTest {
        repository.startAnswer = { call ->
            if (call == 1) startRefusal("CR-310049") else Resource.Success(attemptStart())
        }
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(2, repository.startCalls.size)
        assertEquals(listOf(ExamDetailEffect.NavigateToRunner("exam-1", "attempt-1")), effects)
    }

    @Test
    fun `the retry is once only, so a server stuck on that code cannot loop`() = runTest {
        val refusal = startRefusal(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE)
        repository.startAnswer = { refusal }
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(2, repository.startCalls.size)
        assertEquals(
            "${CbtErrors.INTEGRITY_TOKEN_INVALID} (${CbtErrors.INTEGRITY_TOKEN_INVALID_CODE})",
            vm.uiState.value.startError,
        )
        assertFalse(vm.uiState.value.starting)
        assertTrue("no attempt was entered", effects.isEmpty())
    }

    @Test
    fun `a retry whose fresh check comes back blocked surfaces the original refusal`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returnsMany listOf(
            cleared(),
            ExamStartIntegrityGate.Clearance.Blocked(listOf(ExamIntegrityFinding(ExamIntegritySignal.ROOT))),
        )
        val refusal = startRefusal(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE)
        repository.startAnswer = { refusal }
        val vm = started()
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
        assertEquals(refusal.message, vm.uiState.value.startError)
        assertFalse(vm.uiState.value.starting)
    }

    @Test
    fun `the token message without its code is not retried, since the retry reads the code`() = runTest {
        repository.startAnswer = { Resource.Error(CbtErrors.INTEGRITY_TOKEN_INVALID) }
        val vm = started()
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
        assertEquals(CbtErrors.INTEGRITY_TOKEN_INVALID, vm.uiState.value.startError)
    }

    @Test
    fun `another integrity refusal is not retried`() = runTest {
        val refusal = startRefusal(CbtErrors.INTEGRITY_DEVICE_UNTRUSTED_CODE, httpStatus = 403)
        repository.startAnswer = { refusal }
        val vm = started()
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
        assertEquals(refusal.message, vm.uiState.value.startError)
    }

    @Test
    fun `a start refused for any other reason is shown as it arrived`() = runTest {
        repository.startAnswer = { Resource.Error(CbtErrors.DEVICE_CONFLICT) }
        val vm = started()
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
        assertEquals(CbtErrors.DEVICE_CONFLICT, vm.uiState.value.startError)
    }

    @Test
    fun `a device id the phone cannot save stops the start with a message`() = runTest {
        coEvery { devicePreferences.getOrCreateDeviceId() } returns null
        repository.examDetailAnswer = { Resource.Success(examDetail(requireLocation = true)) }
        val vm = started()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onPrimaryAction()
        advanceUntilIdle()

        assertTrue(repository.startCalls.isEmpty())
        coVerify(exactly = 0) { locationService.getStartLocation() }
        coVerify(exactly = 0) { integrityGate.clear(any(), any(), any()) }
        assertFalse(vm.uiState.value.starting)
        assertEquals(CbtErrors.DEVICE_ID_UNAVAILABLE, vm.uiState.value.startError)
        assertTrue("no attempt was entered", effects.isEmpty())
    }
}
