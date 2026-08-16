package com.android.feature.directory.ui.detail

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.directory.FakeDirectoryRepository
import com.android.feature.directory.domain.DirectoryChangeSignal
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.usecase.GetDirectoryPersonDetailUseCase
import com.android.feature.directory.record
import com.android.feature.directory.studentDetail
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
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

@OptIn(ExperimentalCoroutinesApi::class)
class DirectoryDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDirectoryRepository()
    private val session = mockk<SessionRepository>()
    private val changes = DirectoryChangeSignal()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(vararg permissions: String): DirectoryDetailViewModel {
        every { session.getAbilityFlow() } returns flowOf(Ability.from(permissions.toList()))
        return DirectoryDetailViewModel(
            getPersonDetail = GetDirectoryPersonDetailUseCase(repository),
            sessionRepository = session,
            changes = changes,
        )
    }

    @Test
    fun `load fetches the record and clears the spinner`() = runTest {
        val vm = viewModel("manage:student")

        vm.load(DirectoryKind.STUDENT, profileId = "stu-1", userId = "user-1")
        advanceUntilIdle()

        val call = repository.detailCalls.single()
        assertEquals(DirectoryKind.STUDENT, call.kind)
        assertEquals("stu-1", call.profileId)
        assertEquals("user-1", call.userId)
        assertFalse(vm.uiState.value.loading)
        assertEquals("Budi", vm.uiState.value.detail?.account?.name)
        assertNull(vm.uiState.value.error)
    }

    /**
     * `manage:user` is not implied by manage:student/teacher/staff — Core's Operator holds the three
     * and not this one — so asking first avoids a 403 the reader would never see anyway.
     */
    @Test
    fun `the account read is only requested by a session that may make it`() = runTest {
        val permitted = viewModel("manage:user")
        permitted.load(DirectoryKind.STUDENT, "stu-1", "user-1")
        advanceUntilIdle()
        assertTrue(repository.detailCalls.single().withAccount)
        assertTrue("the same permission unlocks the Edit action", permitted.uiState.value.canEdit)

        repository.detailCalls.clear()
        val operator = viewModel("manage:student", "manage:teacher", "manage:staff")
        operator.load(DirectoryKind.STUDENT, "stu-1", "user-1")
        advanceUntilIdle()
        assertFalse(repository.detailCalls.single().withAccount)
        assertFalse(operator.uiState.value.canEdit)
    }

    @Test
    fun `a manage-all holder reaches the account read through the wildcard`() = runTest {
        val vm = viewModel("manage:all")

        vm.load(DirectoryKind.TEACHER, "tea-1", "user-2")
        advanceUntilIdle()

        assertTrue(repository.detailCalls.single().withAccount)
        assertTrue(vm.uiState.value.canEdit)
    }

    /** The screen re-runs its `LaunchedEffect`; the same person twice must not cost a second read. */
    @Test
    fun `loading the same person again is a no-op once the record is in`() = runTest {
        val vm = viewModel("manage:user")

        vm.load(DirectoryKind.STUDENT, "stu-1", "user-1")
        advanceUntilIdle()
        vm.load(DirectoryKind.STUDENT, "stu-1", "user-1")
        advanceUntilIdle()

        assertEquals(1, repository.detailCalls.size)
    }

    @Test
    fun `a different person is fetched even from a loaded screen`() = runTest {
        val vm = viewModel("manage:user")

        vm.load(DirectoryKind.STUDENT, "stu-1", "user-1")
        advanceUntilIdle()
        vm.load(DirectoryKind.STUDENT, "stu-2", "user-2")
        advanceUntilIdle()

        assertEquals(2, repository.detailCalls.size)
        assertEquals("stu-2", repository.detailCalls.last().profileId)
    }

    @Test
    fun `refresh and retry both re-read the record they were given`() = runTest {
        val vm = viewModel("manage:user")
        vm.load(DirectoryKind.STUDENT, "stu-1", "user-1")
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()
        assertEquals(2, repository.detailCalls.size)
        assertFalse(vm.uiState.value.refreshing)

        vm.retry()
        advanceUntilIdle()
        assertEquals(3, repository.detailCalls.size)
        assertEquals("stu-1", repository.detailCalls.last().profileId)
    }

    /** Nothing has said which record to read yet, so there is nothing to refresh. */
    @Test
    fun `refreshing before a load does nothing`() = runTest {
        val vm = viewModel("manage:user")

        vm.refresh()
        advanceUntilIdle()

        assertEquals(0, repository.detailCalls.size)
    }

    @Test
    fun `a failed read becomes the error state and a toast`() = runTest {
        repository.detailAnswer = { Resource.Error("Data tidak ditemukan (E-140001)") }
        val vm = viewModel("manage:user")
        val effects = record(vm.effect)

        vm.load(DirectoryKind.STUDENT, "stu-1", "user-1")
        advanceUntilIdle()

        assertEquals("Data tidak ditemukan (E-140001)", vm.uiState.value.error)
        assertTrue(vm.uiState.value.showError)
        val toast = effects.filterIsInstance<DirectoryDetailEffect.ShowToast>().single()
        assertEquals(ToastType.ERROR, toast.type)
        assertEquals("Data tidak ditemukan (E-140001)", toast.message)
    }

    @Test
    fun `a failed refresh leaves the record that is already on screen`() = runTest {
        val vm = viewModel("manage:user")
        vm.load(DirectoryKind.STUDENT, "stu-1", "user-1")
        advanceUntilIdle()

        repository.detailAnswer = { Resource.Error("Masalah koneksi internet") }
        vm.refresh()
        advanceUntilIdle()

        assertEquals("Budi", vm.uiState.value.detail?.account?.name)
        assertFalse("the record is still there, so this is a banner, not an empty screen", vm.uiState.value.showError)
    }

    /** The edit form saves and pops; this is the screen the operator lands back on. */
    @Test
    fun `a save elsewhere re-reads the record`() = runTest {
        val vm = viewModel("manage:user")
        vm.load(DirectoryKind.STUDENT, "stu-1", "user-1")
        advanceUntilIdle()

        repository.detailAnswer = { Resource.Success(studentDetail(profileId = "stu-1")) }
        changes.notifyChanged()
        advanceUntilIdle()

        assertEquals(2, repository.detailCalls.size)
    }

    @Test
    fun `the change signal cannot fetch a record that was never opened`() = runTest {
        viewModel("manage:user")
        advanceUntilIdle()

        changes.notifyChanged()
        advanceUntilIdle()

        assertEquals(0, repository.detailCalls.size)
    }
}
