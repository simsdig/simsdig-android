package com.android.coreapp.ui.screen.attendance

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.android.coreapp.ui.components.TopBarGeneral
import com.android.coreapp.ui.components.permission.rememberCameraPermissionRequester
import com.android.coreapp.ui.screen.attendance.components.AttendanceStatusCard
import com.android.coreapp.ui.screen.attendance.components.ClockActionButton
import com.android.coreapp.ui.screen.attendance.components.LocationStatusBar
import com.android.coreapp.ui.screen.attendance.components.PhotoCaptureSection
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.utils.DateUtils
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Info
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.Warning
import androidx.compose.ui.platform.LocalContext
import com.android.coreapp.ui.screen.attendance.components.MonthYearPicker
import com.android.domain.model.attendance.Attendance
import com.android.domain.model.attendance.AttendanceStatus
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Composable
fun AttendanceContent(
    uiState: AttendanceUiState,
    onEvent: (AttendanceEvent) -> Unit,
    onNavigateBack: () -> Unit,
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
                title = "Absensi",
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                clockOutTime = uiState.clockOutTime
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

            // Photo Capture
            if (!uiState.hasClockedOut) {
                PhotoCaptureSection(
                    capturedPhotoUri = uiState.capturedPhotoUri,
                    isCameraAvailable = uiState.isCameraAvailable,
                    isUploading = uiState.isUploadingPhoto,
                    onCaptureClick = requestCameraPermission,
                    onRemovePhoto = { onEvent(AttendanceEvent.OnRemovePhoto) }
                )

                // Memo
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
                            .height(100.dp),
                        shape = RoundedCornerShape(12.dp),
                        maxLines = 4
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Clock Action Button
            ClockActionButton(
                hasClockedIn = uiState.hasClockedIn,
                hasClockedOut = uiState.hasClockedOut,
                isSubmitting = uiState.isSubmitting,
                isLocationReady = uiState.locationState == LocationFetchState.Success,
                onClockIn = { onEvent(AttendanceEvent.ClockIn) },
                onClockOut = { onEvent(AttendanceEvent.ClockOut) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Riwayat Absensi
            AttendanceHistorySection(
                records = uiState.attendanceRecords,
                isLoading = uiState.isLoadingRecords,
                isLoadingMore = uiState.isLoadingMore,
                isEndReached = uiState.isEndReached,
                selectedMonth = uiState.selectedMonth,
                selectedYear = uiState.selectedYear,
                onMonthYearChanged = { month, year ->
                    onEvent(AttendanceEvent.OnMonthYearChanged(month, year))
                },
                onLoadMore = { onEvent(AttendanceEvent.LoadMoreHistory) }
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AttendanceHistorySection(
    records: List<Attendance>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    isEndReached: Boolean,
    selectedMonth: Int,
    selectedYear: Int,
    onMonthYearChanged: (Int, Int) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Riwayat Absensi",
                fontFamily = CustomFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            MonthYearPicker(
                selectedMonth = selectedMonth,
                selectedYear = selectedYear,
                onMonthYearChanged = onMonthYearChanged,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Primary,
                        strokeWidth = 2.dp
                    )
                }
            } else if (records.isEmpty()) {
                Text(
                    text = "Belum ada riwayat absensi untuk periode ini",
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    color = TextSecondaryLight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp)
                )
            } else {
                records.forEachIndexed { index, record ->
                    AttendanceHistoryItem(record = record)
                    if (index < records.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = TextSecondaryLight.copy(alpha = 0.2f)
                        )
                    }

                    // Trigger load more when reaching near the end
                    if (index == records.lastIndex - 2 && !isEndReached && !isLoadingMore) {
                        LaunchedEffect(records.size) {
                            onLoadMore()
                        }
                    }
                }

                if (isLoadingMore) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Primary,
                            strokeWidth = 2.dp
                        )
                    }
                }

                if (isEndReached && records.isNotEmpty()) {
                    Text(
                        text = "Semua riwayat telah ditampilkan",
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondaryLight,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AttendanceHistoryItem(
    record: Attendance,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = record.date?.let { DateUtils.formatDate(DateUtils.parseIsoToMillis(it)) } ?: "-",
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimaryLight
            )
            Row(modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    text = "Masuk: ${record.checkInAt?.extractDisplayTime() ?: "--:--"}",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextSecondaryLight
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Keluar: ${record.checkOutAt?.extractDisplayTime() ?: "--:--"}",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextSecondaryLight
                )
            }

            val memo = record.checkInMemo ?: record.checkOutMemo
            if (!memo.isNullOrBlank()) {
                Text(
                    text = memo,
                    fontFamily = CustomFontFamily,
                    fontSize = 11.sp,
                    color = TextSecondaryLight.copy(alpha = 0.7f),
                    maxLines = 2,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        record.status?.let { status ->
            StatusBadge(
                status = status,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

@Composable
private fun StatusBadge(
    status: AttendanceStatus,
    modifier: Modifier = Modifier
) {
    val (bgColor, textColor) = when (status) {
        AttendanceStatus.PRESENT -> Success.copy(alpha = 0.12f) to Success
        AttendanceStatus.LATE -> Warning.copy(alpha = 0.12f) to Warning
        AttendanceStatus.ABSENT -> Error.copy(alpha = 0.12f) to Error
        AttendanceStatus.SICK -> Info.copy(alpha = 0.12f) to Info
        AttendanceStatus.PERMISSION -> Primary.copy(alpha = 0.12f) to Primary
        AttendanceStatus.HOLIDAY -> TextSecondaryLight.copy(alpha = 0.12f) to TextSecondaryLight
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = status.label,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}

private fun String.extractDisplayTime(): String? {
    return try {
        val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
        inputFormat.timeZone = TimeZone.getTimeZone("UTC")
        val outputFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        outputFormat.timeZone = TimeZone.getDefault()
        val date = inputFormat.parse(this)
        date?.let { outputFormat.format(it) }
    } catch (e: Exception) {
        try {
            val fallbackFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
            fallbackFormat.timeZone = TimeZone.getTimeZone("UTC")
            val outputFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            outputFormat.timeZone = TimeZone.getDefault()
            val date = fallbackFormat.parse(this)
            date?.let { outputFormat.format(it) }
        } catch (e2: Exception) {
            null
        }
    }
}
