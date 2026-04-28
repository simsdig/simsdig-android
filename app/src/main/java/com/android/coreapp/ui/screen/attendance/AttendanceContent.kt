package com.android.coreapp.ui.screen.attendance

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.android.coreapp.R
import com.android.coreapp.ui.components.TopBarGeneral
import com.android.coreapp.ui.components.permission.rememberCameraPermissionRequester
import com.android.coreapp.ui.screen.attendance.components.AttendanceStatusCard
import com.android.coreapp.ui.screen.attendance.components.AttendanceStatusPickerDialog
import com.android.coreapp.ui.screen.attendance.components.ClockActionButton
import com.android.coreapp.ui.screen.attendance.components.LocationStatusBar
import com.android.coreapp.ui.screen.attendance.components.PhotoCaptureSection
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import java.io.File

@Composable
fun AttendanceContent(
    uiState: AttendanceUiState,
    onEvent: (AttendanceEvent) -> Unit,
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
            onEvent(AttendanceEvent.OnPhotoCaptured(photoUri))
            try {
                context.contentResolver.openInputStream(photoUri!!)?.use { inputStream ->
                    val bytes = inputStream.readBytes()
                    val fileName = "attendance_${System.currentTimeMillis()}.jpg"
                    onEvent(AttendanceEvent.OnPhotoReadyForUpload(bytes, fileName))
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
            onEvent(AttendanceEvent.OnCameraUnavailable)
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
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Date & Time
            Text(
                text = uiState.currentDate,
                fontFamily = CustomFontFamily,
                fontSize = 16.sp,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center
            )
            Text(
                text = uiState.currentTime,
                fontFamily = CustomFontFamily,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                color = Primary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Attendance Status
            AttendanceStatusCard(
                clockInTime = uiState.clockInTime,
                clockOutTime = uiState.clockOutTime,
                checkInMemo = uiState.checkInMemo,
                checkOutMemo = uiState.checkOutMemo
            )

            // Location Status
            LocationStatusBar(
                locationState = uiState.locationState,
                latitude = uiState.latitude,
                longitude = uiState.longitude,
                accuracy = uiState.accuracy,
                modifier = if (uiState.locationState == LocationFetchState.Error) {
                    Modifier.clickable { onEvent(AttendanceEvent.RetryLocation) }
                } else Modifier
            )

            // Zone Indicator
            if (uiState.latitude != null && uiState.longitude != null) {
                val accentColor = if (uiState.isUserInsideZone) Success else Error
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                        .background(accentColor.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_location_24),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uiState.isUserInsideZone) "Dalam Zona Sekolah" else "Di Luar Zona Sekolah",
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Photo Capture (hidden - uncomment to re-enable)
            // if (!uiState.hasClockedOut) {
            //     PhotoCaptureSection(
            //         capturedPhotoUri = uiState.capturedPhotoUri,
            //         isCameraAvailable = uiState.isCameraAvailable,
            //         isUploading = uiState.isUploadingPhoto,
            //         onCaptureClick = requestCameraPermission,
            //         onRemovePhoto = { onEvent(AttendanceEvent.OnRemovePhoto) }
            //     )
            // }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!uiState.hasClockedOut) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Catatan (Opsional)",
                                fontFamily = CustomFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimaryLight,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            OutlinedTextField(
                                value = uiState.memo,
                                onValueChange = { onEvent(AttendanceEvent.OnMemoChanged(it)) },
                                placeholder = {
                                    Text(
                                        text = "Tambahkan catatan...",
                                        fontFamily = CustomFontFamily,
                                        fontSize = 14.sp
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(96.dp),
                                shape = RoundedCornerShape(12.dp),
                                maxLines = 4
                            )
                        }
                    }

                    uiState.activeCountdownText?.let { countdown ->
                        Text(
                            text = countdown,
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ClockActionButton(
                        hasClockedIn = uiState.hasClockedIn,
                        hasClockedOut = uiState.hasClockedOut,
                        isSubmitting = uiState.isSubmitting,
                        isLocationReady = uiState.locationState == LocationFetchState.Success,
                        isClockInEnabled = uiState.isClockInEnabled,
                        isClockOutEnabled = uiState.isClockOutEnabled,
                        isWithinClockInWindow = uiState.isWithinClockInWindow,
                        isWithinClockOutWindow = uiState.isWithinClockOutWindow,
                        hasEnteredClockOutPeriod = uiState.hasEnteredClockOutPeriod,
                        onClockIn = { onEvent(AttendanceEvent.ClockIn) },
                        onClockOut = { onEvent(AttendanceEvent.ClockOut) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Link to History
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Primary.copy(alpha = 0.08f))
                    .clickable { onNavigateToHistory() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_calendar_24),
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Lihat Riwayat Presensi",
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Primary
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward_24),
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Status Picker Dialog
        AttendanceStatusPickerDialog(
            isVisible = uiState.showStatusPicker,
            userType = uiState.userType ?: "student",
            selectedStatus = uiState.draftStatus,
            note = uiState.draftMemo,
            onStatusSelected = { status ->
                onEvent(AttendanceEvent.OnStatusSelected(status))
            },
            onNoteChanged = { note ->
                onEvent(AttendanceEvent.OnStatusPickerNoteChanged(note))
            },
            onConfirm = {
                onEvent(AttendanceEvent.OnStatusPickerConfirmed)
            },
            onDismiss = {
                onEvent(AttendanceEvent.OnStatusPickerDismissed)
            }
        )
    }
}
