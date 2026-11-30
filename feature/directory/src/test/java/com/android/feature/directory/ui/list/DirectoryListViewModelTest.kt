package com.android.feature.directory.ui.list

import com.android.core.common.Resource
import com.android.core.common.user.editor.ProfileOption
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.directory.FakeDirectoryRepository
import com.android.feature.directory.directoryPage
import com.android.feature.directory.directoryPerson
import com.android.feature.directory.record
import com.android.feature.directory.domain.DirectoryChangeSignal
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPage
import com.android.feature.directory.domain.model.Gender
import com.android.feature.directory.domain.usecase.GetDirectoryPeopleUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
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

@OptIn(ExperimentalCoroutinesApi::class)
class DirectoryListViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDirectoryRepository()
    private val changes = DirectoryChangeSignal()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() =
        DirectoryListViewModel(GetDirectoryPeopleUseCase(repository), changes)

    // ---- start ----

    @Test
    fun `start loads the first page for the kind it was given`() = runTest {
        repository.peopleAnswer = { Resource.Success(directoryPage(listOf(directoryPerson("1")))) }
        val vm = viewModel()

        vm.start(DirectoryKind.TEACHER)
        advanceUntilIdle()

        assertEquals(1, repository.peopleCalls.size)
        val call = repository.peopleCalls.single()
        assertEquals(DirectoryKind.TEACHER, call.kind)
        assertEquals(1, call.page)
        assertEquals("Core defaults to 10 and caps at 1000; the screen asks for its own page size", 25, call.limit)
        assertNull("no query has been typed", call.search)
        assertEquals(listOf("1"), vm.uiState.value.people.map { it.id })
        assertFalse(vm.uiState.value.loading)
    }
    @Test
    fun `start is idempotent`() = runTest {
        val vm = viewModel()

        vm.start(DirectoryKind.STUDENT)
        advanceUntilIdle()
        vm.start(DirectoryKind.STUDENT)
        advanceUntilIdle()

        assertEquals(1, repository.peopleCalls.size)
    }

    // ---- search ----

    @Test
    fun `a query shorter than the server's minimum is held back entirely`() = runTest {
        val vm = started()

        vm.onQueryChange("bu")
        advanceUntilIdle()

        assertEquals("1-2 characters are a 400 server-side, never an unfiltered list", 1, repository.peopleCalls.size)
        assertEquals("bu", vm.uiState.value.query)
    }

    @Test
    fun `a real query is debounced into a single request`() = runTest {
        val vm = started()

        vm.onQueryChange("bud")
        vm.onQueryChange("budi")
        vm.onQueryChange("budi s")
        advanceUntilIdle()

        assertEquals("one request per pause, not one per keystroke", 2, repository.peopleCalls.size)
        assertEquals("budi s", repository.peopleCalls.last().search)
        assertEquals(1, repository.peopleCalls.last().page)
    }

    @Test
    fun `clearing the query drops the search filter without waiting`() = runTest {
        val vm = started()
        vm.onQueryChange("budi")
        advanceUntilIdle()

        vm.onQueryChange("")
        advanceUntilIdle()

        assertNull(repository.peopleCalls.last().search)
    }

    @Test
    fun `a short query typed during a refresh lets the refresh land and loadMore run`() = runTest {
        repository.peopleAnswer = { page ->
            Resource.Success(directoryPage(people = pageOf(page), page = page, total = 200))
        }
        val vm = started()
        val refreshed = CompletableDeferred<Resource<DirectoryPage>>()
        repository.peopleAnswer = { page ->
            if (page == 1) refreshed.await()
            else Resource.Success(directoryPage(people = pageOf(page), page = page, total = 200))
        }

        vm.refresh()
        runCurrent()
        vm.onQueryChange("bu")
        runCurrent()
        refreshed.complete(Resource.Success(directoryPage(people = pageOf(1), page = 1, total = 200)))
        advanceUntilIdle()

        assertFalse("the spinner must not outlive the refresh", vm.uiState.value.refreshing)
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(1, 1, 2), repository.peopleCalls.map { it.page })
    }

    @Test
    fun `a short query typed while the first page loads does not leave an empty list`() = runTest {
        val firstPage = CompletableDeferred<Resource<DirectoryPage>>()
        repository.peopleAnswer = { firstPage.await() }
        val vm = viewModel()
        vm.start(DirectoryKind.STUDENT)
        runCurrent()

        vm.onQueryChange("b")
        runCurrent()
        firstPage.complete(Resource.Success(directoryPage(listOf(directoryPerson("1")))))
        advanceUntilIdle()

        assertEquals(listOf("1"), vm.uiState.value.people.map { it.id })
        assertFalse(vm.uiState.value.loading)
    }

    @Test
    fun `a search cut short after it replaced the first load loads the list again`() = runTest {
        val firstPage = CompletableDeferred<Resource<DirectoryPage>>()
        repository.peopleAnswer = { firstPage.await() }
        val vm = viewModel()
        vm.start(DirectoryKind.STUDENT)
        runCurrent()

        vm.onQueryChange("bud")
        runCurrent()
        vm.onQueryChange("bu")
        repository.peopleAnswer = { Resource.Success(directoryPage(listOf(directoryPerson("1")))) }
        advanceUntilIdle()

        assertEquals(listOf("1"), vm.uiState.value.people.map { it.id })
        assertFalse(vm.uiState.value.loading)
        assertNull("a short query sends no search", repository.peopleCalls.last().search)
    }

    @Test
    fun `a search cut short after it replaced a filter change loads the filtered list`() = runTest {
        val vm = started()
        val filtered = CompletableDeferred<Resource<DirectoryPage>>()
        repository.peopleAnswer = { filtered.await() }

        vm.onGenderChange(Gender.FEMALE)
        runCurrent()
        vm.onQueryChange("bud")
        runCurrent()
        vm.onQueryChange("bu")
        repository.peopleAnswer = { Resource.Success(directoryPage(listOf(directoryPerson("f1")))) }
        advanceUntilIdle()

        assertEquals("FEMALE", repository.peopleCalls.last().gender)
        assertEquals(listOf("f1"), vm.uiState.value.people.map { it.id })
    }

    @Test
    fun `a search cut short over rows that match the filters reloads nothing`() = runTest {
        val vm = started()
        vm.onQueryChange("budi")
        advanceUntilIdle()
        val calls = repository.peopleCalls.size
        repository.peopleAnswer = { CompletableDeferred<Resource<DirectoryPage>>().await() }

        vm.onQueryChange("budix")
        advanceTimeBy(DirectoryListViewModel.SEARCH_DEBOUNCE_MILLIS + 1)
        runCurrent()
        vm.onQueryChange("bu")
        advanceUntilIdle()

        assertEquals(calls + 1, repository.peopleCalls.size)
        assertFalse(vm.uiState.value.loading)
    }

    @Test
    fun `a search cut short after it replaced a refresh loads the list again and lets loadMore run`() = runTest {
        repository.peopleAnswer = { page ->
            Resource.Success(directoryPage(people = pageOf(page), page = page, total = 200))
        }
        val vm = started()
        val never = CompletableDeferred<Resource<DirectoryPage>>()
        val ok: suspend (Int) -> Resource<DirectoryPage> = { page ->
            Resource.Success(directoryPage(people = pageOf(page), page = page, total = 200))
        }
        repository.peopleAnswer = { page -> if (page == 1) never.await() else ok(page) }

        vm.refresh()
        runCurrent()
        vm.onQueryChange("budi")
        advanceUntilIdle()
        assertFalse("the search's own Loading takes the refresh spinner down", vm.uiState.value.refreshing)
        repository.peopleAnswer = ok
        vm.onQueryChange("bu")
        advanceUntilIdle()

        assertEquals(1, repository.peopleCalls.last().page)
        assertNull(repository.peopleCalls.last().search)
        assertFalse(vm.uiState.value.loading)
        assertFalse(vm.uiState.value.refreshing)
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(2, repository.peopleCalls.last().page)
    }

    // ---- filters ----

    @Test
    fun `the gender filter refetches from the first page`() = runTest {
        val vm = started()

        vm.onGenderChange(Gender.FEMALE)
        advanceUntilIdle()

        assertEquals("FEMALE", repository.peopleCalls.last().gender)
        assertEquals(1, repository.peopleCalls.last().page)
        assertEquals(Gender.FEMALE, vm.uiState.value.selectedGender)
        assertTrue(vm.uiState.value.hasActiveFilter)
    }

    @Test
    fun `employment status is sent for guru and withheld for siswa, which has no such column`() = runTest {
        val teacherVm = viewModel()
        teacherVm.start(DirectoryKind.TEACHER)
        advanceUntilIdle()
        teacherVm.onEmploymentStatusChange(ProfileOption("PNS", "PNS"))
        advanceUntilIdle()
        assertEquals("PNS", repository.peopleCalls.last().employmentStatus)

        repository.peopleCalls.clear()
        val studentVm = viewModel()
        studentVm.start(DirectoryKind.STUDENT)
        advanceUntilIdle()
        studentVm.onEmploymentStatusChange(ProfileOption("PNS", "PNS"))
        advanceUntilIdle()
        assertNull(repository.peopleCalls.last().employmentStatus)
    }

    @Test
    fun `clearFilters drops both filters and refetches`() = runTest {
        val vm = viewModel()
        vm.start(DirectoryKind.TEACHER)
        advanceUntilIdle()
        vm.onGenderChange(Gender.MALE)
        vm.onEmploymentStatusChange(ProfileOption("PNS", "PNS"))
        advanceUntilIdle()

        vm.clearFilters()
        advanceUntilIdle()

        assertNull(vm.uiState.value.selectedGender)
        assertNull(vm.uiState.value.selectedEmploymentStatus)
        assertFalse(vm.uiState.value.hasActiveFilter)
        assertNull(repository.peopleCalls.last().gender)
        assertNull(repository.peopleCalls.last().employmentStatus)
    }

    // ---- refresh & retry ----

    @Test
    fun `refresh and retry both reload from the first page`() = runTest {
        repository.peopleAnswer = { Resource.Success(directoryPage(listOf(directoryPerson("1")))) }
        val vm = started()

        vm.refresh()
        advanceUntilIdle()
        assertEquals(2, repository.peopleCalls.size)
        assertFalse(vm.uiState.value.refreshing)

        vm.retry()
        advanceUntilIdle()
        assertEquals(3, repository.peopleCalls.size)
        assertEquals(1, repository.peopleCalls.last().page)
    }

    // ---- paging ----

    @Test
    fun `the second page is appended, not substituted for the first`() = runTest {
        repository.peopleAnswer = { page ->
            Resource.Success(
                directoryPage(
                    people = pageOf(page),
                    page = page,
                    total = 50,
                ),
            )
        }
        val vm = started()
        assertEquals(25, vm.uiState.value.people.size)
        assertTrue("25 of 50 rows are in, so there is another page", vm.uiState.value.hasMore)

        vm.loadMore()
        advanceUntilIdle()

        val ids = vm.uiState.value.people.map { it.id }
        assertEquals("page two must extend the list, not replace it", 50, ids.size)
        assertEquals("p1", ids.first())
        assertEquals("p50", ids.last())
        assertEquals(50, vm.uiState.value.total)
        assertFalse(vm.uiState.value.loadingMore)
    }

    @Test
    fun `loadMore on the last page is a no-op`() = runTest {
        repository.peopleAnswer = { page ->
            Resource.Success(directoryPage(people = pageOf(page), page = page, total = 50))
        }
        val vm = started()
        vm.loadMore()
        advanceUntilIdle()
        assertFalse("50 of 50 rows are in", vm.uiState.value.hasMore)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals("there is nothing left to ask for", 2, repository.peopleCalls.size)
    }

    /** The scroll listener fires on every frame near the bottom; that must still cost one request. */
    @Test
    fun `loadMore fired repeatedly still costs one request`() = runTest {
        repository.peopleAnswer = { page ->
            Resource.Success(directoryPage(people = pageOf(page), page = page, total = 200))
        }
        val vm = started()

        repeat(8) { vm.loadMore() }
        advanceUntilIdle()

        assertEquals(2, repository.peopleCalls.size)
    }

    @Test
    fun `a row repeated across two pages is not added twice`() = runTest {
        repository.peopleAnswer = { page ->
            when (page) {
                1 -> Resource.Success(
                    directoryPage(listOf(directoryPerson("1"), directoryPerson("2")), page = 1, limit = 2, total = 4),
                )
                // A record inserted server-side between the two reads shifts the window back by one.
                else -> Resource.Success(
                    directoryPage(listOf(directoryPerson("2"), directoryPerson("3")), page = 2, limit = 2, total = 4),
                )
            }
        }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(
            "a duplicate key would crash the LazyColumn",
            listOf("1", "2", "3"),
            vm.uiState.value.people.map { it.id },
        )
    }

    // ---- failure ----

    @Test
    fun `a failed first page becomes the error state and a toast`() = runTest {
        repository.peopleAnswer = { Resource.Error("Anda tidak memiliki akses (E-100005)") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.start(DirectoryKind.STAFF)
        advanceUntilIdle()

        assertEquals("Anda tidak memiliki akses (E-100005)", vm.uiState.value.error)
        assertTrue(vm.uiState.value.showError)
        val toast = effects.filterIsInstance<DirectoryListEffect.ShowToast>().single()
        assertEquals(ToastType.ERROR, toast.type)
        assertEquals("Anda tidak memiliki akses (E-100005)", toast.message)
    }

    @Test
    fun `a failed append leaves the rows that are already on screen alone`() = runTest {
        repository.peopleAnswer = { page ->
            if (page == 1) {
                Resource.Success(directoryPage(people = pageOf(1), page = 1, total = 50))
            } else {
                Resource.Error("Masalah koneksi internet")
            }
        }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()

        assertEquals("the first page must survive a failed second one", 25, vm.uiState.value.people.size)
        assertNull("only a first-page failure becomes the full-screen error", vm.uiState.value.error)
        assertFalse(vm.uiState.value.loadingMore)
    }

    @Test
    fun `a failed append is asked for again on the next loadMore`() = runTest {
        var offline = true
        repository.peopleAnswer = { page ->
            if (page > 1 && offline) {
                Resource.Error("Masalah koneksi internet")
            } else {
                Resource.Success(directoryPage(people = pageOf(page), page = page, total = 75))
            }
        }
        val vm = started()
        vm.loadMore()
        advanceUntilIdle()

        offline = false
        vm.loadMore()
        advanceUntilIdle()

        assertEquals(
            "the retry asks for the page that failed, not the one after it",
            listOf(1, 2, 2),
            repository.peopleCalls.map { it.page },
        )
        assertEquals(50, vm.uiState.value.people.size)
    }

    @Test
    fun `loadMore waits while a new filter is still fetching its first page`() = runTest {
        repository.peopleAnswer = { page ->
            Resource.Success(directoryPage(people = pageOf(page), page = page, total = 200))
        }
        val vm = started()
        val filteredFirstPage = CompletableDeferred<Resource<DirectoryPage>>()
        repository.peopleAnswer = { page ->
            if (page == 1) {
                filteredFirstPage.await()
            } else {
                Resource.Success(directoryPage(people = pageOf(page), page = page, total = 200))
            }
        }

        vm.onGenderChange(Gender.FEMALE)
        runCurrent()
        vm.loadMore()
        advanceUntilIdle()

        assertEquals(
            "the old list's next page must not land on top of the filtered one",
            listOf(1, 1),
            repository.peopleCalls.map { it.page },
        )

        filteredFirstPage.complete(Resource.Success(directoryPage(people = pageOf(1), page = 1, total = 200)))
        advanceUntilIdle()
        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1, 1, 2), repository.peopleCalls.map { it.page })
        assertEquals("FEMALE", repository.peopleCalls.last().gender)
        assertEquals(50, vm.uiState.value.people.size)
    }

    // ---- navigation & the change signal ----

    @Test
    fun `opening a person carries both ids the detail screen needs`() = runTest {
        val vm = started()
        val effects = record(vm.effect)

        vm.openPerson(directoryPerson("7", userId = "user-7"))
        advanceUntilIdle()

        assertEquals(
            DirectoryListEffect.NavigateToDetail(profileId = "7", userId = "user-7"),
            effects.filterIsInstance<DirectoryListEffect.NavigateToDetail>().single(),
        )
    }

    @Test
    fun `a save elsewhere refetches the page this list is holding`() = runTest {
        val vm = started()

        changes.notifyChanged()
        advanceUntilIdle()

        assertEquals(2, repository.peopleCalls.size)
        assertEquals(1, repository.peopleCalls.last().page)
    }

    @Test
    fun `the change signal cannot fetch before the screen said which kind it wants`() = runTest {
        viewModel()

        advanceUntilIdle()

        changes.notifyChanged()
        advanceUntilIdle()

        assertEquals(0, repository.peopleCalls.size)
    }

    // ---- helpers ----

    private fun TestScope.started(kind: DirectoryKind = DirectoryKind.STUDENT): DirectoryListViewModel {
        val vm = viewModel()
        vm.start(kind)
        advanceUntilIdle()
        return vm
    }

    private fun pageOf(page: Int) = (1..25).map { directoryPerson("p${(page - 1) * 25 + it}") }
}
