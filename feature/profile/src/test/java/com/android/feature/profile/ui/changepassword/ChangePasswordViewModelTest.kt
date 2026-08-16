package com.android.feature.profile.ui.changepassword

import com.android.core.common.AuthTokenProvider
import com.android.core.common.Resource
import com.android.core.common.session.ChangePasswordUseCase
import com.android.core.common.session.SessionRepository
import com.android.feature.profile.FakeChangePasswordRepository
import com.android.feature.profile.record
import io.mockk.coVerify
import io.mockk.mockk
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
    private val session = mockk<SessionRepository>(relaxed = true)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        // The provider is process-wide; leaving a token behind would leak into the next test.
        AuthTokenProvider.setToken(null)
    }

    private fun viewModel() = ChangePasswordViewModel(ChangePasswordUseCase(repository), session)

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

    @Test
    fun `an accepted change persists the rotated token and reports success`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        fillValidForm(vm)

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(
            FakeChangePasswordRepository.Call("lama", "rahasia123", false),
            repository.calls.single(),
        )
        coVerify(exactly = 1) { session.saveToken("rotated-token") }
        assertEquals(
            "AuthInterceptor reads the in-memory copy, so a revoke would sign this device out too",
            "rotated-token",
            AuthTokenProvider.getToken(),
        )
        assertEquals(listOf(ChangePasswordEffect.Success), effects)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `a backend that does not rotate the token leaves the stored one alone`() = runTest {
        repository.answer = { Resource.Success(null) }
        val vm = viewModel()
        val effects = record(vm.effect)
        fillValidForm(vm)

        vm.onSubmit()
        advanceUntilIdle()

        coVerify(exactly = 0) { session.saveToken(any()) }
        assertNull(AuthTokenProvider.getToken())
        assertEquals(listOf(ChangePasswordEffect.Success), effects)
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
        coVerify(exactly = 0) { session.saveToken(any()) }
    }

    @Test
    fun `the keluar-dari-perangkat-lain switch reaches the request`() = runTest {
        val vm = viewModel()
        fillValidForm(vm)

        vm.onToggleRevokeOtherSessions(true)
        assertTrue(vm.uiState.value.revokeOtherSessions)

        vm.onSubmit()
        advanceUntilIdle()

        assertTrue(repository.calls.single().revokeOtherSessions)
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
