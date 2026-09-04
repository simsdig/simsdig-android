package com.android.feature.cbt.ui.examstart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.ui.components.IntegrityRecheckButton
import com.android.feature.cbt.ui.components.PasscodeField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamStartContent(
    uiState: ExamStartUiState,
    onBack: () -> Unit,
    onPasscodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRecheckIntegrity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Mulai Ujian",
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = TextPrimaryLight,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            PasscodeForm(
                uiState = uiState,
                onPasscodeChange = onPasscodeChange,
                onSubmit = onSubmit,
                onRecheckIntegrity = onRecheckIntegrity,
            )
        }
    }
}

@Composable
private fun PasscodeForm(
    uiState: ExamStartUiState,
    onPasscodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRecheckIntegrity: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp)
            // One cap for the whole form rather than per control: PasscodeField is this module's own
            // OutlinedTextField, not one of the design system's self-bounding inputs, and the
            // heading, the field, the recheck button and "Mulai Ujian" are meant to read as one
            // centred column — bounding them separately would leave them at different widths.
            .contentWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = Primary,
            modifier = Modifier
                .clip(CircleShape)
                .background(Primary.copy(alpha = 0.10f))
                .padding(20.dp)
                .size(28.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Masukkan Kode Akses",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Minta kode akses ujian ke pengawas ruangan sebelum memulai.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        PasscodeField(
            value = uiState.passcode,
            onValueChange = onPasscodeChange,
            isError = uiState.submitError != null,
            errorMessage = uiState.submitError,
            enabled = !uiState.submitting,
            onSubmit = onSubmit,
        )

        if (uiState.integrityRecheckable) {
            Spacer(Modifier.height(12.dp))
            IntegrityRecheckButton(onClick = onRecheckIntegrity, enabled = !uiState.submitting)
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onSubmit,
            enabled = !uiState.submitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
        ) {
            if (uiState.submitting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(
                    text = "Mulai Ujian",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                )
            }
        }
    }
}
