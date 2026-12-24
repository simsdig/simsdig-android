package com.android.feature.lms.ui.teacher.coursedetail

import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.assignment
import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.remote.dto.ReorderClassworkRequestDto
import com.android.feature.lms.data.repository.LmsRepositoryImpl
import com.android.feature.lms.domain.model.ClassworkKind
import com.android.feature.lms.domain.model.ClassworkKind.ASSIGNMENT
import com.android.feature.lms.domain.model.ClassworkKind.MATERIAL
import com.android.feature.lms.domain.model.ClassworkKind.QUIZ
import com.android.feature.lms.domain.model.ClassworkKind.TOPIC
import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.domain.repository.LmsRepository
import com.android.feature.lms.domain.usecase.GetCourseAssignmentsUseCase
import com.android.feature.lms.domain.usecase.GetCourseMaterialsUseCase
import com.android.feature.lms.domain.usecase.GetCourseQuizzesUseCase
import com.android.feature.lms.domain.usecase.GetCourseTopicsUseCase
import com.android.feature.lms.domain.usecase.ReorderClassworkUseCase
import com.android.feature.lms.errorEnvelope
import com.android.feature.lms.errorResponse
import com.android.feature.lms.material
import com.android.feature.lms.quiz
import com.android.feature.lms.record
import com.android.feature.lms.topic
import com.android.feature.lms.ui.coursedetail.ClassworkItem
import com.android.feature.lms.ui.coursedetail.ClassworkSection
import com.android.feature.lms.ui.coursedetail.DragReorderState
import io.mockk.coEvery
import io.mockk.mockk
import kotlin.math.abs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
import retrofit2.Response

private const val ROW = 100
private const val OFFLINE = "Masalah koneksi internet"

/** The class starts as Bab 1 (materials A, B, C), Bab 2 (assignment X, quiz Q) and the empty Bab 3. */
@OptIn(ExperimentalCoroutinesApi::class)
class TeacherCourseDetailReorderTest {

    private val dispatcher = StandardTestDispatcher()

    /** Keeps what it is sent, as Core does: only what is in the request changes, and the last request wins. */
    private val server = listOf(
        ReorderClassworkEntry(TOPIC, "bab-1", 0, null),
        ReorderClassworkEntry(TOPIC, "bab-2", 1, null),
        ReorderClassworkEntry(TOPIC, "bab-3", 2, null),
        ReorderClassworkEntry(MATERIAL, "A", 0, "bab-1"),
        ReorderClassworkEntry(MATERIAL, "B", 1, "bab-1"),
        ReorderClassworkEntry(MATERIAL, "C", 2, "bab-1"),
        ReorderClassworkEntry(ASSIGNMENT, "X", 0, "bab-2"),
        ReorderClassworkEntry(QUIZ, "Q", 1, "bab-2"),
    ).associateByTo(mutableMapOf()) { it.id }

