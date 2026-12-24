package com.android.feature.letter.ui.list

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SyncSessionUseCase
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.user.UserRepository
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.FakeOutgoingLetterRepository
import com.android.feature.letter.domain.model.LetterPage
import com.android.feature.letter.domain.model.outgoing.SharedDocument
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.domain.usecase.GetLetterApprovalsUseCase
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingRolesUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetSharedDocumentsUseCase
import com.android.feature.letter.letter
import com.android.feature.letter.record
import com.android.feature.letter.silenceAndroidLog
import com.android.feature.letter.ui.components.DocumentSource
import io.mockk.every
import io.mockk.mockk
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

/** The Dokumen tab: my finished requests merged with the shared letters, paged and newest first. */
@OptIn(ExperimentalCoroutinesApi::class)
class LetterListViewModelDocumentsTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLetterRepository()
    private val outgoing = FakeOutgoingLetterRepository()
    private val users: UserRepository = mockk(relaxed = true)
    private val schoolTimeZone = SchoolTimeZone(school = { null })
    private val session: SessionRepository = mockk(relaxed = true) {
        every { getAbilityFlow() } returns MutableStateFlow(Ability.EMPTY)
    }

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LetterListViewModel(
        getUserLettersUseCase = GetUserLettersUseCase(repository),
        sessionRepository = session,
        syncSessionUseCase = SyncSessionUseCase(users, session),
        getSharedDocumentsUseCase = GetSharedDocumentsUseCase(outgoing),
        getLetterApprovalsUseCase = GetLetterApprovalsUseCase(repository),
        getOutgoingRolesUseCase = GetOutgoingRolesUseCase(outgoing),
        schoolTimeZone = schoolTimeZone,
    )

    private fun shared(
        id: String,
        completedAt: String? = "2026-11-21T03:00:00.000Z",
        validity: LetterValidity? = LetterValidity.VALID,
        subject: String = "Undangan $id",
    ) = SharedDocument(
        id = id, subject = subject, number = "421/$id", letterDate = "2026-11-20", typeName = "Surat Undangan",
        signedFileKey = "outgoing/$id.pdf", validity = validity, completedAt = completedAt,
    )

    private fun page(items: List<SharedDocument>, page: Int = 1, hasMore: Boolean = false) =
        Resource.Success(LetterPage(items, page, items.size, hasMore))

    private fun ownDone(id: String, updatedAt: String) = letter(
        id = id, subject = "Ket. Aktif $id", status = "APPROVED", updatedAt = updatedAt,
    )

    @Test
    fun `the shared letters are not read until Dokumen opens`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(emptyList<Int>(), outgoing.sharedCalls)

        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        assertEquals(listOf(1), outgoing.sharedCalls)
        // Opening it a second time does not read again.
        vm.selectTab(LetterListTab.REQUESTS)
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()
        assertEquals(listOf(1), outgoing.sharedCalls)
    }

    @Test
    fun `my finished requests and the shared letters merge newest first`() = runTest {
        repository.lettersAnswer = {
            Resource.Success(
                listOf(
                    ownDone("l-1", updatedAt = "2026-11-22T01:00:00.000Z"),
                    ownDone("l-2", updatedAt = "2026-11-18T01:00:00.000Z"),
                    letter(id = "l-3", status = "PROCESS"),
                    letter(id = "l-4", status = "APPROVED", fulfillment = Fulfillment.APPOINTMENT),
                )
            )
        }
        outgoing.sharedAnswer = { page(listOf(shared("ol-1"), shared("ol-2", completedAt = "2026-11-23T01:00:00.000Z"))) }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        val documents = vm.uiState.value.documents

        assertEquals(listOf("shared:ol-2", "request:l-1", "shared:ol-1", "request:l-2"), documents.map { it.key })
        assertEquals(DocumentSource.REQUEST, documents[1].source)
        assertEquals(DocumentSource.SHARED, documents[0].source)
    }

    @Test
    fun `both kinds of document are dated by the school's day`() = runTest {
        // 15:30Z is 00:30 of the next day in WIT, and still 23:30 of the same day in WITA.
        schoolTimeZone.onSchoolZone("Asia/Jayapura")
        repository.lettersAnswer = { Resource.Success(listOf(ownDone("l-1", updatedAt = "2026-11-21T15:30:00.000Z"))) }
        outgoing.sharedAnswer = { page(listOf(shared("ol-1").copy(number = null, letterDate = "2026-11-19T15:30:00.000Z"))) }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        assertEquals(
            mapOf("request:l-1" to "22 Nov 2026", "shared:ol-1" to "20 Nov 2026"),
            vm.uiState.value.documents.associate { it.key to it.detail },
        )
    }

    @Test
    fun `an invalid letter keeps its validity on the row`() = runTest {
        outgoing.sharedAnswer = { page(listOf(shared("ol-1", validity = LetterValidity.INVALID))) }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        assertEquals(LetterValidity.INVALID, vm.uiState.value.documents.single().validity)
    }

    @Test
    fun `the next page is appended once, and only while there is more`() = runTest {
        outgoing.sharedAnswer = { p ->
            if (p == 1) page(listOf(shared("ol-1")), page = 1, hasMore = true) else page(listOf(shared("ol-2")), page = 2)
        }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        vm.loadMoreDocuments()
        vm.loadMoreDocuments()
        advanceUntilIdle()
        vm.loadMoreDocuments()
        advanceUntilIdle()

        assertEquals(listOf(1, 2), outgoing.sharedCalls)
        assertEquals(setOf("shared:ol-1", "shared:ol-2"), vm.uiState.value.documents.map { it.key }.toSet())
        assertFalse(vm.uiState.value.shared.hasMore)
    }

    @Test
    fun `a slow later page cannot put old rows back after a refresh`() = runTest {
        outgoing.sharedAnswer = { p ->
            if (p == 1) page(listOf(shared("ol-1")), page = 1, hasMore = true) else page(listOf(shared("ol-2")), page = 2)
        }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        outgoing.sharedGate = gate
        vm.loadMoreDocuments()
        advanceUntilIdle()

        outgoing.sharedGate = null
        outgoing.sharedAnswer = { page(listOf(shared("ol-9"))) }
        vm.refresh()
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("shared:ol-9"), vm.uiState.value.documents.map { it.key })
        assertFalse(vm.uiState.value.shared.isLoadingMore)
    }

    @Test
    fun `a failed first read is an error with nothing to show, and retry reads again`() = runTest {
        outgoing.sharedAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.documentsError)
        assertEquals(listOf(LetterListEffect.ShowToast("Masalah koneksi internet")), effects)

        outgoing.sharedAnswer = { page(listOf(shared("ol-1"))) }
        vm.retryDocuments()
        advanceUntilIdle()

        assertNull(vm.uiState.value.documentsError)
        assertEquals(1, vm.uiState.value.documents.size)
    }

    @Test
    fun `my own documents still show when the shared read fails`() = runTest {
        repository.lettersAnswer = { Resource.Success(listOf(ownDone("l-1", "2026-11-22T01:00:00.000Z"))) }
        outgoing.sharedAnswer = { Resource.Error("Gagal") }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        assertNull(vm.uiState.value.documentsError)
        assertEquals(1, vm.uiState.value.documents.size)
    }

    @Test
    fun `my own requests that could not be read make Dokumen a failed page, and Coba Lagi reads them too`() = runTest {
        repository.lettersAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.documentsError)

        repository.lettersAnswer = { Resource.Success(listOf(ownDone("l-1", "2026-11-22T01:00:00.000Z"))) }
        vm.retryDocuments()
        advanceUntilIdle()

        assertNull(vm.uiState.value.documentsError)
        assertEquals(listOf("request:l-1"), vm.uiState.value.documents.map { it.key })
    }

    @Test
    fun `Coba Lagi asks the server, not the empty list saved before the connection dropped`() = runTest {
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        // As the repository does: a failed refresh leaves the saved list for whoever does not force the read.
        repository.lettersAnswer = {
            if (repository.userLetterCalls.last()) Resource.Error("Masalah koneksi internet") else Resource.Success(emptyList())
        }
        vm.refresh()
        advanceUntilIdle()
        vm.retryDocuments()
        advanceUntilIdle()

        assertEquals(listOf(false, true, true), repository.userLetterCalls)
        assertEquals("Masalah koneksi internet", vm.uiState.value.documentsError)
        assertEquals("Masalah koneksi internet", vm.uiState.value.loadError)
    }

    @Test
    fun `a retry shows no error while my own requests are still on their way`() = runTest {
        repository.lettersAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        // The shared letters answer first: my own are tried three times before they give up.
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        repository.lettersGate = gate
        vm.retryDocuments()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.shared.isLoading)
        assertTrue(vm.uiState.value.isDocumentsLoading)
        assertNull(vm.uiState.value.documentsError)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.documentsError)
    }

    @Test
    fun `Dokumen without my own requests is no failure when only a refresh of them failed`() = runTest {
        repository.lettersAnswer = { Resource.Success(listOf(letter(id = "l-3", status = "PROCESS"))) }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        repository.lettersAnswer = { Resource.Error("Masalah koneksi internet") }
        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.documents.isEmpty())
        assertNull(vm.uiState.value.documentsError)
    }

    @Test
    fun `Coba Lagi leaves my own requests alone when only the shared letters failed`() = runTest {
        outgoing.sharedAnswer = { Resource.Error("Gagal") }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()
        assertEquals("Gagal", vm.uiState.value.documentsError)

        vm.retryDocuments()
        advanceUntilIdle()

        assertEquals(1, repository.userLetterCalls.size)
        assertEquals(listOf(1, 1), outgoing.sharedCalls)
    }

    @Test
    fun `a failed Dokumen keeps its error while a pull to refresh asks again`() = runTest {
        outgoing.sharedAnswer = { Resource.Error("Gagal") }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        outgoing.sharedGate = gate
        outgoing.sharedAnswer = { page(emptyList()) }
        vm.refresh()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.shared.isRefreshing)
        assertEquals("Gagal", vm.uiState.value.documentsError)

        gate.complete(Unit)
        advanceUntilIdle()
        assertNull("read, and really empty", vm.uiState.value.documentsError)
    }

    @Test
    fun `a search without a match is a failure only while the shared letters never arrived`() = runTest {
        repository.lettersAnswer = { Resource.Success(listOf(ownDone("l-1", "2026-11-22T01:00:00.000Z"))) }
        outgoing.sharedAnswer = { Resource.Error("Gagal") }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()
        vm.updateSearchQuery("tidak ada")
        assertEquals("the match may be among the letters that are missing", "Gagal", vm.uiState.value.documentsError)

        outgoing.sharedAnswer = { page(listOf(shared("ol-1"))) }
        vm.retryDocuments()
        advanceUntilIdle()
        outgoing.sharedAnswer = { Resource.Error("Gagal") }
        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.documents.isEmpty())
        assertNull(vm.uiState.value.documentsError)
    }

    @Test
    fun `a pull to refresh re-reads the first page and drops the stale rows`() = runTest {
        outgoing.sharedAnswer = { page(listOf(shared("ol-1"))) }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        outgoing.sharedAnswer = { page(listOf(shared("ol-9"))) }
        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf("shared:ol-9"), vm.uiState.value.documents.map { it.key })
        assertFalse(vm.uiState.value.shared.isRefreshing)
    }

    @Test
    fun `the search box narrows the documents by title, type and number`() = runTest {
        outgoing.sharedAnswer = { page(listOf(shared("ol-1", subject = "Rapat Wali"), shared("ol-2", subject = "Tugas Guru"))) }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()

        vm.updateSearchQuery("rapat")
        assertEquals(listOf("shared:ol-1"), vm.uiState.value.documents.map { it.key })

        vm.updateSearchQuery("421/ol-2")
        assertEquals(listOf("shared:ol-2"), vm.uiState.value.documents.map { it.key })

        vm.updateSearchQuery("")
        assertEquals(2, vm.uiState.value.documents.size)
    }

    @Test
    fun `a tap opens the request detail or the outgoing detail by source`() = runTest {
        repository.lettersAnswer = { Resource.Success(listOf(ownDone("l-1", "2026-11-22T01:00:00.000Z"))) }
        outgoing.sharedAnswer = { page(listOf(shared("ol-1"))) }
        val vm = viewModel()
        vm.selectTab(LetterListTab.DOCUMENTS)
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.uiState.value.documents.forEach { vm.onDocumentClick(it) }
        advanceUntilIdle()

        assertTrue(LetterListEffect.NavigateToDetail("l-1") in effects)
        assertTrue(LetterListEffect.NavigateToOutgoingDetail("ol-1") in effects)
    }

    @Test
    fun `a filter maps to its stages and the unknown one shows everything`() {
        assertEquals(
            setOf(
                com.android.feature.letter.domain.model.request.RequestStage.SUBMITTED,
                com.android.feature.letter.domain.model.request.RequestStage.APPROVED_AWAITING_TU,
                com.android.feature.letter.domain.model.request.RequestStage.PROCESSING,
            ),
            LetterListFilter.PROCESSING.stages,
        )
        assertEquals(LetterListFilter.ALL, LetterListFilter.fromLabel("tidak ada"))
        assertEquals(LetterListFilter.AWAITING_APPROVAL, LetterListFilter.fromLabel("Menunggu persetujuan"))
    }
}
