package com.android.feature.attendance.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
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
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.MainColor
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WarningDark
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.components.AttendanceActionBar
import com.android.feature.attendance.ui.components.ConfigErrorCard
import com.android.feature.attendance.ui.components.DayArcCard
import com.android.feature.attendance.ui.components.FailedPunchCard
import com.android.feature.attendance.ui.components.HolidayBanner
import com.android.feature.attendance.ui.components.HolidayCard
import com.android.feature.attendance.ui.components.NoScheduleCard
import com.android.feature.attendance.ui.components.PeriodicTapCard
import com.android.feature.attendance.ui.components.PunchEvidenceCard
import com.android.feature.attendance.ui.components.ReportAbsenceLink
import com.android.feature.attendance.ui.components.RequirementChecklist
import com.android.feature.attendance.ui.components.TodaySchedulesCard
import com.android.feature.attendance.ui.components.TopBarGeneral
import com.android.feature.attendance.ui.components.permission.rememberCameraPermissionRequester
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceContent(
    uiState: AttendanceUiState,
    actions: AttendanceActions,
    onNavigateBack: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSubmission: () -> Unit,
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
            val photoFile = File.createTempFile("attendance_", ".jpg", context.cacheDir)
            photoUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            cameraLauncher.launch(photoUri!!)
        },
        onPermanentlyDenied = { actions.onCameraUnavailable() }
    )

    Scaffold(
        topBar = { TopBarGeneral(title = "Presensi", onBackClick = onNavigateBack) },
        bottomBar = {
            // Nothing to punch on a day that owes nothing — a holiday the calendar closed, or a day
            // with no schedule (KB SG-A-12 rule 12) — and nothing to punch with when the config never
            // arrived, so the bar goes with the rest of the flow rather than staying to explain
            // itself: the card above already names the reason, and a disabled button under it would
            // only invite a tap.
            if (!uiState.hasNoObligationToday && !uiState.isConfigUnavailable) {
                AttendanceActionBar(
                    uiState = uiState,
                    onClockIn = { actions.onClockIn() },
                    onClockOut = { actions.onClockOut() },
                    onCapturePhoto = { requestCameraPermission() }
                )
            }
        },
        containerColor = BackgroundDefaultLight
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
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Above everything, including the arc: an offline punch the server refused is the
                // one thing on this screen that contradicts what the reader already believes
                // happened, and the arc below will happily show the day as empty without saying why.
                FailedPunchCard(
                    uiState = uiState,
                    onDismiss = { actions.onDismissFailedPunch(it) }
                )

                val configError = uiState.configError
                val holiday = uiState.holiday
                if (configError != null) {
                    // Before any of it: with no config there is no window, no slot and no
                    // requirement to render, so the flow below would be an empty shell around a
                    // dead button. The recap and history link stay — they answer a different
                    // question and do not depend on today's config.
                    ConfigErrorCard(
                        message = configError,
                        onRetry = { actions.onRefresh() },
                        isRetrying = uiState.isRefreshing
                    )
                } else if (uiState.isHolidayWithoutObligation && holiday != null) {
                    // The whole punch flow steps aside: an arc over a day with no window, a
                    // checklist of requirements for a punch nobody can make, and an evidence card
                    // for a day that files nothing all describe an obligation that doesn't exist.
                    HolidayCard(holiday = holiday, dateLabel = uiState.currentDate)
                } else if (uiState.hasNoObligationToday) {
                    // Same reasoning, for a day the reader's group simply has no schedule on.
                    NoScheduleCard(dateLabel = uiState.currentDate)
                } else {
                    // A holiday the reader's group still works through (a guard, say): the flow stays,
                    // the banner says why the day is unusual. Above the arc, since it changes how
                    // everything under it reads.
                    if (holiday != null) {
                        HolidayBanner(holiday = holiday)
                    }

                    DayArcCard(
                        uiState = uiState,
                        onRetryLocation = { actions.onRetryLocation() }
                    )

                    TodaySchedulesCard(
                        schedules = uiState.todaySchedules,
                        activeScheduleId = uiState.activeSlot?.scheduleId.orEmpty()
                    )

                    // The server's own verdict on a punch that already landed. The arc warns about
                    // lateness before the fact; this reports it after, and only when the record says so.
                    if (uiState.lateMinutes > 0 && uiState.lateMessage.isNotBlank()) {
                        NoticeCard(message = uiState.lateMessage)
                    }

                    RequirementChecklist(
                        uiState = uiState,
                        onCapturePhoto = { requestCameraPermission() },
                        onRemovePhoto = { actions.onRemovePhoto() },
                        onMemoChanged = { actions.onMemoChanged(it) }
                    )

                    // Hides itself outside the school hours and on a schedule that asks for none.
                    PeriodicTapCard(
                        uiState = uiState,
                        onTap = { actions.onPeriodicTap() },
                        onCapturePhoto = { requestCameraPermission() }
                    )

                    // Directly under the checklist: what today still needs, then what was already sent.
                    // The card hides itself when no punch has landed yet.
                    PunchEvidenceCard(uiState = uiState)
                }

                // Outside the day's own branch on purpose: a reader with nothing owed today can still
                // file Sakit for tomorrow, and one whose config failed has nothing to file against.
                if (uiState.canReportAbsence) {
                    ReportAbsenceLink(onClick = onNavigateToSubmission)
                }

                // The month's recap used to sit here. It belongs to the history screen, which is
                // where it still is: this screen answers "what do I do now", and a monthly tally
                // answers a question nobody opened it to ask.
                HistoryLink(onClick = onNavigateToHistory)
            }
        }
    }
}

/** Indonesian day parts, off the same server-corrected clock the arc runs on. */
private fun greetingFor(secondOfDay: Int): String = when {
    secondOfDay < 0 -> "Selamat datang"
    secondOfDay < 11 * 3600 -> "Selamat pagi"
    secondOfDay < 15 * 3600 -> "Selamat siang"
    secondOfDay < 18 * 3600 + 1800 -> "Selamat sore"
    else -> "Selamat malam"
}

@Composable
private fun NoticeCard(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WarningDark.copy(alpha = 0.10f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_warning_24),
            contentDescription = null,
            tint = WarningDark,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            fontFamily = CustomFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            // The message needs a proper ink tone to stay readable; the icon carries the semantics.
            color = TextPrimaryLight,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun HistoryLink(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Lihat riwayat presensi",
            modifier = Modifier.weight(1f),
            fontFamily = CustomFontFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Primary
        )
        Icon(
            painter = painterResource(R.drawable.ic_arrow_forward_24),
            contentDescription = null,
            tint = Primary,
            modifier = Modifier.size(16.dp)
        )
    }
}
