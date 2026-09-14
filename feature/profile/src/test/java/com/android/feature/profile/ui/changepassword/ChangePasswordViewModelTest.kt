package com.android.feature.profile.ui.changepassword

import com.android.core.common.Resource
import com.android.core.common.session.ChangePasswordUseCase
import com.android.feature.profile.FakeChangePasswordRepository
import com.android.feature.profile.record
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
class ChangePasswordViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeChangePasswordRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ChangePasswordViewModel(ChangePasswordUseCase(repository))

    // ---- validation as the user types ----

    @Test
    fun `a short new password is called out, and the message clears once it is long enough`() = runTest {
        val vm = viewModel()

        vm.onNewPasswordChange("rahasia")
        assertEquals("Minimal 8 karakter", vm.uiState.value.newPasswordError)

        vm.onNewPasswordChange("rahasia123")
        assertNull(vm.uiState.value.newPasswordError)
        assertEquals("rahasia123", vm.uiState.value.newPassword)
    }

    @Test
    fun `an empty field is not yet a mistake`() = runTest {
        val vm = viewModel()

        vm.onNewPasswordChange("rahasia")
        vm.onNewPasswordChange("")

        assertNull("nothing typed yet is not the same as typed wrong", vm.uiState.value.newPasswordError)
    }

    @Test
    fun `the confirmation is re-checked when the new password changes under it`() = runTest {
        val vm = viewModel()
        vm.onNewPasswordChange("rahasia123")
        vm.onConfirmPasswordChange("rahasia123")
        assertNull(vm.uiState.value.confirmPasswordError)

        vm.onNewPasswordChange("rahasia456")

        assertEquals(
            "the pair stopped matching, and the confirm field is where that shows",
            "Konfirmasi kata sandi tidak cocok",
            vm.uiState.value.confirmPasswordError,
        )

        vm.onConfirmPasswordChange("rahasia456")
        assertNull(vm.uiState.value.confirmPasswordError)
    }

    @Test
    fun `the current password is taken as typed, with nothing to validate against`() = runTest {
        val vm = viewModel()

        vm.onCurrentPasswordChange("lama")

        assertEquals("lama", vm.uiState.value.currentPassword)
        assertNull(vm.uiState.value.newPasswordError)
    }

    // ---- the refusal to submit ----

    @Test
    fun `submitting with the current password empty sends nothing`() = runTest {
        val vm = viewModel()
        vm.onNewPasswordChange("rahasia123")
        vm.onConfirmPasswordChange("rahasia123")

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(0, repository.calls.size)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `submitting a mismatched pair sends nothing and writes the reason onto the fields`() = runTest {
        val vm = viewModel()
        vm.onCurrentPasswordChange("lama")
        vm.onNewPasswordChange("rahasia")
        // Straight into state, the way a paste that skips onNewPasswordChange's re-check would.
        vm.onConfirmPasswordChange("berbeda")

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(0, repository.calls.size)
        assertEquals("Minimal 8 karakter", vm.uiState.value.newPasswordError)
        assertEquals("Konfirmasi kata sandi tidak cocok", vm.uiState.value.confirmPasswordError)
    }

    // ---- the request ----

    /**
     * Nothing is stored on success. Core's route keeps the session that made the call and ends the
     * others, so the access token in hand is still the right one — the rotation the old Better Auth
     * endpoint answered with is gone with it (SG-4).
     */
    @Test
    fun `an accepted change sends both passwords and reports success`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        fillValidForm(vm)

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(
            FakeChangePasswordRepository.Call("lama", "rahasia123"),
            repository.calls.single(),
        )
        assertEquals(listOf(ChangePasswordEffect.Success), effects)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `a rejected change surfaces the server's own message`() = runTest {
        repository.answer = { Resource.Error("Kata sandi saat ini salah (E-100008)") }
        val vm = viewModel()
        val effects = record(vm.effect)
        fillValidForm(vm)

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(
            ChangePasswordEffect.ShowError("Kata sandi saat ini salah (E-100008)"),
            effects.single(),
        )
        assertFalse("the form has to be usable again", vm.uiState.value.isSubmitting)
    }

    @Test
    fun `each eye toggles only its own field`() = runTest {
        val vm = viewModel()

        vm.onToggleCurrentVisibility()
        assertTrue(vm.uiState.value.showCurrentPassword)
        assertFalse(vm.uiState.value.showNewPassword)
        assertFalse(vm.uiState.value.showConfirmPassword)

        vm.onToggleNewVisibility()
        vm.onToggleConfirmVisibility()
        assertTrue(vm.uiState.value.showNewPassword)
        assertTrue(vm.uiState.value.showConfirmPassword)

        vm.onToggleCurrentVisibility()
        assertFalse(vm.uiState.value.showCurrentPassword)
    }

    private fun fillValidForm(vm: ChangePasswordViewModel) {
        vm.onCurrentPasswordChange("lama")
        vm.onNewPasswordChange("rahasia123")
        vm.onConfirmPasswordChange("rahasia123")
    }
}
