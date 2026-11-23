package com.android.feature.letter.ui.disposition.detail

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.Resource
import com.android.feature.letter.can
import com.android.feature.letter.dispositionDetail
import com.android.feature.letter.dispositionItem
import com.android.feature.letter.dispositionView
import com.android.feature.letter.domain.model.disposition.DispositionView
import com.android.feature.letter.domain.repository.DispositionRepository
import com.android.feature.letter.domain.usecase.disposition.CommentDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetIncomingLetterUseCase
import com.android.feature.letter.domain.usecase.disposition.GetLetterDispositionUseCase
import com.android.feature.letter.incomingLetter
import com.android.feature.letter.navigation.LetterRoutes
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DispositionDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<DispositionRepository>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun view(id: String): DispositionView =
        dispositionView(dispositionDetail(dispositionItem(id = id)), can(comment = true))

    private fun viewModel() = DispositionDetailViewModel(
        savedStateHandle = SavedStateHandle(mapOf(LetterRoutes.INCOMING_LETTER_ID_ARG to "il-1")),
        getIncomingLetter = GetIncomingLetterUseCase(repository),
        getLetterDisposition = GetLetterDispositionUseCase(repository),
        commentDisposition = CommentDispositionUseCase(repository),
    )

    @Test
    fun `a second load wins even when the first one would finish later`() = runTest(dispatcher) {
        coEvery { repository.getIncomingLetter(any()) } returns Resource.Success(incomingLetter())
        var calls = 0
        coEvery { repository.getLetterDisposition(any()) } coAnswers {
            val n = ++calls
            delay(if (n == 2) 100 else 10)
            Resource.Success(view("d-$n"))
        }
        val vm = viewModel()
        advanceUntilIdle()

        // Call 2 is slow and call 3 fast, so without cancelling call 2 it would overwrite call 3.
        vm.onRefresh()
        runCurrent()
        vm.onRefresh()
        advanceUntilIdle()

        assertEquals("d-3", vm.uiState.value.view?.disposition?.id)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a sent comment marks the screen changed`() = runTest(dispatcher) {
        coEvery { repository.getIncomingLetter(any()) } returns Resource.Success(incomingLetter())
        coEvery { repository.getLetterDisposition(any()) } returns Resource.Success(view("d-1"))
        coEvery { repository.commentDisposition(any(), any()) } returns Resource.Success(dispositionDetail())
        val vm = viewModel()
        advanceUntilIdle()

        vm.onCommentChange("Siap")
        vm.sendComment()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.changed)
    }
}
