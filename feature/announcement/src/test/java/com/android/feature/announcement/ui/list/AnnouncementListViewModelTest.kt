package com.android.feature.announcement.ui.list

import com.android.core.common.Resource
import com.android.feature.announcement.FakeAnnouncementRepository
import com.android.feature.announcement.announcement
import com.android.feature.announcement.domain.usecase.GetAnnouncementsUseCase
import com.android.feature.announcement.record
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

@OptIn(ExperimentalCoroutinesApi::class)
class AnnouncementListViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAnnouncementRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = AnnouncementListViewModel(GetAnnouncementsUseCase(repository))

    // ---- first load ----

    /**
     * Both halves of the window travel on every read. Core's `FeedPostQuerySchema` defaults `limit`
     * to 10 and caps it at 50, so a page size the client stops sending is not "all of them" — it is
     * ten, and the eleventh announcement of the page is simply not there.
     */
    @Test
    fun `the feed opens on page one and asks for a page size of its own`() = runTest {
        repository.feedAnswer = { Resource.Success(listOf(announcement("a1"))) }

        val vm = started()

        assertEquals(listOf(FakeAnnouncementRepository.FeedCall(page = 1, limit = 15)), repository.feedCalls)
        assertEquals(listOf("a1"), vm.uiState.value.announcements.map { it.id })
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `the spinner is shown while the first page is in flight and taken down after it`() = runTest {
        repository.inFlight = CompletableDeferred()
        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
    }

    /** A page that came back short is the last one; anything else keeps the door open for more. */
    @Test
    fun `a page shorter than the page size ends the feed`() = runTest {
        repository.feedAnswer = { Resource.Success(listOf(announcement("a1"))) }
        assertTrue(started().uiState.value.isEndReached)
    }

    @Test
    fun `a full page leaves room for the next one`() = runTest {
        repository.feedAnswer = { Resource.Success(fullPage(1)) }
        assertFalse(started().uiState.value.isEndReached)
    }

    // ---- loadMore ----

    @Test
    fun `page two is appended to page one rather than swapped for it`() = runTest {
        repository.feedAnswer = { page ->
            Resource.Success(if (page == 1) fullPage(1) else listOf(announcement("p2-1")))
        }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1, 2), repository.feedCalls.map { it.page })
        assertEquals(16, vm.uiState.value.announcements.size)
        assertEquals("p1-1", vm.uiState.value.announcements.first().id)
        assertEquals("the second page belongs after the first, not over it", "p2-1", vm.uiState.value.announcements.last().id)
        assertTrue(vm.uiState.value.isEndReached)
    }

    @Test
    fun `a second page that repeats the last row of the first is appended without the repeat`() = runTest {
        repository.feedAnswer = { page ->
            Resource.Success(
                if (page == 1) fullPage(1) else listOf(announcement("p1-15")) + (1..14).map { announcement("p2-$it") },
            )
        }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()

        val ids = vm.uiState.value.announcements.map { it.id }
        assertEquals(ids.distinct(), ids)
        assertEquals(29, ids.size)
        assertEquals("p2-1", ids[15])
        assertFalse(vm.uiState.value.isEndReached)
    }

    @Test
    fun `rows with no id are left out so no two cards share a key`() = runTest {
        repository.feedAnswer = {
            Resource.Success(listOf(announcement("a1"), announcement(""), announcement(" ", slug = "tanpa-id")))
        }

        val vm = started()

        assertEquals(listOf("a1"), vm.uiState.value.announcements.map { it.id })
    }

    @Test
    fun `a full page that loses a row with no id still leaves room for the next one`() = runTest {
        repository.feedAnswer = { Resource.Success((1..14).map { announcement("p1-$it") } + announcement("")) }

        val vm = started()

        assertEquals(14, vm.uiState.value.announcements.size)
        assertFalse(vm.uiState.value.isEndReached)
    }

    @Test
    fun `the end of the feed stops loadMore entirely`() = runTest {
        repository.feedAnswer = { Resource.Success(listOf(announcement("a1"))) }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(1, repository.feedCalls.size)
        assertEquals(1, vm.uiState.value.page)
    }

    @Test
    fun `a first page still in flight holds loadMore back`() = runTest {
        repository.inFlight = CompletableDeferred()
        val vm = viewModel()
        advanceUntilIdle()

        vm.loadMore()
        advanceUntilIdle()

        assertEquals("the spinner is up; a scroll to the bottom must not read page two twice", 1, repository.feedCalls.size)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()
    }

    /** The in-flight guard holds for every page, not only the first (AND-127). */
    @Test
    fun `a later page in flight holds loadMore back`() = runTest {
        repository.feedAnswer = { page -> Resource.Success(fullPage(page)) }
        val vm = started()
        repository.inFlight = CompletableDeferred()

        vm.loadMore()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isLoadingMore)
        assertFalse("page two owns no full-screen spinner", vm.uiState.value.isLoading)
        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1, 2), repository.feedCalls.map { it.page })

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoadingMore)
        assertEquals(2, vm.uiState.value.page)
    }

    // ---- a page that fails (SG-436) ----

    @Test
    fun `a page that fails is asked for again on the next scroll, not skipped`() = runTest {
        var online = true
        repository.feedAnswer = { page ->
            if (online) Resource.Success(fullPage(page)) else Resource.Error("Masalah koneksi internet")
        }
        val vm = started()

        online = false
        vm.loadMore()
        advanceUntilIdle()

        assertEquals("the failed page has not landed", 1, vm.uiState.value.page)
        assertFalse(vm.uiState.value.isLoadingMore)
        assertEquals("Masalah koneksi internet", vm.uiState.value.error)

        online = true
        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1, 2, 2), repository.feedCalls.map { it.page })
        assertEquals(2, vm.uiState.value.page)
        assertEquals(fullPage(1).map { it.id } + fullPage(2).map { it.id }, vm.uiState.value.announcements.map { it.id })
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `a later page that fails shows on its own row and raises no toast`() = runTest {
        var online = true
        repository.feedAnswer = { page ->
            if (online) Resource.Success(fullPage(page)) else Resource.Error("Masalah koneksi internet")
        }
        val vm = started()
        val effects = record(vm.effect)

        online = false
        vm.loadMore()
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.loadMoreError)
        assertNull("the posts above that row are no failed page", vm.uiState.value.loadError)
        assertTrue("the row asks again, a toast per retry would repeat", effects.isEmpty())

        online = true
        vm.loadMore()
        advanceUntilIdle()

        assertNull(vm.uiState.value.loadMoreError)
        assertEquals(2, vm.uiState.value.page)
    }

    @Test
    fun `a first page that fails is a toast, not a row at the end of the list`() = runTest {
        repository.feedAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertNull(vm.uiState.value.loadMoreError)
        assertEquals(listOf(AnnouncementListEffect.ShowToast("Masalah koneksi internet")), effects)
    }

    @Test
    fun `only a pull to refresh asks past the cache`() = runTest {
        repository.feedAnswer = { page -> Resource.Success(fullPage(page)) }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()
        vm.refresh()
        advanceUntilIdle()
        vm.loadMore()
        advanceUntilIdle()

        assertEquals(
            listOf(1 to false, 2 to false, 1 to true, 2 to false),
            repository.feedCalls.map { it.page to it.forceRefresh },
        )
    }

    @Test
    fun `a refresh that lands counts as a new first page, a later page does not`() = runTest {
        repository.feedAnswer = { page -> Resource.Success(fullPage(page)) }
        val vm = started()
        assertEquals(1, vm.uiState.value.firstPageLoads)

        vm.loadMore()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.firstPageLoads)

        vm.refresh()
        advanceUntilIdle()
        assertEquals("the list goes back to the top to show what the refresh brought in", 2, vm.uiState.value.firstPageLoads)
    }

    @Test
    fun `a refresh keeps the rows on screen until the new first page lands`() = runTest {
        repository.feedAnswer = { page -> Resource.Success(fullPage(page)) }
        val vm = started()
        vm.loadMore()
        advanceUntilIdle()
        val pageOne = CompletableDeferred<Unit>()
        repository.pageGates[1] = pageOne
        repository.feedAnswer = { Resource.Success(listOf(announcement("new"))) }

        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isRefreshing)
        assertEquals("an empty list here reads as Belum ada Pengumuman", 30, vm.uiState.value.announcements.size)

        pageOne.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("new"), vm.uiState.value.announcements.map { it.id })
        assertEquals(1, vm.uiState.value.page)
        assertTrue(vm.uiState.value.isEndReached)
    }

    @Test
    fun `a refresh that fails keeps the rows and the page they reached`() = runTest {
        repository.feedAnswer = { page -> Resource.Success(fullPage(page)) }
        val vm = started()
        vm.loadMore()
        advanceUntilIdle()
        repository.feedAnswer = { Resource.Error("Masalah koneksi internet") }

        vm.refresh()
        advanceUntilIdle()

        assertEquals(30, vm.uiState.value.announcements.size)
        assertEquals("the next scroll must ask for page three, not page two again", 2, vm.uiState.value.page)
        assertEquals(1, vm.uiState.value.firstPageLoads)
    }

    @Test
    fun `every landed page counts, even one whose rows were all on screen already`() = runTest {
        repository.feedAnswer = { Resource.Success(fullPage(1)) }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(15, vm.uiState.value.announcements.size)
        assertEquals("load-more re-arms on this, not on the row count", 2, vm.uiState.value.pagesLanded)
    }

    @Test
    fun `loadMore waits for a refresh to land`() = runTest {
        repository.feedAnswer = { page -> Resource.Success(fullPage(page)) }
        val vm = started()
        val pageOne = CompletableDeferred<Unit>()
        repository.pageGates[1] = pageOne

        vm.refresh()
        advanceUntilIdle()
        vm.loadMore()
        advanceUntilIdle()

        assertEquals("page two must not race the new page one", listOf(1, 1), repository.feedCalls.map { it.page })

        pageOne.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.page)
    }

    @Test
    fun `a failed page keeps the rows already loaded`() = runTest {
        repository.feedAnswer = { page ->
            if (page == 1) Resource.Success(fullPage(1)) else Resource.Error("Masalah koneksi internet")
        }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(fullPage(1).map { it.id }, vm.uiState.value.announcements.map { it.id })
        assertFalse(vm.uiState.value.isEndReached)
    }

    @Test
    fun `a refresh that drops a page in flight lets loadMore run again`() = runTest {
        repository.feedAnswer = { page -> Resource.Success(fullPage(page)) }
        val vm = started()
        val stuck = CompletableDeferred<Unit>()
        repository.pageGates[2] = stuck

        vm.loadMore()
        advanceUntilIdle()
        vm.refresh()
        advanceUntilIdle()
        repository.pageGates.remove(2)

        assertFalse(vm.uiState.value.isLoadingMore)
        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1, 2, 1, 2), repository.feedCalls.map { it.page })
        assertEquals(2, vm.uiState.value.page)
        assertEquals(30, vm.uiState.value.announcements.size)
        stuck.complete(Unit)
        advanceUntilIdle()
        assertEquals("the dropped request must not append a third copy", 30, vm.uiState.value.announcements.size)
    }

    // ---- refresh ----

    @Test
    fun `a page still in flight when the list is refreshed does not replace the fresh first page`() = runTest {
        repository.feedAnswer = { page -> Resource.Success(fullPage(page)) }
        val vm = started()
        val pageTwo = CompletableDeferred<Unit>()
        repository.pageGates[2] = pageTwo

        vm.loadMore()
        advanceUntilIdle()
        vm.refresh()
        advanceUntilIdle()
        pageTwo.complete(Unit)
        advanceUntilIdle()

        assertEquals(fullPage(1).map { it.id }, vm.uiState.value.announcements.map { it.id })
        assertEquals(1, vm.uiState.value.page)
    }

    @Test
    fun `refresh goes back to page one and replaces what was there`() = runTest {
        repository.feedAnswer = { page -> Resource.Success(fullPage(page)) }
        val vm = started()
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(30, vm.uiState.value.announcements.size)

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(1, 2, 1), repository.feedCalls.map { it.page })
        assertEquals("page one twice over would leave thirty rows", 15, vm.uiState.value.announcements.size)
        assertEquals(1, vm.uiState.value.page)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    /**
     * Pull-to-refresh draws its own indicator, so the full-screen spinner has to stay down —
     * the two of them at once is the whole screen replaced by a circle the user did not ask for.
     */
    @Test
    fun `refresh uses its own indicator rather than the full-screen spinner`() = runTest {
        repository.feedAnswer = { Resource.Success(listOf(announcement("a1"))) }
        val vm = started()
        val states = record(vm.uiState)

        vm.refresh()
        advanceUntilIdle()

        assertTrue("the refreshing state has to be observable at all", states.any { it.isRefreshing })
        assertTrue("never both at once", states.none { it.isRefreshing && it.isLoading })
        assertFalse(states.last().isRefreshing)
    }

    @Test
    fun `a refresh that fails leaves the error where the reader can see it`() = runTest {
        repository.feedAnswer = { Resource.Success(listOf(announcement("a1"))) }
        val vm = started()
        repository.feedAnswer = { Resource.Error("Masalah koneksi internet") }

        vm.refresh()
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    // ---- search ----

    /**
     * The route takes page and limit and nothing else, so the search box filters what is already
     * loaded. Typing must therefore cost nothing: a request per keystroke against a paged feed would
     * also be a request whose answer this screen has no way to use.
     */
    @Test
    fun `typing a search filters the loaded pages without asking the server`() = runTest {
        repository.feedAnswer = {
            Resource.Success(
                listOf(
                    announcement("a1", title = "Libur Idul Adha"),
                    announcement("a2", title = "Jadwal ujian"),
                ),
            )
        }
        val vm = started()

        vm.updateSearchQuery("libur")
        advanceUntilIdle()

        assertEquals(1, repository.feedCalls.size)
        assertEquals("libur", vm.uiState.value.searchQuery)
        assertEquals(listOf("a1"), vm.uiState.value.feedAnnouncements.map { it.id })
    }

    // ---- failure ----

    @Test
    fun `a failed read becomes the error state and a toast`() = runTest {
        repository.feedAnswer = { Resource.Error("Unable to authenticate you. (E-100003)") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertEquals("Unable to authenticate you. (E-100003)", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(
            listOf(AnnouncementListEffect.ShowToast("Unable to authenticate you. (E-100003)")),
            effects,
        )
    }

    @Test
    fun `a successful read clears the error the failed one left`() = runTest {
        repository.feedAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = started()
        repository.feedAnswer = { Resource.Success(listOf(announcement("a1"))) }

        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(listOf("a1"), vm.uiState.value.announcements.map { it.id })
    }

    @Test
    fun `a feed that could not be read is a failed page, and Coba Lagi loads it`() = runTest {
        repository.feedAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = started()
        assertEquals("Masalah koneksi internet", vm.uiState.value.loadError)
        vm.updateSearchQuery("libur")
        assertEquals("nothing was read, so nothing can be not found", "Masalah koneksi internet", vm.uiState.value.loadError)
        vm.updateSearchQuery("")

        repository.inFlight = CompletableDeferred()
        repository.feedAnswer = { Resource.Success(listOf(announcement("a1"))) }
        vm.refresh()
        advanceUntilIdle()
        assertEquals("the failure stays until the answer is there", "Masalah koneksi internet", vm.uiState.value.loadError)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()
        assertNull(vm.uiState.value.loadError)
        assertEquals(listOf("a1"), vm.uiState.value.feedAnnouncements.map { it.id })
    }

    @Test
    fun `a school without posts is an empty feed, until a refresh fails`() = runTest {
        repository.feedAnswer = { Resource.Success(emptyList()) }

        val vm = started()

        assertTrue(vm.uiState.value.announcements.isEmpty())
        assertNull(vm.uiState.value.loadError)

        repository.feedAnswer = { Resource.Error("Masalah koneksi internet") }
        vm.refresh()
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.loadError)
    }

    @Test
    fun `posts stay when a refresh fails, and a search without a match is no failure`() = runTest {
        repository.feedAnswer = { Resource.Success(listOf(announcement("a1", title = "Libur Idul Adha"))) }
        val vm = started()
        repository.feedAnswer = { Resource.Error("Masalah koneksi internet") }

        vm.refresh()
        advanceUntilIdle()
        assertEquals(listOf("a1"), vm.uiState.value.feedAnnouncements.map { it.id })
        assertNull(vm.uiState.value.loadError)

        vm.updateSearchQuery("tidak ada")
        assertTrue(vm.uiState.value.feedAnnouncements.isEmpty())
        assertNull(vm.uiState.value.loadError)
    }

    @Test
    fun `a dismissed error stays dismissed and takes nothing with it`() = runTest {
        repository.feedAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = started()

        vm.clearError()

        assertNull(vm.uiState.value.error)
    }

    // ---- navigation ----

    /** The detail route is addressed by slug — an id here would open nothing. */
    @Test
    fun `opening an announcement carries its slug`() = runTest {
        val vm = started()
        val effects = record(vm.effect)

        vm.selectAnnouncement("libur-idul-adha-2026")
        advanceUntilIdle()

        assertEquals(listOf(AnnouncementListEffect.NavigateToDetail("libur-idul-adha-2026")), effects)
    }

    // ---- helpers ----

    private fun TestScope.started(): AnnouncementListViewModel {
        val vm = viewModel()
        advanceUntilIdle()
        return vm
    }

    /** A page of exactly the size the ViewModel asks for — the only kind that is not the last one. */
    private fun fullPage(page: Int) = (1..15).map { announcement("p$page-$it") }
}
