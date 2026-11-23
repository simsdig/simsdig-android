package com.android.feature.letter.ui.disposition.forward

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.feature.letter.FakeDispositionRepository
import com.android.feature.letter.ForwardCall
import com.android.feature.letter.can
import com.android.feature.letter.dispositionDetail
import com.android.feature.letter.dispositionItem
import com.android.feature.letter.dispositionView
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.domain.model.disposition.RecipientOptions
import com.android.feature.letter.domain.usecase.disposition.ForwardDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetLetterDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetRecipientOptionsUseCase
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.letter.position
import com.android.feature.letter.record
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

@OptIn(ExperimentalCoroutinesApi::class)
class DispositionForwardViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDispositionRepository()
    private val ratna = SelectedRecipient(DispositionRecipient.Person("u-9"), "Bu Ratna")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = DispositionForwardViewModel(
        savedStateHandle = SavedStateHandle(mapOf(LetterRoutes.INCOMING_LETTER_ID_ARG to "il-1")),
        getLetterDisposition = GetLetterDispositionUseCase(repository),
        forwardDisposition = ForwardDispositionUseCase(repository),
        getRecipientOptions = GetRecipientOptionsUseCase(repository),
    )

    @Test
    fun `the screen reads the disposition id, holder and deadline from the letter's disposition`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("d-1", state.dispositionId)
        assertEquals("u-5", state.holderId)
        assertEquals("2026-11-27", state.deadline)
        assertTrue(state.canSubmit)
    }

    @Test
    fun `a letter that cannot be forwarded shows an error instead of the form`() = runTest(dispatcher) {
        repository.viewAnswer = { Resource.Success(dispositionView(can = can(forward = false))) }
        val vm = viewModel()
        advanceUntilIdle()

        assertNotNull(vm.uiState.value.loadError)
        vm.submit()
        advanceUntilIdle()
        assertTrue(repository.forwarded.isEmpty())
    }

    @Test
    fun `submitting without a recipient or instruction is refused and sends nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.forwarded.isEmpty())
        assertEquals(setOf(ForwardField.RECIPIENT, ForwardField.INSTRUCTION), vm.uiState.value.errors.keys)

        vm.onRecipientSelected(ratna)
        assertNull(vm.uiState.value.errors[ForwardField.RECIPIENT])
        vm.submit()
        advanceUntilIdle()
        assertTrue(repository.forwarded.isEmpty())
        assertEquals(setOf(ForwardField.INSTRUCTION), vm.uiState.value.errors.keys)
    }

    @Test
    fun `a forward carries one recipient, the instruction and the note, and no deadline`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onRecipientSelected(ratna)
        vm.onInstructionChange(Instruction.COORDINATE)
        vm.onNoteChange("  Mohon dikoordinasikan  ")
        vm.submit()
        advanceUntilIdle()

        // ForwardCall has no deadline field: the use case cannot send one.
        assertEquals(
            listOf(ForwardCall("d-1", DispositionRecipient.Person("u-9"), Instruction.COORDINATE, "Mohon dikoordinasikan")),
            repository.forwarded,
        )
        assertTrue(DispositionForwardEffect.Done in effects)
    }

    @Test
    fun `a blank note is sent as null`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onRecipientSelected(ratna)
        vm.onInstructionChange(Instruction.FOR_INFORMATION)
        vm.onNoteChange("   ")
        vm.submit()
        advanceUntilIdle()

        assertNull(repository.forwarded.single().note)
    }

    @Test
    fun `a server refusal keeps the form, maps the recipient error and toasts`() = runTest(dispatcher) {
        repository.forwardAnswer = {
            Resource.Error("Penerima baru tidak boleh pemegang disposisi saat ini", fieldErrors = listOf(FieldError("recipient", "Pemegang saat ini")))
        }
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onRecipientSelected(ratna)
        vm.onInstructionChange(Instruction.FOLLOW_UP)
        vm.submit()
        advanceUntilIdle()

        assertEquals("Pemegang saat ini", vm.uiState.value.errors[ForwardField.RECIPIENT])
        assertEquals(false, vm.uiState.value.isSubmitting)
        assertTrue(effects.any { it is DispositionForwardEffect.ShowToast && it.isError })
        assertTrue(DispositionForwardEffect.Done !in effects)
    }

    @Test
    fun `the picker never offers the current holder, as a person or through a position`() = runTest(dispatcher) {
        val holder = Person("u-5", "Pak Budi")
        repository.viewAnswer = { Resource.Success(dispositionView(dispositionDetail(dispositionItem(holder = holder)))) }
        repository.optionsAnswer = { search ->
            Resource.Success(
                RecipientOptions(
                    positions = listOf(position("p-1", "Waka Kurikulum", holder), position("p-2", "Waka Sarpras", Person("u-9", "Bu Ratna"))),
                    people = if (search == null) emptyList() else listOf(holder, Person("u-3", "Pak Dedi")),
                ),
            )
        }
        val vm = viewModel()
        advanceUntilIdle()

        vm.picker.open()
        advanceUntilIdle()
        assertEquals(listOf("p-2"), vm.picker.state.value.positions.map { it.id })

        vm.picker.onQueryChange("pak")
        advanceUntilIdle()
        assertEquals(listOf("u-3"), vm.picker.state.value.people.map { it.id })
    }
}
