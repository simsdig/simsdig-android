package com.android.feature.letter.ui.detail

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.domain.usecase.DeleteLetterUseCase
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import com.android.feature.letter.letterDetail
import com.android.feature.letter.record
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
 * Reading one letter, and deleting it.
 *
 * The delete path is permanent — the server destroys the applicant's attachments and the reviewer's
 * result file with the record (CR-583) — so both of its gates are pinned here: the `manage:letter`
 * grant that makes the action visible at all, and the re-entry guard that stops a double tap from
 * firing two DELETEs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LetterDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLetterRepository()

    /** The one thing the screen reads off the session; the rest of that interface is inert here. */
    private val ability = MutableStateFlow(Ability.EMPTY)
    private val session: SessionRepository = mockk(relaxed = true) {
        every { getAbilityFlow() } returns ability
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LetterDetailViewModel(
        getLetterDetailUseCase = GetLetterDetailUseCase(repository),
        deleteLetterUseCase = DeleteLetterUseCase(repository),
        sessionRepository = session,
    )

    private fun grant(vararg permissions: String) {
        ability.value = Ability.from(permissions.toList())
    }

    // ---- loading ----

    @Test
    fun `a first read shows the full-screen loader`() = runTest {
        val inFlight = CompletableDeferred<Unit>()
        repository.detailInFlight = inFlight
        val vm = viewModel()

        vm.loadDetail("letter-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)
        assertFalse("a first read is not a pull-to-refresh", vm.uiState.value.isRefreshing)

        inFlight.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("letter-1", vm.uiState.value.letter?.id)
    }

    @Test
    fun `a refresh shows the pull indicator instead, leaving the content on screen`() = runTest {
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        val inFlight = CompletableDeferred<Unit>()
        repository.detailInFlight = inFlight
        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isRefreshing)
        assertFalse("the loaded letter must not be replaced by a spinner", vm.uiState.value.isLoading)
        assertEquals("letter-1", vm.uiState.value.letter?.id)

        inFlight.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a refresh before anything was loaded does nothing at all`() = runTest {
        val vm = viewModel()

        vm.refresh()
        advanceUntilIdle()

        assertTrue("no letter id to refresh", repository.detailCalls.isEmpty())
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a failed read surfaces the message on screen and as a toast`() = runTest {
        repository.detailAnswer = { Resource.Error("Surat tidak ditemukan (E-100005)") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.loadDetail("letter-1")
        advanceUntilIdle()

        assertEquals("Surat tidak ditemukan (E-100005)", vm.uiState.value.error)
        assertNull(vm.uiState.value.letter)
        assertEquals(
            listOf(LetterDetailEffect.ShowToast("Surat tidak ditemukan (E-100005)")),
            effects
        )
    }

    @Test
    fun `a second read clears the error left by the first`() = runTest {
        repository.detailAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.error)

        repository.detailAnswer = { Resource.Success(letterDetail()) }
        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals("letter-1", vm.uiState.value.letter?.id)
    }

    // ---- who may delete ----

    @Test
    fun `the trash action follows manage letter`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertFalse("nothing is granted before a session loads", vm.uiState.value.canDeleteLetter)

        grant("manage:letter")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canDeleteLetter)
    }

    @Test
    fun `a superadmin reaches it through the wildcard`() = runTest {
        val vm = viewModel()
        grant("manage:all")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canDeleteLetter)
    }

    @Test
    fun `raising a letter does not entitle you to delete one`() = runTest {
        val vm = viewModel()
        grant("submit:letter")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canDeleteLetter)
    }

    // ---- deleting ----

    @Test
    fun `confirming a delete closes the dialog and reports the letter gone`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        vm.requestDelete()
        assertTrue(vm.uiState.value.isDeleteDialogVisible)

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(listOf("letter-1"), repository.deleted)
        assertFalse(vm.uiState.value.isDeleteDialogVisible)
        assertFalse(vm.uiState.value.isDeleting)
        assertEquals(listOf(LetterDetailEffect.LetterDeleted), effects)
    }

    @Test
    fun `a refused delete says so and leaves the reader on the screen`() = runTest {
        repository.deleteAnswer = { Resource.Error("Anda tidak memiliki akses (E-100004)") }
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(
            listOf(LetterDetailEffect.ShowToast("Anda tidak memiliki akses (E-100004)")),
            effects
        )
        assertFalse(vm.uiState.value.isDeleting)
    }

    @Test
    fun `a double tap on Hapus sends one DELETE, not two`() = runTest {
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        // `isDeleting` is raised synchronously, before the coroutine is even launched — which is
        // the only reason the second tap cannot slip through the gap.
        vm.confirmDelete()
        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(listOf("letter-1"), repository.deleted)
    }

    @Test
    fun `confirming with no letter loaded leaves the dialog stuck open`() = runTest {
        val vm = viewModel()
        vm.requestDelete()

        vm.confirmDelete()
        advanceUntilIdle()

        // `currentLetterId ?: return` runs *before* the state update, so the dialog is never
        // dismissed and the reader is left tapping a button that does nothing.
        assertTrue(vm.uiState.value.isDeleteDialogVisible)
        assertFalse(vm.uiState.value.isDeleting)
        assertTrue(repository.deleted.isEmpty())
    }

    @Test
    fun `dismissing the dialog cancels nothing but the dialog`() = runTest {
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        vm.requestDelete()
        vm.dismissDeleteDialog()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isDeleteDialogVisible)
        assertTrue(repository.deleted.isEmpty())
    }

    // ---- navigation ----

    @Test
    fun `the revise button carries the letter id`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.navigateToRevise("letter-1")
        advanceUntilIdle()

        assertEquals(listOf(LetterDetailEffect.NavigateToRevise("letter-1")), effects)
    }
}
