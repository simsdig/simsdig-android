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
import com.android.core.assessment.ui.PasscodeField
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.ui.components.DeveloperOptionsButton
import com.android.feature.cbt.ui.components.IntegrityRecheckButton
import com.android.core.assessment.location.LocationRequiredNotice

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamStartContent(
    uiState: ExamStartUiState,
    onBack: () -> Unit,
    onPasscodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRecheckIntegrity: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onGrantLocationPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.actionLabel,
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
                onOpenDeveloperOptions = onOpenDeveloperOptions,
                onGrantLocationPermission = onGrantLocationPermission,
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
    onOpenDeveloperOptions: () -> Unit,
    onGrantLocationPermission: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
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
            text = uiState.instruction,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        PasscodeField(
            value = uiState.passcode,
            onValueChange = onPasscodeChange,
            placeholder = "Kode akses ujian",
            isError = uiState.submitError != null,
            errorMessage = uiState.submitError,
            enabled = !uiState.submitting,
            onSubmit = onSubmit,
        )

        if (uiState.integrityRecheckable) {
            Spacer(Modifier.height(12.dp))
            IntegrityRecheckButton(onClick = onRecheckIntegrity, enabled = !uiState.submitting)
            if (uiState.integrityOpensDeveloperOptions) {
                Spacer(Modifier.height(8.dp))
                DeveloperOptionsButton(onClick = onOpenDeveloperOptions, enabled = !uiState.submitting)
            }
        }

        val locationBlock = uiState.locationBlock
        if (locationBlock != null) {
            Spacer(Modifier.height(16.dp))
            LocationRequiredNotice(access = locationBlock, noun = "Ujian", onGrantPermission = onGrantLocationPermission)
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onSubmit,
            enabled = uiState.canSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
        ) {
            if (uiState.submitting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(
                    text = uiState.actionLabel,
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                )
            }
        }
    }
}
