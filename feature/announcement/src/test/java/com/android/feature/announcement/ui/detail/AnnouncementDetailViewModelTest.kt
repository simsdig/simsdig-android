package com.android.feature.announcement.ui.detail

import com.android.core.common.Resource
import com.android.feature.announcement.FakeAnnouncementRepository
import com.android.feature.announcement.announcementDetail
import com.android.feature.announcement.domain.usecase.GetAnnouncementByIdUseCase
import com.android.feature.announcement.domain.usecase.GetAnnouncementBySlugUseCase
import com.android.feature.announcement.record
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

@OptIn(ExperimentalCoroutinesApi::class)
class AnnouncementDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAnnouncementRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = AnnouncementDetailViewModel(
        GetAnnouncementBySlugUseCase(repository),
        GetAnnouncementByIdUseCase(repository),
    )

    @Test
    fun `the article is read by the slug the card carried`() = runTest {
        repository.detailAnswer = {
            Resource.Success(announcementDetail(slug = "libur-idul-adha-2026", title = "Libur Idul Adha"))
        }
        val vm = viewModel()

        vm.load(AnnouncementRef.Slug("libur-idul-adha-2026"))
        advanceUntilIdle()

        assertEquals(listOf("libur-idul-adha-2026"), repository.slugCalls)
        assertEquals("Libur Idul Adha", vm.uiState.value.announcement?.title)
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `the spinner is up while the article is in flight`() = runTest {
        repository.inFlight = CompletableDeferred()
        val vm = viewModel()

        vm.load(AnnouncementRef.Slug("libur-idul-adha-2026"))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.announcement)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
    }

    /**
     * [AnnouncementDetailViewModel.load] is called from the composition, which runs again on every
     * recomposition and on a configuration change. Without the guard the screen would re-read the
     * article each time and flash its spinner over an article already on screen.
     */
    @Test
    fun `opening the screen again does not read the article again`() = runTest {
        val vm = viewModel()

        vm.load(AnnouncementRef.Slug("libur-idul-adha-2026"))
        advanceUntilIdle()
        vm.load(AnnouncementRef.Slug("libur-idul-adha-2026"))
        advanceUntilIdle()

        assertEquals(1, repository.slugCalls.size)
    }

    /** The guard is per screen, not per slug: a second article gets its own ViewModel. */
    @Test
    fun `a different slug on the same ViewModel is still the same one read`() = runTest {
        val vm = viewModel()

        vm.load(AnnouncementRef.Slug("libur-idul-adha-2026"))
        advanceUntilIdle()
        vm.load(AnnouncementRef.Slug("jadwal-ujian-tengah-semester"))
        advanceUntilIdle()

        assertEquals(listOf("libur-idul-adha-2026"), repository.slugCalls)
    }

    @Test
    fun `a failed read becomes the error state and a toast`() = runTest {
        repository.detailAnswer = { Resource.Error("Konten tidak ditemukan (E-240003)") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.load(AnnouncementRef.Slug("sudah-dihapus"))
        advanceUntilIdle()

        assertEquals("Konten tidak ditemukan (E-240003)", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.announcement)
        assertEquals(
            listOf(AnnouncementDetailEffect.ShowToast("Konten tidak ditemukan (E-240003)")),
            effects,
        )
    }

    @Test
    fun `a post id is read by id and never by slug`() = runTest {
        val vm = viewModel()

        vm.load(AnnouncementRef.Id("post-1"))
        advanceUntilIdle()

        assertEquals(listOf("post-1"), repository.idCalls)
        assertTrue(repository.slugCalls.isEmpty())
        assertEquals("a1", vm.uiState.value.announcement?.id)
    }

    @Test
    fun `a slug is read by slug and never by id`() = runTest {
        val vm = viewModel()

        vm.load(AnnouncementRef.Slug("libur-idul-adha-2026"))
        advanceUntilIdle()

        assertEquals(listOf("libur-idul-adha-2026"), repository.slugCalls)
        assertTrue(repository.idCalls.isEmpty())
    }

    @Test
    fun `a post that is gone is the not-found state, with no error text and no toast`() = runTest {
        repository.detailAnswer = { Resource.Error("Konten tidak ditemukan (E-240003)", code = "E-240003") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.load(AnnouncementRef.Id("post-1"))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isNotFound)
        assertNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `a slug that is gone is the not-found state too`() = runTest {
        repository.detailAnswer = { Resource.Error("Konten tidak ditemukan (CR-240003)", code = "CR-240003") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.load(AnnouncementRef.Slug("sudah-dihapus"))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isNotFound)
        assertNull(vm.uiState.value.error)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `an ordinary error is not the not-found state and still toasts`() = runTest {
        repository.detailAnswer = { Resource.Error("Terjadi kesalahan server", code = "E-100001") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.load(AnnouncementRef.Id("post-1"))
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isNotFound)
        assertEquals("Terjadi kesalahan server", vm.uiState.value.error)
        assertEquals(listOf(AnnouncementDetailEffect.ShowToast("Terjadi kesalahan server")), effects)
    }

    @Test
    fun `a dismissed error stays dismissed`() = runTest {
        repository.detailAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        vm.load(AnnouncementRef.Slug("libur-idul-adha-2026"))
        advanceUntilIdle()

        vm.clearError()

        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `going back is an effect, not a state the screen has to remember`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.navigateBack()
        advanceUntilIdle()

        assertEquals(listOf(AnnouncementDetailEffect.NavigateBack), effects)
    }
}
