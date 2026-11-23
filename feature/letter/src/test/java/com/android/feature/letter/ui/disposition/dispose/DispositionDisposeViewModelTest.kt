package com.android.feature.letter.ui.disposition.dispose

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.Resource
import com.android.feature.letter.DisposeCall
import com.android.feature.letter.FakeDispositionRepository
import com.android.feature.letter.can
import com.android.feature.letter.dispositionView
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.android.feature.letter.domain.usecase.disposition.DisposeLetterUseCase
import com.android.feature.letter.domain.usecase.disposition.GetIncomingLetterUseCase
import com.android.feature.letter.domain.usecase.disposition.GetLetterDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetRecipientOptionsUseCase
import com.android.feature.letter.incomingLetter
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.letter.ui.disposition.components.SelectedRecipient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class DispositionDisposeViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDispositionRepository()
    private val clock = Clock.fixed(Instant.parse("2026-11-23T02:00:00Z"), ZoneOffset.UTC)
    private val defaults = mapOf(Nature.ORDINARY to "2026-11-30", Nature.URGENT to "2026-11-25", Nature.VERY_URGENT to "2026-11-24")
    private val recipient = SelectedRecipient(DispositionRecipient.Position("p-1"), "Waka Kurikulum (Bu Ratna)")

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository.letterAnswer = { Resource.Success(incomingLetter(nature = Nature.URGENT)) }
        repository.viewAnswer = { Resource.Success(dispositionView(disposition = null, can = can(dispose = true), defaultDeadlines = defaults)) }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = DispositionDisposeViewModel(
        savedStateHandle = SavedStateHandle(mapOf(LetterRoutes.INCOMING_LETTER_ID_ARG to "il-1")),
        getIncomingLetter = GetIncomingLetterUseCase(repository),
        getLetterDisposition = GetLetterDispositionUseCase(repository),
        disposeLetter = DisposeLetterUseCase(repository),
        getRecipientOptions = GetRecipientOptionsUseCase(repository),
        clock = clock,
    )

    @Test
    fun `the nature starts at the letter's and the deadline at that nature's default`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(Nature.URGENT, vm.uiState.value.nature)
        assertEquals("2026-11-25", vm.uiState.value.deadline)
    }

    @Test
    fun `the deadline follows the nature until the user picks a date`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onNatureChange(Nature.VERY_URGENT)
        assertEquals("2026-11-24", vm.uiState.value.deadline)
        vm.onNatureChange(Nature.ORDINARY)
        assertEquals("2026-11-30", vm.uiState.value.deadline)

        vm.onDeadlineChange("2026-12-05")
        vm.onNatureChange(Nature.URGENT)
        assertEquals("2026-12-05", vm.uiState.value.deadline)
    }

    @Test
    fun `a letter that cannot be disposed shows an error`() = runTest(dispatcher) {
        repository.viewAnswer = { Resource.Success(dispositionView(disposition = null, can = can(dispose = false))) }
        val vm = viewModel()
        advanceUntilIdle()

        assertNotNull(vm.uiState.value.loadError)
    }

    @Test
    fun `recipient and instruction are required, and a past deadline is refused`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()
        assertEquals(setOf(DisposeField.RECIPIENT, DisposeField.INSTRUCTION), vm.uiState.value.errors.keys)

        vm.onRecipientSelected(recipient)
        vm.onInstructionChange(Instruction.FOLLOW_UP)
        vm.onDeadlineChange("2026-11-22")
        vm.submit()
        advanceUntilIdle()

        assertEquals(setOf(DisposeField.DEADLINE), vm.uiState.value.errors.keys)
        assertTrue(repository.disposed.isEmpty())
    }

    @Test
    fun `today is a valid deadline and the request carries every field`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onNatureChange(Nature.VERY_URGENT)
        vm.onRecipientSelected(recipient)
        vm.onInstructionChange(Instruction.ATTEND)
        vm.onNoteChange("Wakili saya")
        vm.onDeadlineChange("2026-11-23")
        vm.submit()
        advanceUntilIdle()

        assertEquals(
            listOf(DisposeCall("il-1", Nature.VERY_URGENT, DispositionRecipient.Position("p-1"), Instruction.ATTEND, "Wakili saya", "2026-11-23")),
            repository.disposed,
        )
    }

    @Test
    fun `an empty note is sent as null`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onRecipientSelected(recipient)
        vm.onInstructionChange(Instruction.ARCHIVE)
        vm.submit()
        advanceUntilIdle()

        assertNull(repository.disposed.single().note)
    }
}