    private val repository = FakeLmsRepository().apply {
        topicsAnswer = { Resource.Success(stored(TOPIC).map { topic(it.id, it.order) }) }
        materialsAnswer = { Resource.Success(stored(MATERIAL).map { material(it.id, it.topicId, it.order) }) }
        assignmentsAnswer = { Resource.Success(stored(ASSIGNMENT).map { assignment(it.id, it.topicId, it.order) }) }
        quizzesAnswer = { Resource.Success(stored(QUIZ).map { quiz(it.id).copy(topicId = it.topicId, order = it.order) }) }
        reorderAnswer = ::save
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---- a page with gestures ----

    /** One topic: with more of them the column of topics hid the fault, because it kept showing the first order. */
    @Test
    fun `dragging A, C and A again saves the order on screen each time`() = runTest {
        server -= setOf("X", "Q")
        val vm = opened()
        val page = Page(vm)

        page.drag("bab-1", "m-A", 1)
        advanceUntilIdle()
        assertEquals(listOf("B", "A", "C"), storedIn("bab-1"))

        page.drag("bab-1", "m-C", -1)
        advanceUntilIdle()
        assertEquals(listOf("B", "C", "A"), storedIn("bab-1"))

        page.drag("bab-1", "m-A", -1)
        advanceUntilIdle()
        assertEquals(listOf("B", "A", "C"), storedIn("bab-1"))
        assertEquals(listOf("m-B", "m-A", "m-C"), page.shows("bab-1"))
    }

    @Test
    fun `an item moved to another topic does not come back when a row of the old topic is dragged`() = runTest {
        val vm = opened()
        val page = Page(vm)
        page.drag("bab-1", "m-B", 1)
        vm.moveClasswork("m-A", "bab-2", toFront = true)
        advanceUntilIdle()
        assertEquals(listOf("m-C", "m-B"), page.shows("bab-1"))

        page.drag("bab-1", "m-B", -1)
        advanceUntilIdle()

        assertEquals(listOf("B", "C"), storedIn("bab-1"))
        assertEquals(listOf("A", "X", "Q"), storedIn("bab-2"))
        assertEquals(listOf("m-A", "a-X", "q-Q"), page.shows("bab-2"))
    }

    // ---- what is saved ----

    @Test
    fun `a drag that still names an item of another topic leaves it there`() = runTest {
        val vm = opened()
        vm.moveClasswork("m-B", "bab-2", toFront = true)
        advanceUntilIdle()

        vm.reorderSection("bab-1", listOf("m-C", "m-B", "m-A"))
        advanceUntilIdle()

        assertEquals(listOf("C", "A"), storedIn("bab-1"))
        assertEquals(listOf("B", "X", "Q"), storedIn("bab-2"))
        assertEquals(listOf("C", "A"), repository.reorders.last().map { it.id })
    }

    @Test
    fun `a drag that names a deleted item and misses a new one saves the items there are`() = runTest {
        val vm = opened()
        server.remove("B")
        server["N"] = ReorderClassworkEntry(MATERIAL, "N", 0, "bab-1")
        vm.refresh()
        advanceUntilIdle()

        vm.reorderSection("bab-1", listOf("m-C", "m-B", "m-A"))
        advanceUntilIdle()

        assertEquals(listOf("C", "A", "N"), repository.reorders.single().map { it.id })
        assertEquals(listOf(0, 1, 2), repository.reorders.single().map { it.order })
    }

    @Test
    fun `a move to another topic is one save with both topics whole`() = runTest {
        val vm = opened()

        vm.moveClasswork("m-A", "bab-2", toFront = false)
        advanceUntilIdle()

        assertEquals(
            setOf(
                ReorderClassworkEntry(MATERIAL, "B", 0, "bab-1"),
                ReorderClassworkEntry(MATERIAL, "C", 1, "bab-1"),
                ReorderClassworkEntry(ASSIGNMENT, "X", 0, "bab-2"),
                ReorderClassworkEntry(QUIZ, "Q", 1, "bab-2"),
                ReorderClassworkEntry(MATERIAL, "A", 2, "bab-2"),
            ),
            repository.reorders.single().toSet(),
        )
    }

    @Test
    fun `two items moved by the sheet both stay, even when the second one names the old section`() = runTest {
        val vm = opened()
        val before = vm.section("bab-1")!!

        vm.requestMoveToTopic(before.items[0], before)
        vm.confirmMoveToTopic("bab-3")
        advanceUntilIdle()
        vm.requestMoveToTopic(before.items[1], before)
        vm.confirmMoveToTopic("untopiced")
        advanceUntilIdle()

        assertEquals(listOf("C"), storedIn("bab-1"))
        assertEquals(listOf("A"), storedIn("bab-3"))
        assertEquals(listOf("B"), storedIn(null))
        assertNull(vm.uiState.value.moveSheetTarget)
    }

    @Test
    fun `reordered topics are saved without the empty one the screen does not show`() = runTest {
        val vm = opened()

        vm.reorderSections(listOf("bab-2", "bab-1"))
        advanceUntilIdle()

        assertEquals(listOf("bab-2", "bab-1"), vm.uiState.value.classworkSections.map { it.id })
        assertEquals(
            listOf(ReorderClassworkEntry(TOPIC, "bab-2", 0, null), ReorderClassworkEntry(TOPIC, "bab-1", 1, null)),
            repository.reorders.single(),
        )
    }

    @Test
    fun `a move that changes nothing is not sent`() = runTest {
        val vm = opened()

        vm.moveClasswork("m-A", "bab-1", toFront = true)
        vm.moveClasswork("m-gone", "bab-2", toFront = true)
        advanceUntilIdle()

        assertTrue(repository.reorders.isEmpty())
    }

    // ---- one save at a time ----

    @Test
    fun `drags during a save go out after it as one save with the latest order`() = runTest {
        val vm = opened()
        val firstSave = held { vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C")) }

        vm.reorderSection("bab-1", listOf("m-B", "m-C", "m-A"))
        vm.reorderSection("bab-1", listOf("m-C", "m-B", "m-A"))
        advanceUntilIdle()
        assertEquals("the server keeps what arrives last, so only one may run", 1, repository.reorders.size)

        firstSave.complete(Unit)
        advanceUntilIdle()

        assertEquals(2, repository.reorders.size)
        assertEquals(listOf("C", "B", "A"), storedIn("bab-1"))
        assertEquals(listOf("m-C", "m-B", "m-A"), vm.itemsIn("bab-1"))
    }

    @Test
    fun `drags in two topics and of a topic during a save are all kept`() = runTest {
        val vm = opened()
        val firstSave = held { vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C")) }

        vm.reorderSection("bab-2", listOf("q-Q", "a-X"))
        vm.reorderSections(listOf("bab-2", "bab-1"))
        firstSave.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("B", "A", "C"), storedIn("bab-1"))
        assertEquals(listOf("Q", "X"), storedIn("bab-2"))
        assertEquals(listOf("bab-2", "bab-1"), vm.uiState.value.classworkSections.map { it.id })
        assertEquals(0, server.getValue("bab-2").order)
    }

    @Test
    fun `leaving the class does not drop the drag that waits for a running save`() = runTest {
        val vm = opened()
        val firstSave = held { vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C")) }
        vm.reorderSection("bab-1", listOf("m-B", "m-C", "m-A"))

        vm.viewModelScope.cancel()
        firstSave.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("B", "C", "A"), storedIn("bab-1"))
    }

    // ---- a save that fails ----

    @Test
    fun `a failed save goes back to the last saved order and says so`() = runTest {
        val vm = opened()
        val effects = record(vm.effect)
        vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C"))
        advanceUntilIdle()

        failEverything()
        vm.moveClasswork("m-A", "bab-2", toFront = true)
        advanceUntilIdle()

        assertEquals(listOf("m-B", "m-A", "m-C"), vm.itemsIn("bab-1"))
        assertEquals(listOf("a-X", "q-Q"), vm.itemsIn("bab-2"))
        assertEquals(listOf(TeacherCourseDetailEffect.ShowToast(OFFLINE)), effects)
    }

    /** The settings screen covers this one, so nobody collects until the teacher is back. */
    @Test
    fun `a save that fails while the screen is covered is told afterwards`() = runTest {
        val vm = opened()
        repository.reorderAnswer = { Resource.Error(OFFLINE) }
        vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C"))
        advanceUntilIdle()

        val effects = record(vm.effect)
        runCurrent()

        assertEquals(listOf(TeacherCourseDetailEffect.ShowToast(OFFLINE)), effects)
    }

    @Test
    fun `a failed save with a newer drag on screen is carried by the next one`() = runTest {
        val vm = opened()
        val effects = record(vm.effect)
        repository.reorderAnswer = { items ->
            if (repository.reorders.size == 1) Resource.Error(OFFLINE) else save(items)
        }
        val firstSave = held { vm.moveClasswork("m-A", "bab-2", toFront = true) }
        vm.reorderSection("bab-1", listOf("m-C", "m-B"))

        firstSave.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("C", "B"), storedIn("bab-1"))
        assertEquals(listOf("A", "X", "Q"), storedIn("bab-2"))
        assertEquals(listOf("m-C", "m-B"), vm.itemsIn("bab-1"))
        assertTrue("nothing was lost, so there is nothing to say", effects.isEmpty())
    }

    @Test
    fun `a save whose answer was lost shows what the server really has`() = runTest {
        val vm = opened()
        repository.reorderAnswer = { items -> save(items).let { Resource.Error(OFFLINE) } }

        vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C"))
        advanceUntilIdle()

        assertEquals(listOf("B", "A", "C"), storedIn("bab-1"))
        assertEquals(listOf("m-B", "m-A", "m-C"), vm.itemsIn("bab-1"))
    }

    @Test
    fun `after a failed save the next drag is saved again`() = runTest {
        val vm = opened()
        repository.reorderAnswer = { Resource.Error(OFFLINE) }
        vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C"))
        advanceUntilIdle()

        repository.reorderAnswer = ::save
        vm.reorderSection("bab-1", listOf("m-A", "m-C", "m-B"))
        advanceUntilIdle()

        assertEquals(listOf("A", "C", "B"), storedIn("bab-1"))
    }

    @Test
    fun `a drag back after a save whose answer was lost is sent as well`() = runTest {
        val vm = opened()
        val effects = record(vm.effect)
        repository.reorderAnswer = { items ->
            save(items).let { if (repository.reorders.size == 1) Resource.Error(OFFLINE) else it }
        }
        val firstSave = held { vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C")) }
        vm.reorderSection("bab-1", listOf("m-A", "m-B", "m-C"))

        firstSave.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("A", "B", "C"), storedIn("bab-1"))
        assertEquals(listOf("m-A", "m-B", "m-C"), vm.itemsIn("bab-1"))
        assertTrue("nothing was lost, so there is nothing to say", effects.isEmpty())
    }

    @Test
    fun `a save that throws is a failed save, and the next drag is sent`() = runTest {
        val vm = opened()
        val effects = record(vm.effect)
        repository.reorderAnswer = { throw IllegalStateException("boom") }
        vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C"))
        advanceUntilIdle()
        assertEquals(listOf("m-A", "m-B", "m-C"), vm.itemsIn("bab-1"))
        assertEquals(listOf(TeacherCourseDetailEffect.ShowToast("Gagal menyimpan urutan")), effects)

        repository.reorderAnswer = ::save
        vm.reorderSection("bab-1", listOf("m-A", "m-C", "m-B"))
        advanceUntilIdle()

        assertEquals(listOf("A", "C", "B"), storedIn("bab-1"))
    }

    // ---- what Core answers, through the real repository: it emits an HTTP error inside its own try ----

    @Test
    fun `a server error is a failed save, and the next drag is sent`() =
        answeredWith(errorResponse(500), "Terjadi kesalahan server")

    @Test
    fun `a refusal says why, and the next drag is sent`() = answeredWith(
        errorResponse(400, errorEnvelope("E-260010", message = "Item tidak ada di kelas ini")),
        "Item tidak ada di kelas ini (E-260010)",
    )

    @Test
    fun `an error body that is not JSON is a failed save, and the next drag is sent`() =
        answeredWith(errorResponse(502, "<html>Bad Gateway</html>"), "Terjadi kesalahan server")

    @Test
    fun `an error body that is cut off is a failed save, and the next drag is sent`() =
        answeredWith(errorResponse(400, """{"success":false,"errors":[{"co"""), "Terjadi kesalahan tidak terduga")

    private fun answeredWith(failure: Response<Unit>, message: String) = runTest {
        val api = mockk<LmsApiService>()
        val sent = mutableListOf<ReorderClassworkRequestDto>()
        val answers = ArrayDeque(listOf(failure, Response.success(Unit)))
        coEvery { api.reorderClasswork("course-1", capture(sent)) } answers { answers.removeFirst() }
        val vm = opened(reorderRepository = LmsRepositoryImpl(api, uploadClient = mockk()))
        val effects = record(vm.effect)

        vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C"))
        advanceUntilIdle()
        assertEquals(listOf("m-A", "m-B", "m-C"), vm.itemsIn("bab-1"))
        assertEquals(listOf(TeacherCourseDetailEffect.ShowToast(message)), effects)

        vm.reorderSection("bab-1", listOf("m-A", "m-C", "m-B"))
        advanceUntilIdle()
        assertEquals(listOf("A", "C", "B"), sent.last().items.map { it.id })
        assertEquals(2, sent.size)
        assertEquals(listOf("m-A", "m-C", "m-B"), vm.itemsIn("bab-1"))
    }

    // ---- lists that arrive around a save ----

    @Test
    fun `a list that arrives during a save waits, and is read again after it`() = runTest {
        val vm = opened()
        val save = held { vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C")) }

        vm.refresh()
        advanceUntilIdle()
        assertEquals("the list was read before the save", listOf("m-B", "m-A", "m-C"), vm.itemsIn("bab-1"))
        assertTrue(vm.uiState.value.isRefreshing)

        server["D"] = ReorderClassworkEntry(MATERIAL, "D", 3, "bab-1")
        save.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("m-B", "m-A", "m-C", "m-D"), vm.itemsIn("bab-1"))
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a list asked for before a drag and answered after its save is read again`() = runTest {
        val vm = opened()
        val oldAnswer = repository.materialsAnswer()
        val currentAnswer = repository.materialsAnswer
        var reads = 0
        repository.materialsAnswer = { if (reads++ == 0) oldAnswer else currentAnswer() }
        val refresh = held { vm.refresh() }

        vm.reorderSection("bab-1", listOf("m-B", "m-A", "m-C"))
        advanceUntilIdle()
        refresh.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("m-B", "m-A", "m-C"), vm.itemsIn("bab-1"))
        assertEquals(2, reads)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `nothing can be moved while a list is missing`() = runTest {
        val quizzes = repository.quizzesAnswer
        repository.quizzesAnswer = { Resource.Error(OFFLINE) }
        val vm = opened()
        val effects = record(vm.effect)
        val section = vm.section("bab-1")!!

        vm.requestMoveToTopic(section.items.first(), section)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isClassworkComplete)
        assertNull(vm.uiState.value.moveSheetTarget)
        assertEquals(
            listOf(TeacherCourseDetailEffect.ShowToast("Daftar pembelajaran belum dimuat lengkap. Muat ulang, lalu coba lagi.")),
            effects,
        )

        repository.quizzesAnswer = quizzes
        vm.refresh()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isClassworkComplete)
    }

    // ---- helpers ----

    /** The page as `ClassworkSectionList` builds it: a column of rows per topic, in a column of topics if there are more. */
    private inner class Page(private val vm: TeacherCourseDetailViewModel) {
        private val topics = DragReorderState(vm.uiState.value.classworkSections) { it.id }
        private val rows = mutableMapOf<String, DragReorderState<ClassworkItem>>()

        private fun rowsOf(sectionId: String): DragReorderState<ClassworkItem> {
            val sections = vm.uiState.value.classworkSections
            topics.sync(sections)
            val items = (if (sections.size > 1) topics.order else sections).first { it.id == sectionId }.items
            return rows.getOrPut(sectionId) { DragReorderState(items) { it.id } }.apply {
                sync(items)
                items.forEach { measured(it.id, ROW) }
            }
        }

        fun shows(sectionId: String): List<String> = rowsOf(sectionId).order.map { it.id }

        fun drag(sectionId: String, itemId: String, places: Int) = with(rowsOf(sectionId)) {
            start(itemId)
            repeat(abs(places)) { drag(itemId, if (places > 0) ROW.toFloat() else -ROW.toFloat()) }
            drop(itemId)?.let { newOrder -> vm.reorderSection(sectionId, newOrder.map { it.id }) }
        }
    }

    private fun stored(kind: ClassworkKind) = server.values.filter { it.kind == kind }

    private fun storedIn(topicId: String?): List<String> =
        server.values.filter { it.kind != TOPIC && it.topicId == topicId }.sortedBy { it.order }.map { it.id }

    private fun save(items: List<ReorderClassworkEntry>): Resource<Unit> {
        items.forEach { server[it.id] = it }
        return Resource.Success(Unit)
    }

    private fun failEverything() {
        repository.reorderAnswer = { Resource.Error(OFFLINE) }
        repository.topicsAnswer = { Resource.Error(OFFLINE) }
        repository.materialsAnswer = { Resource.Error(OFFLINE) }
        repository.assignmentsAnswer = { Resource.Error(OFFLINE) }
        repository.quizzesAnswer = { Resource.Error(OFFLINE) }
    }

    /** Runs [ask] and holds the answer to it, and to nothing asked later, until the result is completed. */
    private fun TestScope.held(ask: () -> Unit): CompletableDeferred<Unit> {
        val gate = CompletableDeferred<Unit>()
        repository.inFlight = gate
        ask()
        runCurrent()
        repository.inFlight = null
        return gate
    }

    private fun TeacherCourseDetailViewModel.section(id: String): ClassworkSection? =
        uiState.value.classworkSections.firstOrNull { it.id == id }

    private fun TeacherCourseDetailViewModel.itemsIn(sectionId: String): List<String> =
        section(sectionId)?.items.orEmpty().map { it.id }

    private fun TestScope.opened(reorderRepository: LmsRepository = repository): TeacherCourseDetailViewModel {
        val vm = TeacherCourseDetailViewModel(
            getCourseDetailUseCase = mockk(relaxed = true),
            getCourseMembersUseCase = mockk(relaxed = true),
            getCourseProgressUseCase = mockk(relaxed = true),
            getCourseGradebookUseCase = mockk(relaxed = true),
            exportCourseReportUseCase = mockk(relaxed = true),
            getCourseMaterialsUseCase = GetCourseMaterialsUseCase(repository),
            getCourseAssignmentsUseCase = GetCourseAssignmentsUseCase(repository),
            getCourseTopicsUseCase = GetCourseTopicsUseCase(repository),
            getCourseQuizzesUseCase = GetCourseQuizzesUseCase(repository),
            reorderClassworkUseCase = ReorderClassworkUseCase(reorderRepository),
        )
        vm.load("course-1")
        vm.selectTab(TeacherCourseTab.MATERIALS)
        advanceUntilIdle()
        return vm
    }
}
