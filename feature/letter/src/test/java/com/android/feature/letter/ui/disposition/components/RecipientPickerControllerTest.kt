package com.android.feature.letter.ui.disposition.components

import com.android.core.common.Resource
import com.android.feature.letter.FakeDispositionRepository
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.domain.model.disposition.RecipientOptions
import com.android.feature.letter.domain.usecase.disposition.GetRecipientOptionsUseCase
import com.android.feature.letter.position
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecipientPickerControllerTest {

    private val repository = FakeDispositionRepository().apply {
        optionsAnswer = { search ->
            Resource.Success(
                RecipientOptions(
                    positions = listOf(
                        position("p-1", "Waka Kurikulum", Person("u-9", "Bu Ratna")),
                        position("p-2", "Waka Sarpras", null),
                    ),
                    people = if (search == null) emptyList() else listOf(Person("u-3", "Pak Dedi")),
                ),
            )
        }
    }

    private fun TestScope.controller(withPositions: Boolean = true) =
        RecipientPickerController(this, GetRecipientOptionsUseCase(repository), withPositions)

    @Test
    fun `opening loads every position with an empty search, vacant ones included`() = runTest(StandardTestDispatcher()) {
        val picker = controller()
        picker.open()
        advanceUntilIdle()

        assertEquals(listOf<String?>(null), repository.optionCalls)
        val vacant = picker.state.value.positions.single { it.id == "p-2" }
        assertTrue(vacant.isVacant)
        assertEquals(2, picker.state.value.positions.size)
    }

    @Test
    fun `people are searched only from three characters`() = runTest(StandardTestDispatcher()) {
        val picker = controller()
        picker.open()
        advanceUntilIdle()

        picker.onQueryChange("pa")
        advanceUntilIdle()
        assertEquals(listOf<String?>(null), repository.optionCalls)
        assertFalse(picker.state.value.searchesPeople)

        picker.onQueryChange("pak")
        advanceUntilIdle()
        assertEquals(listOf<String?>(null, "pak"), repository.optionCalls)
        assertEquals(listOf("u-3"), picker.state.value.people.map { it.id })

        picker.onQueryChange("pa")
        assertTrue(picker.state.value.people.isEmpty())
    }

    @Test
    fun `the search narrows positions by name or holder without calling the server`() = runTest(StandardTestDispatcher()) {
        val picker = controller()
        picker.open()
        advanceUntilIdle()

        picker.onQueryChange("rat")
        assertEquals(listOf("p-1"), picker.state.value.positions.map { it.id })
    }

    @Test
    fun `the people picker never loads positions`() = runTest(StandardTestDispatcher()) {
        val picker = controller(withPositions = false)
        picker.open()
        advanceUntilIdle()

        assertTrue(repository.optionCalls.isEmpty())
        assertTrue(picker.state.value.visible)
    }

    @Test
    fun `a failed load shows the error and dismissing hides the sheet`() = runTest(StandardTestDispatcher()) {
        repository.optionsAnswer = { Resource.Error("Gagal") }
        val picker = controller()
        picker.open()
        advanceUntilIdle()
        assertEquals("Gagal", picker.state.value.error)

        picker.dismiss()
        assertFalse(picker.state.value.visible)
    }
}
