package com.android.feature.letter.ui.outgoing.detail

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.Resource
import com.android.feature.letter.FakeOutgoingLetterRepository
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingLetterUseCase
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.letter.outgoingCan
import com.android.feature.letter.outgoingDetail
import com.android.feature.letter.outgoingVersion
import com.android.feature.letter.domain.model.outgoing.VersionReason
import com.android.feature.letter.record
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OutgoingLetterDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeOutgoingLetterRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = OutgoingLetterDetailViewModel(
        savedStateHandle = SavedStateHandle(mapOf(LetterRoutes.OUTGOING_LETTER_ID_ARG to "ol-1")),
        getOutgoingLetter = GetOutgoingLetterUseCase(repository),
    )

    @Test
    fun `the detail loads once on creation by the id in the route`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("ol-1"), repository.loads)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("ol-1", vm.uiState.value.detail?.id)
    }

    @Test
    fun `a failed first load shows the error, and retry brings the letter`() = runTest(dispatcher) {
        repository.detailAnswer = { Resource.Error("Tidak ada koneksi") }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Tidak ada koneksi", vm.uiState.value.error)

        repository.detailAnswer = { Resource.Success(outgoingDetail()) }
        vm.onRetry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals("ol-1", vm.uiState.value.detail?.id)
    }

    @Test
    fun `a failed refresh keeps the letter and toasts`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)
        repository.detailAnswer = { Resource.Error("Offline") }

        vm.onRefresh()
        advanceUntilIdle()

        assertEquals("ol-1", vm.uiState.value.detail?.id)
        assertNull(vm.uiState.value.error)
        assertEquals(listOf<OutgoingLetterDetailEffect>(OutgoingLetterDetailEffect.ShowToast("Offline")), effects.toList())
    }

    @Test
    fun `a returned letter exposes the note of its newest return`() = runTest(dispatcher) {
        repository.detailAnswer = {
            Resource.Success(
                outgoingDetail(
                    status = OutgoingLetterStatus.RETURNED_BY_COORDINATOR,
                    can = outgoingCan(),
                    versions = listOf(
                        outgoingVersion(1, VersionReason.SUBMITTED, null),
                        outgoingVersion(2, VersionReason.COORDINATOR_NOTE, "Perbaiki tanggal"),
                    ),
                ),
            )
        }
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals("Perbaiki tanggal", vm.uiState.value.detail?.lastReturnNote)
    }

    @Test
    fun `a tapped version opens its sheet and dismissing closes it`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val version = outgoingVersion(1, VersionReason.SUBMITTED, null)

        vm.onVersionClick(version)
        assertEquals(version, vm.uiState.value.selectedVersion)

        vm.onDismissVersion()
        assertNull(vm.uiState.value.selectedVersion)
    }
}
