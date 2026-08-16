package com.android.feature.profile.ui.changepassword

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The submit button's enabled state — the only derived value on this screen. */
class ChangePasswordUiStateTest {

    private val valid = ChangePasswordUiState(
        currentPassword = "lama",
        newPassword = "rahasia123",
        confirmPassword = "rahasia123",
    )

    @Test
    fun `a complete and consistent form can be submitted`() {
        assertTrue(valid.canSubmit)
    }

    @Test
    fun `the current password is required`() {
        assertFalse(valid.copy(currentPassword = "").canSubmit)
        assertFalse("whitespace is not a password", valid.copy(currentPassword = "   ").canSubmit)
    }

    @Test
    fun `the new password has to reach the minimum length`() {
        assertFalse(
            valid.copy(newPassword = "rahasia", confirmPassword = "rahasia").canSubmit,
        )
    }

    @Test
    fun `the confirmation has to match`() {
        assertFalse(valid.copy(confirmPassword = "rahasia456").canSubmit)
    }

    /**
     * The two errors are written by the ViewModel's live validation, which can be a step ahead of
     * the raw fields — a state that carries one is never submittable, whatever the fields say.
     */
    @Test
    fun `an error left on either field blocks submission`() {
        assertFalse(valid.copy(newPasswordError = "Minimal 8 karakter").canSubmit)
        assertFalse(valid.copy(confirmPasswordError = "Konfirmasi kata sandi tidak cocok").canSubmit)
    }

    @Test
    fun `a request already in flight blocks a second one`() {
        assertFalse(valid.copy(isSubmitting = true).canSubmit)
    }
}
