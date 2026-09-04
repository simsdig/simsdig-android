package com.android.feature.profile.ui.changepassword

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.profile.R
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.feature.profile.ui.components.LoadingOverlay
import com.android.core.designsystem.components.TextInputField
import com.android.feature.profile.ui.components.TopBarGeneral
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ChangePasswordScreen(
    navController: NavController,
    viewModel: ChangePasswordViewModel = koinViewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ChangePasswordEffect.Success -> navController.popBackStack()
                is ChangePasswordEffect.ShowError -> toastMessage = effect.message
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2500)
            toastMessage = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopBarGeneral(
                    title = "Ganti Kata Sandi",
                    onBackClick = { navController.popBackStack() }
                )
            },
            containerColor = BackgroundDefaultLight,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    // One bounded column for the whole form. The fields and the submit button
                    // carry their own cap, but the sign-out-other-devices checkbox does not, so
                    // capping here keeps the three lined up instead of leaving the checkbox
                    // stretched across a tablet.
                    .contentWidth()
            ) {
                PasswordField(
                    value = uiState.currentPassword,
                    onValueChange = viewModel::onCurrentPasswordChange,
                    label = "Kata Sandi Lama",
                    visible = uiState.showCurrentPassword,
                    onToggleVisibility = viewModel::onToggleCurrentVisibility
                )

                Spacer(modifier = Modifier.height(16.dp))

                PasswordField(
                    value = uiState.newPassword,
                    onValueChange = viewModel::onNewPasswordChange,
                    label = "Kata Sandi Baru",
                    visible = uiState.showNewPassword,
                    onToggleVisibility = viewModel::onToggleNewVisibility,
                    isError = uiState.newPasswordError != null,
                    errorMessage = uiState.newPasswordError,
                    helperText = "Minimal 8 karakter"
                )

                Spacer(modifier = Modifier.height(16.dp))

                PasswordField(
                    value = uiState.confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    label = "Konfirmasi Kata Sandi Baru",
                    visible = uiState.showConfirmPassword,
                    onToggleVisibility = viewModel::onToggleConfirmVisibility,
                    isError = uiState.confirmPasswordError != null,
                    errorMessage = uiState.confirmPasswordError,
                    imeAction = ImeAction.Done
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { viewModel.onToggleRevokeOtherSessions(!uiState.revokeOtherSessions) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = uiState.revokeOtherSessions,
                        onCheckedChange = viewModel::onToggleRevokeOtherSessions,
                        colors = CheckboxDefaults.colors(checkedColor = Primary)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "Keluar dari perangkat lain",
                            fontSize = 14.sp,
                            fontFamily = CustomFontFamily,
                            color = TextPrimaryLight
                        )
                        Text(
                            text = "Sesi di perangkat lain akan diakhiri",
                            fontSize = 12.sp,
                            fontFamily = CustomFontFamily,
                            color = TextSecondaryLight
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                ButtonCustom(
                    text = "Simpan",
                    onClick = viewModel::onSubmit,
                    enabled = uiState.canSubmit,
                    isFullWidth = true
                )
            }
        }

        ErrorToast(
            visible = toastMessage != null,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 96.dp)
        )

        LoadingOverlay(isLoading = uiState.isSubmitting, message = "Menyimpan...")
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    errorMessage: String? = null,
    helperText: String? = null,
    imeAction: ImeAction = ImeAction.Next
) {
    TextInputField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        isError = isError,
        errorMessage = errorMessage,
        helperText = helperText,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    painter = painterResource(
                        id = if (visible) R.drawable.ic_eye_off_24 else R.drawable.ic_eye_24
                    ),
                    contentDescription = if (visible) "Sembunyikan kata sandi" else "Tampilkan kata sandi",
                    tint = TextSecondaryLight
                )
            }
        }
    )
}
