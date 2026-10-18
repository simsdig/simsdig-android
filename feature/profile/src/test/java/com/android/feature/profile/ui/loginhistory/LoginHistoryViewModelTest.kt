package com.android.feature.profile.ui.loginhistory

import com.android.core.common.Resource
import com.android.feature.profile.FakeAccountSecurityRepository
import com.android.feature.profile.domain.model.LoginHistoryPage
import com.android.feature.profile.domain.usecase.GetLoginHistoryUseCase
import com.android.feature.profile.historyEntry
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
class LoginHistoryViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAccountSecurityRepository()

    /** 25 rows on the server, served 20 to a page. */
    private val rows = (1..25).map { historyEntry(id = "h-$it") }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository.historyPages = { page ->
            Resource.Success(LoginHistoryPage(entries = rows.drop((page - 1) * 20).take(20), total = rows.size))
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.loaded(): LoginHistoryViewModel =
        LoginHistoryViewModel(GetLoginHistoryUseCase(repository)).also { advanceUntilIdle() }

    @Test
    fun `the first page loads on open and says more are waiting`() = runTest {
        val state = loaded().uiState.value

        assertEquals(20, state.entries.size)
        assertTrue(state.hasMore)
        assertFalse(state.isLoading)
    }

    @Test
    fun `the next page appends, and the list knows when it has all of them`() = runTest {
        val vm = loaded()

        vm.onLoadMore()
        advanceUntilIdle()

        assertEquals(listOf(1, 2), repository.requestedPages)
        assertEquals(25, vm.uiState.value.entries.size)
        assertFalse(vm.uiState.value.hasMore)

        vm.onLoadMore()
        advanceUntilIdle()
        assertEquals("nothing left to ask for", listOf(1, 2), repository.requestedPages)
    }

    @Test
    fun `a failed next page keeps the rows and offers a retry`() = runTest {
        val vm = loaded()
        val good = repository.historyPages
        repository.historyPages = { Resource.Error("Masalah koneksi internet") }

        vm.onLoadMore()
        advanceUntilIdle()

        assertEquals(20, vm.uiState.value.entries.size)
        assertEquals("Masalah koneksi internet", vm.uiState.value.loadMoreError)

        vm.onLoadMore()
        advanceUntilIdle()
        assertEquals("a failed page is not asked again on its own", listOf(1, 2), repository.requestedPages)

        repository.historyPages = good
        vm.onRetryLoadMore()
        advanceUntilIdle()
        assertNull(vm.uiState.value.loadMoreError)
        assertEquals(25, vm.uiState.value.entries.size)
    }

    @Test
    fun `a first page that fails is the screen's error, and a retry clears it`() = runTest {
        val good = repository.historyPages
        repository.historyPages = { Resource.Error("Gagal") }
        val vm = loaded()
        assertEquals("Gagal", vm.uiState.value.error)

        repository.historyPages = good
        vm.onRetry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(20, vm.uiState.value.entries.size)
    }

    @Test
    fun `an account with no sign-ins shows the empty state`() = runTest {
        repository.historyPages = { Resource.Success(LoginHistoryPage(emptyList(), 0)) }

        assertTrue(loaded().uiState.value.isEmpty)
    }

    @Test
    fun `an empty page ends the list even when the total promised more`() = runTest {
        repository.historyPages = { page ->
            Resource.Success(LoginHistoryPage(entries = if (page == 1) rows.take(20) else emptyList(), total = 40))
        }
        val vm = loaded()

        vm.onLoadMore()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.hasMore)
    }

    @Test
    fun `a page whose rows were all unreadable does not end the list`() = runTest {
        repository.historyPages = { page ->
            when (page) {
                1 -> Resource.Success(LoginHistoryPage(entries = rows.take(20), total = 25))
                // The server sent 20 rows, the mapper could read none of them.
                2 -> Resource.Success(LoginHistoryPage(entries = emptyList(), total = 25, fetched = 20))
                else -> Resource.Success(LoginHistoryPage(entries = rows.drop(20), total = 25))
            }
        }
        val vm = loaded()

        vm.onLoadMore()
        advanceUntilIdle()
        assertTrue("the server still has rows after the unreadable page", vm.uiState.value.hasMore)
        assertEquals(2, vm.uiState.value.page)

        vm.onLoadMore()
        advanceUntilIdle()
        assertEquals(listOf(1, 2, 3), repository.requestedPages)
        assertEquals(25, vm.uiState.value.entries.size)
    }

    @Test
    fun `a refresh starts again from the first page`() = runTest {
        val vm = loaded()
        vm.onLoadMore()
        advanceUntilIdle()

        vm.onRefresh()
        advanceUntilIdle()

        assertEquals(listOf(1, 2, 1), repository.requestedPages)
        assertEquals(20, vm.uiState.value.entries.size)
        assertFalse(vm.uiState.value.isRefreshing)
    }
}
