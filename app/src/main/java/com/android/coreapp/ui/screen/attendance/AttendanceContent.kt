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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.Warning
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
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
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onEvent(AttendanceEvent.Refresh) },
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: Date & Time
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 24.dp)
            ) {
                Text(
                    text = uiState.currentTime,
                    fontFamily = CustomFontFamily,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary,
                    textAlign = TextAlign.Center,
                    letterSpacing = (-1).sp
                )
                Text(
                    text = uiState.currentDate,
                    fontFamily = CustomFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondaryLight,
                    textAlign = TextAlign.Center
                )
            }

            // Attendance Summary Card
            AttendanceStatusCard(
                clockInTime = uiState.clockInTime,
                clockOutTime = uiState.clockOutTime,
                checkInMemo = uiState.checkInMemo,
                checkOutMemo = uiState.checkOutMemo
            )

            // Status Indicators (Location & Zone)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Unified Location/Zone Chip
                val (statusText, statusColor, iconRes) = when {
                    uiState.locationState == LocationFetchState.Fetching -> 
                        Triple("Mencari Lokasi...", Warning, R.drawable.ic_refresh_24)
                    uiState.locationState == LocationFetchState.Error -> 
                        Triple("Gagal Lokasi", Error, R.drawable.ic_error_24)
                    uiState.isUserInsideZone -> 
                        Triple("Dalam Zona", Success, R.drawable.ic_check_circle_24)
                    else -> 
                        Triple("Luar Zona", Error, R.drawable.ic_location_24)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusColor.copy(alpha = 0.08f))
                        .border(1.dp, statusColor.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .clickable(enabled = uiState.locationState == LocationFetchState.Error) { 
                            onEvent(AttendanceEvent.RetryLocation) 
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = statusText,
                        fontFamily = CustomFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }

                // Accuracy Chip (only if success)
                if (uiState.locationState == LocationFetchState.Success) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(TextSecondaryLight.copy(alpha = 0.05f))
                            .border(1.dp, TextSecondaryLight.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${uiState.accuracy?.toInt() ?: 0}m",
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondaryLight
                        )
                    }
                }
            }

            // Main Action Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEEEEEE))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (!uiState.hasClockedOut) {
                        Column {
                            Text(
                                text = "Catatan Kehadiran",
                                fontFamily = CustomFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimaryLight,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            OutlinedTextField(
                                value = uiState.memo,
                                onValueChange = { onEvent(AttendanceEvent.OnMemoChanged(it)) },
                                placeholder = {
                                    Text(
                                        text = "Ada pesan tambahan? (Opsional)",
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
                                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = Color(0xFFE0E0E0),
                                    focusedBorderColor = Primary
                                )
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Late Warning Indicator
                        if (uiState.lateMinutes > 0) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Error.copy(alpha = 0.08f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_warning_24),
                                    contentDescription = null,
                                    tint = Error,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = uiState.lateMessage,
                                    fontFamily = CustomFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Error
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
                                textAlign = TextAlign.Center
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
                            onClockIn = { onEvent(AttendanceEvent.ClockIn) },
                            onClockOut = { onEvent(AttendanceEvent.ClockOut) },
                            modifier = Modifier.height(56.dp)
                        )
                    }
                }
            }

            // History Link
            Text(
                text = "Lihat Riwayat Presensi",
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onNavigateToHistory() }
                    .padding(vertical = 8.dp, horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
        } // end PullToRefreshBox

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
