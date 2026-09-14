package com.android.feature.lms.ui.materialdetail

import com.android.core.common.Resource
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.domain.model.MaterialDetail
import com.android.feature.lms.domain.usecase.GetMaterialDetailUseCase
import com.android.feature.lms.domain.usecase.MarkMaterialCompleteUseCase
import com.android.feature.lms.materialDetail
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
 * Reading a materi, and the one write the screen offers: marking it done.
 *
 * The tick is flipped locally on success rather than by re-reading the material — there is no
 * single-material GET to re-read from — so the failure path matters: an unacknowledged mark must
 * leave the tick alone, or the student's progress bar disagrees with the server's.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MaterialDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLmsRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the material is read once even when the screen re-announces itself`() = runTest {
        val vm = viewModel()

        vm.load("course-1", "material-1")
        vm.load("course-1", "material-1")
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "getMaterialDetail" })
        assertEquals("material-1", vm.uiState.value.material?.id)
    }

    @Test
    fun `the spinner is up while the first read is in flight and down after it`() = runTest {
        repository.inFlight = CompletableDeferred()
        val vm = viewModel()
        vm.load("course-1", "material-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `a pull-to-refresh re-reads without blanking the screen`() = runTest {
        val vm = loaded()

        vm.refresh()
        assertTrue(vm.uiState.value.isRefreshing)
        advanceUntilIdle()

        assertEquals(2, repository.calls.count { it == "getMaterialDetail" })
        assertFalse(vm.uiState.value.isRefreshing)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `a failed read is surfaced and retry asks again`() = runTest {
        repository.materialDetailAnswer = { Resource.Error("Data tidak ditemukan") }
        val vm = viewModel()
        vm.load("course-1", "material-1")
        advanceUntilIdle()

        assertEquals("Data tidak ditemukan", vm.uiState.value.error)

        repository.materialDetailAnswer = { Resource.Success(materialDetail()) }
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
    }

    // ---- marking it done ----

    @Test
    fun `marking a material done ticks it locally and celebrates`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.markComplete()
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "markMaterialComplete" })
        assertEquals(true, vm.uiState.value.material?.isCompleted)
        assertFalse(vm.uiState.value.isMarkingComplete)
        assertEquals(listOf(MaterialDetailEffect.Celebrate), effects)
    }

    /** Already done is not a write — the server would only answer with the same row. */
    @Test
    fun `a material already done is not marked again`() = runTest {
        val vm = loaded(materialDetail(isCompleted = true))

        vm.markComplete()
        advanceUntilIdle()

        assertTrue(repository.calls.none { it == "markMaterialComplete" })
    }

    /** The tick must follow the server, not the tap: an unacknowledged mark leaves it untouched. */
    @Test
    fun `a refused mark says so and leaves the tick where it was`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        repository.markCompleteAnswer = { Resource.Error("Masalah koneksi internet") }

        vm.markComplete()
        advanceUntilIdle()

        assertEquals(false, vm.uiState.value.material?.isCompleted)
        assertFalse(vm.uiState.value.isMarkingComplete)
        assertEquals(listOf(MaterialDetailEffect.ShowToast("Masalah koneksi internet")), effects)
    }

    @Test
    fun `the back intent leaves the screen`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.back()
        advanceUntilIdle()

        assertEquals(listOf(MaterialDetailEffect.NavigateBack), effects)
    }

    // ---- harness ----

    private fun viewModel() = MaterialDetailViewModel(
        GetMaterialDetailUseCase(repository),
        MarkMaterialCompleteUseCase(repository),
    )

    private fun TestScope.loaded(
        detail: MaterialDetail = materialDetail(),
    ): MaterialDetailViewModel {
        repository.materialDetailAnswer = { Resource.Success(detail) }
        return viewModel().also {
            it.load("course-1", "material-1")
            advanceUntilIdle()
        }
    }
}
