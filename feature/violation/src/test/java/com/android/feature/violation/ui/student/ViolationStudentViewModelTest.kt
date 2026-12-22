package com.android.feature.violation.ui.student

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.time.SchoolTimeZone
import com.android.feature.violation.domain.model.AchievementOption
import com.android.feature.violation.domain.model.NewPointReduction
import com.android.feature.violation.domain.model.StudentPointsDetail
import com.android.feature.violation.domain.usecase.GetReductionAchievementOptionsUseCase
import com.android.feature.violation.domain.usecase.GetStudentPointsDetailUseCase
import com.android.feature.violation.domain.usecase.RecordPointReductionUseCase
import com.android.feature.violation.failure
import com.android.feature.violation.navigation.ViolationRoutes
import com.android.feature.violation.reduction
import com.android.feature.violation.studentDetail
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ViolationStudentViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val getDetail = mockk<GetStudentPointsDetailUseCase>()
    private val getOptions = mockk<GetReductionAchievementOptionsUseCase>()
    private val record = mockk<RecordPointReductionUseCase>()
    private val sent = mutableListOf<NewPointReduction>()
    private var keys = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        options(emptyList())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun loads(vararg details: StudentPointsDetail) {
        val queue = ArrayDeque(details.toList())
        every { getDetail("stu_1") } answers {
            val next = if (queue.size > 1) queue.removeFirst() else queue.first()
            flow {
                emit(Resource.Loading())
                emit(Resource.Success(next))
            }
        }
    }

    private fun loadFails(message: String, code: String?, refused: Boolean = false) {
        every { getDetail("stu_1") } returns flow {
            emit(Resource.Loading())
            emit(Resource.Error<StudentPointsDetail>(message = message, code = code, isRefused = refused))
        }
    }

    private fun options(list: List<AchievementOption>) {
        every { getOptions("stu_1") } returns flow {
            emit(Resource.Loading())
            emit(Resource.Success(list))
        }
    }

    private fun records(vararg answers: Resource<Unit>) {
        val queue = ArrayDeque(answers.toList())
        every { record("stu_1", any()) } answers {
            sent += secondArg<NewPointReduction>()
            val next = queue.removeFirst()
            flow {
                emit(Resource.Loading())
                emit(next)
            }
        }
    }

    private val schoolTimeZone = SchoolTimeZone(school = { null })

    private fun viewModel() = ViolationStudentViewModel(
        savedStateHandle = SavedStateHandle(mapOf(ViolationRoutes.ARG_STUDENT_ID to "stu_1")),
        getDetail = getDetail,
        getAchievementOptions = getOptions,
        recordReduction = record,
        schoolTimeZone = schoolTimeZone,
        newIdempotencyKey = { "key-${++keys}" }
    )

    private fun TestScope.collectEffects(vm: ViolationStudentViewModel): List<ViolationStudentEffect> {
        val effects = mutableListOf<ViolationStudentEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effect.collect { effects += it } }
        return effects
    }

    private fun ViolationStudentViewModel.fill(points: String, reason: String = "Juara lomba") {
        openReduction()
        onPointsChange(points)
        onReasonChange(reason)
    }

    /** 23:30 WIB is the next day in Makassar: the reduction belongs on the day the school recorded it (SG-722). */
    @Test
    fun `a reduction lands on the school's day, in the school's own zone`() {
        schoolTimeZone.onSchoolZone("Asia/Jakarta")
        loads(studentDetail().copy(reductions = listOf(reduction("red_1", createdAt = "2026-12-16T16:30:00Z"))))

        val vm = viewModel()

        assertEquals(LocalDate.of(2026, 12, 16), vm.uiState.value.timeline.single().day)
    }

    @Test
    fun `Kurangi Poin cannot be opened at a total of zero`() {
        loads(studentDetail(points = 0))
        val vm = viewModel()

        assertFalse(vm.uiState.value.canReduce)
        vm.openReduction()

        assertFalse(vm.uiState.value.reduction.isVisible)
    }

    @Test
    fun `more points than the total is refused before anything is sent`() {
        loads(studentDetail(points = 10))
        records()
        val vm = viewModel()

        vm.fill(points = "11")
        vm.submitReduction()

        assertEquals("Poin pengurangan maksimal 10", vm.uiState.value.reduction.pointsError)
        verify(exactly = 0) { record(any(), any()) }
    }

    @Test
    fun `an empty reason is refused before anything is sent`() {
        loads(studentDetail(points = 10))
        records()
        val vm = viewModel()

        vm.fill(points = "5", reason = "   ")
        vm.submitReduction()

        assertEquals("Alasan wajib diisi", vm.uiState.value.reduction.reasonError)
        verify(exactly = 0) { record(any(), any()) }
    }

    @Test
    fun `a retry after a network error sends the same key and keeps the form`() = runTest {
        loads(studentDetail(points = 10), studentDetail(points = 5))
        records(
            Resource.Error(message = "Masalah koneksi internet", isOffline = true),
            Resource.Success(Unit)
        )
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.fill(points = "5")
        vm.submitReduction()
        runCurrent()

        val afterFailure = vm.uiState.value.reduction
        assertTrue(afterFailure.isVisible)
        assertFalse(afterFailure.isSaving)
        assertEquals("5", afterFailure.form.pointsText)
        assertTrue(effects.contains(ViolationStudentEffect.ShowToast("Masalah koneksi internet")))

        vm.submitReduction()
        runCurrent()

        assertEquals(listOf("key-1", "key-1"), sent.map { it.idempotencyKey })
        assertFalse(vm.uiState.value.reduction.isVisible)
    }

    @Test
    fun `an unanswered submission freezes the form and resends exactly what was sent`() {
        loads(studentDetail(points = 10), studentDetail(points = 0))
        records(
            Resource.Error(message = "Masalah koneksi internet", isOffline = true),
            Resource.Success(Unit)
        )
        val vm = viewModel()

        vm.fill(points = "10", reason = "Juara")
        vm.submitReduction()
        assertTrue(vm.uiState.value.reduction.isLocked)

        vm.onPointsChange("5")
        vm.onReasonChange("Lain")
        vm.onAchievementSelected("ach_1")
        assertEquals("10", vm.uiState.value.reduction.form.pointsText)

        vm.submitReduction()

        assertEquals(2, sent.size)
        assertEquals(sent[0], sent[1])
        assertFalse(vm.uiState.value.reduction.isVisible)
    }

    @Test
    fun `an unanswered resend is not refused locally when the first attempt already lowered the total`() {
        loads(studentDetail(points = 10))
        records(
            Resource.Error(message = "Masalah koneksi internet", isOffline = true),
            Resource.Success(Unit)
        )
        val vm = viewModel()
        vm.fill(points = "10")
        vm.submitReduction()

        loads(studentDetail(points = 0))
        vm.load()
        vm.submitReduction()

        assertEquals(2, sent.size)
    }

    @Test
    fun `closing an unanswered form reloads the total and marks the ranking stale`() = runTest {
        loads(studentDetail(points = 10), studentDetail(points = 0))
        records(Resource.Error(message = "Masalah koneksi internet", isOffline = true))
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.fill(points = "10")
        vm.submitReduction()
        vm.dismissReduction()
        runCurrent()

        assertFalse(vm.uiState.value.reduction.isVisible)
        assertEquals(0, vm.uiState.value.detail!!.student.points)
        assertTrue(effects.contains(ViolationStudentEffect.PointsAreStale))
        assertFalse(vm.uiState.value.canReduce)
    }

    @Test
    fun `a clear refusal lets the user correct the form and sends it under a new key`() {
        loads(studentDetail(points = 10), studentDetail(points = 3))
        records(
            Resource.Error(message = "Pengurangan poin melebihi total poin siswa saat ini (3 poin)", code = "E-540011"),
            Resource.Success(Unit)
        )
        val vm = viewModel()

        vm.fill(points = "5")
        vm.submitReduction()
        assertFalse(vm.uiState.value.reduction.isLocked)
        vm.onPointsChange("3")
        vm.submitReduction()

        assertEquals(listOf(5, 3), sent.map { it.points })
        assertEquals(listOf("key-1", "key-2"), sent.map { it.idempotencyKey })
    }

    @Test
    fun `each opening of the form gets a new key`() {
        loads(studentDetail(points = 10))
        records(Resource.Success(Unit), Resource.Success(Unit))
        val vm = viewModel()

        vm.fill(points = "1")
        vm.submitReduction()
        vm.fill(points = "1")
        vm.dismissReduction()
        vm.fill(points = "1")
        vm.submitReduction()

        assertEquals(listOf("key-1", "key-3"), sent.map { it.idempotencyKey })
    }

    @Test
    fun `after saving the form closes, the history reloads and the ranking is told to refresh`() = runTest {
        loads(studentDetail(points = 10), studentDetail(points = 5))
        records(Resource.Success(Unit))
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.fill(points = "5")
        vm.submitReduction()
        runCurrent()

        assertFalse(vm.uiState.value.reduction.isVisible)
        assertEquals(5, vm.uiState.value.detail!!.student.points)
        assertEquals(
            listOf(
                ViolationStudentEffect.ShowSuccess("Pengurangan poin berhasil dicatat"),
                ViolationStudentEffect.PointsAreStale
            ),
            effects
        )
        verify(exactly = 2) { getDetail("stu_1") }
    }

    @Test
    fun `an empty achievement list hides the picker and links nothing`() {
        loads(studentDetail(points = 10))
        records(Resource.Success(Unit))
        val vm = viewModel()

        vm.fill(points = "5")
        vm.onAchievementSelected("ach_stale")
        assertFalse(vm.uiState.value.reduction.showsAchievementPicker)
        vm.submitReduction()

        assertNull(sent.single().achievementId)
    }

    @Test
    fun `a picked achievement is sent while the list offers it`() {
        loads(studentDetail(points = 10))
        options(listOf(AchievementOption("ach_1", "Lomba Debat", null)))
        records(Resource.Success(Unit))
        val vm = viewModel()

        vm.fill(points = "5")
        vm.onAchievementSelected("ach_1")
        assertEquals("Lomba Debat", vm.uiState.value.reduction.selectedAchievementName)
        vm.submitReduction()

        assertEquals("ach_1", sent.single().achievementId)
    }

    @Test
    fun `a failed achievement list still sends the pick, since Core re-checks it`() {
        loads(studentDetail(points = 10))
        every { getOptions("stu_1") } returns flow {
            emit(Resource.Loading())
            emit(failure<List<AchievementOption>>("Gagal"))
        }
        records(Resource.Success(Unit))
        val vm = viewModel()

        vm.fill(points = "5")
        vm.onAchievementSelected("ach_1")
        assertFalse(vm.uiState.value.reduction.showsAchievementPicker)
        vm.submitReduction()

        assertEquals("ach_1", sent.single().achievementId)
    }

    @Test
    fun `Core refusing a reduction over the total shows its message under points and reloads the total`() = runTest {
        loads(studentDetail(points = 10), studentDetail(points = 3))
        val message = "Pengurangan poin melebihi total poin siswa saat ini (3 poin)"
        records(
            Resource.Error(
                message = message,
                code = "E-540011",
                fieldErrors = listOf(FieldError(field = "points", message = message))
            )
        )
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.fill(points = "5")
        vm.submitReduction()
        runCurrent()

        val dialog = vm.uiState.value.reduction
        assertTrue(dialog.isVisible)
        assertEquals(message, dialog.pointsError)
        assertEquals(3, vm.uiState.value.detail!!.student.points)
        assertTrue(effects.contains(ViolationStudentEffect.PointsAreStale))
    }

    @Test
    fun `an achievement Core no longer accepts is cleared and the list asked again`() {
        loads(studentDetail(points = 10))
        options(listOf(AchievementOption("ach_1", "Lomba", null)))
        records(Resource.Error(message = "Prestasi harus milik siswa ini dan sudah disetujui", code = "E-540012"))
        val vm = viewModel()

        vm.fill(points = "5")
        vm.onAchievementSelected("ach_1")
        vm.submitReduction()

        val dialog = vm.uiState.value.reduction
        assertNull(dialog.form.achievementId)
        assertEquals("Prestasi harus milik siswa ini dan sudah disetujui", dialog.achievementError)
        verify(exactly = 2) { getOptions("stu_1") }
    }

    @Test
    fun `a student who no longer exists leaves only Kembali`() {
        loadFails("Siswa tidak ditemukan", "E-540010")

        val state = viewModel().uiState.value

        assertEquals("Siswa tidak ditemukan", state.unavailableMessage)
        assertNull(state.error)
    }

    @Test
    fun `a lost manager right is not offered a retry either`() {
        loadFails("Akses ditolak", null, refused = true)

        assertEquals("Akses ditolak", viewModel().uiState.value.unavailableMessage)
    }

    @Test
    fun `an offline first load offers Coba lagi`() {
        loadFails("Masalah koneksi internet", null)

        val state = viewModel().uiState.value

        assertEquals("Masalah koneksi internet", state.error)
        assertNull(state.unavailableMessage)
    }

    @Test
    fun `a report decided from the history reloads the total and marks the ranking stale`() = runTest {
        loads(studentDetail(points = 10), studentDetail(points = 15))
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.onReportChanged()
        runCurrent()

        assertEquals(15, vm.uiState.value.detail!!.student.points)
        assertEquals(listOf(ViolationStudentEffect.PointsAreStale, ViolationStudentEffect.ReportListIsStale), effects)
    }

    @Test
    fun `the points field takes digits only`() {
        loads(studentDetail(points = 10))
        val vm = viewModel()
        vm.openReduction()

        vm.onPointsChange("5a")
        assertEquals("", vm.uiState.value.reduction.form.pointsText)
        vm.onPointsChange("12")
        assertEquals("12", vm.uiState.value.reduction.form.pointsText)
    }
}
