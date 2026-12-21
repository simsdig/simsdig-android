package com.android.feature.violation.ui.points

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.feature.violation.domain.model.ClassOption
import com.android.feature.violation.domain.model.StudentPoints
import com.android.feature.violation.domain.model.StudentPointsFilter
import com.android.feature.violation.domain.model.ViolationPage
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.usecase.GetClassOptionsUseCase
import com.android.feature.violation.domain.usecase.GetStudentPointsUseCase
import com.android.feature.violation.failure
import com.android.feature.violation.studentPoints
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViolationPointsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val getPoints = mockk<GetStudentPointsUseCase>()
    private val getClasses = mockk<GetClassOptionsUseCase>()
    private val ability = MutableStateFlow(Ability.from(listOf("manage:violation")))
    private val session = mockk<SessionRepository> { every { getAbilityFlow() } returns ability }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { getClasses() } returns flow {
            emit(Resource.Loading())
            emit(Resource.Success(listOf(ClassOption("c2", "XI IPS 2"), ClassOption("c1", "X IPA 1"))))
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun answer(page: Int, vararg rows: StudentPoints, hasMore: Boolean = false) {
        every { getPoints(any(), page, ViolationRules.DEFAULT_PAGE_SIZE) } returns flow {
            emit(Resource.Loading())
            emit(Resource.Success(ViolationPage(items = rows.toList(), page = page, total = rows.size, hasMore = hasMore)))
        }
    }

    private fun viewModel() = ViolationPointsViewModel(getPoints, getClasses, session)

    @Test
    fun `the ranking loads in Core's order`() {
        answer(1, studentPoints("a", 100), studentPoints("b", 20))

        val state = viewModel().uiState.value

        assertEquals(listOf("a", "b"), state.students.map { it.studentId })
        assertFalse(state.isLoading)
    }

    @Test
    fun `the rombel filter is offered only with read class`() {
        answer(1)
        assertFalse(viewModel().uiState.value.showsClassFilter)
        verify(exactly = 0) { getClasses() }

        ability.value = Ability.from(listOf("manage:violation", "read:class"))
        val state = viewModel().uiState.value

        assertTrue(state.showsClassFilter)
        assertEquals(listOf("X IPA 1", "XI IPS 2"), state.classes.map { it.name })
    }

    @Test
    fun `filters restart from the first page with what Core understands`() {
        answer(1)
        val vm = viewModel()

        vm.onClassSelected("c1")
        vm.onAtLimitToggled()
        vm.onSearchChange("an")
        vm.onSearchChange("andi")

        verify { getPoints(StudentPointsFilter(classId = "c1"), 1, any()) }
        verify { getPoints(StudentPointsFilter(classId = "c1", atLimitOnly = true), 1, any()) }
        verify(exactly = 0) { getPoints(StudentPointsFilter(search = "an", classId = "c1", atLimitOnly = true), any(), any()) }
        verify { getPoints(StudentPointsFilter(search = "andi", classId = "c1", atLimitOnly = true), 1, any()) }
    }

    @Test
    fun `scrolling on appends the next page`() {
        answer(1, studentPoints("a"), hasMore = true)
        answer(2, studentPoints("b"))
        val vm = viewModel()

        vm.loadMore()

        assertEquals(listOf("a", "b"), vm.uiState.value.students.map { it.studentId })
        assertFalse(vm.uiState.value.hasMore)
    }

    @Test
    fun `a failed first page offers a retry`() {
        every { getPoints(any(), 1, any()) } returns flow {
            emit(Resource.Loading())
            emit(failure<ViolationPage<StudentPoints>>("Masalah koneksi internet"))
        }

        assertTrue(viewModel().uiState.value.showsFullScreenError)
    }

    @Test
    fun `a refresh keeps the rows until the new page lands`() {
        answer(1, studentPoints("a", 10))
        val vm = viewModel()
        answer(1, studentPoints("a", 5))

        vm.refresh()

        assertEquals(5, vm.uiState.value.students.single().points)
        assertFalse(vm.uiState.value.isRefreshing)
    }
}
