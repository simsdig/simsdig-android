package com.android.feature.studentcard.ui.card

import com.android.feature.studentcard.data.remote.StudentCardApiService
import com.android.feature.studentcard.data.remote.dto.StudentCardEligibilityResponse
import com.android.feature.studentcard.data.repository.StudentCardRepositoryImpl
import com.android.feature.studentcard.domain.usecase.GetStudentCardEligibilityUseCase
import com.android.feature.studentcard.domain.usecase.GetStudentCardUseCase
import com.google.gson.Gson
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

/** From the body of `GET api/student-card/me`, as Core writes it, to what the page shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class StudentCardIncompleteTest {

    private val api = mockk<StudentCardApiService>()

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.stateFor(result: String): StudentCardUiState {
        val body = """{"success":true,"message":"OK.","meta":{},"errors":[],"result":$result}"""
        coEvery { api.getEligibility() } returns
            Response.success(Gson().fromJson(body, StudentCardEligibilityResponse::class.java))

        val repository = StudentCardRepositoryImpl(api)
        val viewModel = StudentCardViewModel(
            getEligibility = GetStudentCardEligibilityUseCase(repository),
            getCard = GetStudentCardUseCase(repository),
        )
        advanceUntilIdle()
        return viewModel.uiState.value
    }

    private fun assertLeadsToProfile(state: StudentCardUiState) {
        assertFalse(state.isLoading)
        assertEquals("Belum lengkap", state.statusLabel)
        assertTrue(state.showProfileAction)
        assertFalse("trying again cannot complete a profile", state.showRetryAction)
        coVerify(exactly = 0) { api.getCardPdf() }
    }

    @Test
    fun `the photo is named apart from the number of empty fields`() = runTest {
        val state = stateFor("""{"status":"INCOMPLETE","eligible":false,"missingCount":13,"photoMissing":true}""")

        assertEquals(listOf("12 isian profil masih kosong", "Foto profil belum ada"), state.blockers)
        assertLeadsToProfile(state)
    }

    @Test
    fun `a student with a photo reads only the number of empty fields`() = runTest {
        val state = stateFor("""{"status":"INCOMPLETE","eligible":false,"missingCount":3,"photoMissing":false}""")

        assertEquals(listOf("3 isian profil masih kosong"), state.blockers)
        assertLeadsToProfile(state)
    }

    @Test
    fun `a student who only lacks the photo reads only that`() = runTest {
        val state = stateFor("""{"status":"INCOMPLETE","eligible":false,"missingCount":1,"photoMissing":true}""")

        assertEquals(listOf("Foto profil belum ada"), state.blockers)
        assertLeadsToProfile(state)
    }

    @Test
    fun `a locked card without numbers still leads to the profile`() = runTest {
        val state = stateFor("""{"status":"INCOMPLETE","eligible":false}""")

        assertEquals(listOf("Data profil belum lengkap"), state.blockers)
        assertLeadsToProfile(state)
    }
}
