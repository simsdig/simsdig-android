package com.android.feature.attendance.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.components.TopBarGeneral
import com.android.feature.attendance.ui.components.permission.rememberCameraPermissionRequester
import com.android.feature.attendance.ui.components.AttendanceReasonPickerDialog
import com.android.feature.attendance.ui.components.ClockActionButton
import com.android.feature.attendance.ui.components.PhotoCaptureSection
import com.android.feature.attendance.ui.components.PresenceCard
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceContent(
    uiState: AttendanceUiState,
    actions: AttendanceActions,
    onNavigateBack: () -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var photoUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && photoUri != null) {
            actions.onPhotoCaptured(photoUri)
            try {
                context.contentResolver.openInputStream(photoUri!!)?.use { inputStream ->
                    val bytes = inputStream.readBytes()
                    val fileName = "attendance_${System.currentTimeMillis()}.jpg"
                    actions.onPhotoReadyForUpload(bytes, fileName)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val requestCameraPermission = rememberCameraPermissionRequester(
        onPermissionGranted = {
            val photoFile = File.createTempFile(
                "attendance_", ".jpg",
                context.cacheDir
            )
            photoUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            cameraLauncher.launch(photoUri!!)
        },
        onPermanentlyDenied = {
            actions.onCameraUnavailable()
        }
    )

    Scaffold(
        topBar = {
            TopBarGeneral(
                title = "Presensi",
                onBackClick = onNavigateBack
            )
        }
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { actions.onRefresh() },
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        ) {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(Modifier.height(4.dp))

                // The Kartu Presensi — one card, both gates, the two stamps.
                PresenceCard(uiState = uiState)

                // Quiet location meta / retry affordance.
                LocationMetaLine(
                    uiState = uiState,
                    onRetry = { actions.onRetryLocation() }
                )

                // Optional note, only while today's presence is still open.
                if (!uiState.hasClockedOut) {
                    MemoField(
                        value = uiState.memo,
                        onValueChange = { actions.onMemoChanged(it) }
                    )
                }

                // Late notice appears after a late clock-in / clock-out.
                if (uiState.lateMinutes > 0 && uiState.lateMessage.isNotBlank()) {
                    LateNotice(message = uiState.lateMessage)
                }

                // Photo capture — mandatory when the active slot's photoPolicy is REQUIRED or the
                // selected reason requires evidence; otherwise optional. Never rendered as a
                // client-invented rule, just a reflection of what config/reasons already said.
                if (!uiState.hasClockedOut) {
                    PhotoCaptureSection(
                        capturedPhotoUri = uiState.capturedPhotoUri,
                        isCameraAvailable = uiState.isCameraAvailable,
                        isUploading = uiState.isUploadingPhoto,
                        isRequired = uiState.isPhotoRequired,
                        onCaptureClick = { requestCameraPermission() },
                        onRemovePhoto = { actions.onRemovePhoto() }
                    )
                }

                ClockActionButton(
                    hasClockedIn = uiState.hasClockedIn,
                    hasClockedOut = uiState.hasClockedOut,
                    isSubmitting = uiState.isSubmitting,
                    isLocationReady = uiState.locationState == LocationFetchState.Success,
                    isMockLocationDetected = uiState.isMockLocationDetected,
                    isClockInEnabled = uiState.isClockInEnabled,
                    isClockOutEnabled = uiState.isClockOutEnabled,
                    isWithinClockInWindow = uiState.isWithinClockInWindow,
                    isWithinClockOutWindow = uiState.isWithinClockOutWindow,
                    hasEnteredClockOutPeriod = uiState.hasEnteredClockOutPeriod,
                    isOutsideZone = !uiState.isUserInsideZone,
                    onClockIn = { actions.onClockIn() },
                    onClockOut = { actions.onClockOut() },
                    modifier = Modifier.height(56.dp)
                )

                HistoryLink(onClick = onNavigateToHistory)

                Spacer(Modifier.height(16.dp))
            }
        } // end PullToRefreshBox

        // Reason Picker Dialog (outside-zone flow) — options come entirely from config.reasons.
        AttendanceReasonPickerDialog(
            isVisible = uiState.showReasonPicker,
            reasons = uiState.config?.reasons ?: emptyList(),
            selectedReason = uiState.draftReason,
            note = uiState.draftNote,
            onReasonSelected = { reason -> actions.onReasonSelected(reason) },
            onNoteChanged = { note -> actions.onReasonPickerNoteChanged(note) },
            onConfirm = { actions.onReasonPickerConfirmed() },
            onDismiss = { actions.onReasonPickerDismissed() }
        )
    }
}

@Composable
private fun LocationMetaLine(
    uiState: AttendanceUiState,
    onRetry: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        when (uiState.locationState) {
            LocationFetchState.Success -> {
                Icon(
                    painter = painterResource(R.drawable.ic_location_24),
                    contentDescription = null,
                    tint = TextSecondaryLight,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Akurasi ±${uiState.accuracy?.toInt() ?: 0} m",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondaryLight
                )
            }
            LocationFetchState.Error -> {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onRetry() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh_24),
                        contentDescription = null,
                        tint = Error,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Ketuk untuk memuat ulang lokasi",
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Error
                    )
                }
            }
            else -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = TextSecondaryLight
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Menentukan lokasi…",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondaryLight
                )
            }
        }
    }
}

@Composable
private fun MemoField(
    value: String,
    onValueChange: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "CATATAN (OPSIONAL)",
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            color = TextSecondaryLight,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = "Ada pesan tambahan untuk kehadiran hari ini?",
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    color = TextSecondaryLight.copy(alpha = 0.6f)
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp),
            shape = RoundedCornerShape(16.dp),
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = DividerLight,
                focusedBorderColor = Primary,
                unfocusedContainerColor = BackgroundPaperLight,
                focusedContainerColor = BackgroundPaperLight
            )
        )
    }
}

@Composable
private fun LateNotice(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .padding(0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_warning_24),
                contentDescription = null,
                tint = Warning,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = message,
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Warning
            )
        }
    }
}

@Composable
private fun HistoryLink(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Riwayat presensi",
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Primary
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            painter = painterResource(R.drawable.ic_arrow_forward_24),
            contentDescription = null,
            tint = Primary,
            modifier = Modifier.size(16.dp)
        )
    }
}
