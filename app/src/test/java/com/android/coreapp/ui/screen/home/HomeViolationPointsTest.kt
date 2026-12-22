package com.android.coreapp.ui.screen.home

import com.android.core.common.Resource
import com.android.core.common.user.model.UserType
import com.android.coreapp.HomeViewModelHarness
import com.android.coreapp.currentUser
import com.android.coreapp.homeTest
import com.android.coreapp.resetProcessWideState
import com.android.coreapp.silenceAndroidLog
import com.android.coreapp.startHome
import com.android.feature.violation.domain.model.OwnViolationPoints
import io.mockk.coEvery
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** The Poin Pelanggaran card: a student's own total, asked of student accounts only (SG-669). */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViolationPointsTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = HomeViewModelHarness()

    private fun points(total: Int) = OwnViolationPoints(totalPoints = total, limit = 100)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        resetProcessWideState()
        unmockkAll()
    }

    private fun accountIs(type: UserType, cached: UserType = type) {
        coEvery { harness.sessionRepository.getCachedUserType() } returns cached.name
        harness.currentUserAnswer = { flowOf(Resource.Loading(), Resource.Success(currentUser(type))) }
    }

    @Test
    fun `a student sees their total, read once on open`() = harness.homeTest {
        val vm = startHome(harness)

        assertEquals(1, harness.violationPointsCalls.size)
        assertEquals(points(25), vm.uiState.value.shownViolationPoints)
    }

    @Test
    fun `a teacher never sends the request and gets no card`() = harness.homeTest {
        accountIs(UserType.TEACHER)

        val vm = startHome(harness)

        assertEquals(0, harness.violationPointsCalls.size)
        assertNull(vm.uiState.value.shownViolationPoints)
    }

    @Test
    fun `a student account without a student record gets no card`() = harness.homeTest {
        harness.violationPointsAnswer = { flowOf(Resource.Loading(), Resource.Success(null)) }

        val vm = startHome(harness)

        assertNull(vm.uiState.value.shownViolationPoints)
    }

    @Test
    fun `a clean record gets no card, as on iOS and the web`() = harness.homeTest {
        harness.violationPointsAnswer = { flowOf(Resource.Loading(), Resource.Success(points(0))) }

        val vm = startHome(harness)

        assertEquals(points(0), vm.uiState.value.violationPoints)
        assertNull(vm.uiState.value.shownViolationPoints)
    }

    @Test
    fun `pull to refresh reads the total again`() = harness.homeTest {
        val vm = startHome(harness)
        harness.violationPointsAnswer = { flowOf(Resource.Loading(), Resource.Success(points(40))) }

        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()

        assertEquals(2, harness.violationPointsCalls.size)
        assertEquals(points(40), vm.uiState.value.shownViolationPoints)
    }

    @Test
    fun `a failed refresh keeps the total already shown`() = harness.homeTest {
        val vm = startHome(harness)
        harness.violationPointsAnswer = { flowOf(Resource.Loading(), Resource.Error("Masalah koneksi internet")) }

        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()

        assertEquals(points(25), vm.uiState.value.shownViolationPoints)
    }

    @Test
    fun `a cached teacher the server calls a student is asked once the server answers`() = harness.homeTest {
        accountIs(UserType.STUDENT, cached = UserType.TEACHER)

        val vm = startHome(harness)

        assertEquals(1, harness.violationPointsCalls.size)
        assertEquals(points(25), vm.uiState.value.shownViolationPoints)
    }

    @Test
    fun `a cached student the server calls a teacher shows no card`() = harness.homeTest {
        accountIs(UserType.TEACHER, cached = UserType.STUDENT)

        val vm = startHome(harness)

        assertNull(vm.uiState.value.shownViolationPoints)
    }
}
