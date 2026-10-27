package com.android.feature.attendance.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.InfoToast
import com.android.core.designsystem.components.toast.SuccessToast
import com.android.core.designsystem.components.toast.ToastType
import com.android.core.designsystem.theme.DarkAppColors
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.attendance.navigation.AttendanceRoutes
import com.android.feature.attendance.ui.components.AttendanceDialog
import com.android.feature.attendance.ui.components.DialogAction
import com.android.feature.attendance.ui.components.PhotoCaptureSheet
import com.android.feature.attendance.ui.components.ScheduleSheet
import com.android.feature.attendance.ui.components.permission.rememberCameraPermissionRequester
import com.android.feature.attendance.ui.components.permission.rememberLocationPermission
import com.android.feature.attendance.ui.components.scheduleSheet
import com.android.feature.attendance.ui.submission.AttendanceSubmissionEffect
import com.android.feature.attendance.ui.submission.AttendanceSubmissionViewModel
import com.android.feature.attendance.ui.submission.ReportSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

private enum class CaptureFor(val title: String, val button: String) {
    CHECK_IN("Presensi Masuk", "Masuk"),
    CHECK_OUT("Presensi Pulang", "Pulang"),
    PERIODIC_TAP("Kehadiran Berkala", "Konfirmasi Hadir")
}

@Composable
fun AttendanceScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AttendanceViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val model = remember(uiState) { AttendancePresenter.present(uiState) }
    val scope = rememberCoroutineScope()
    val isDark = LocalAppColors.current == DarkAppColors

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastType by remember { mutableStateOf(ToastType.INFO) }
    var lateWarningMinutes by remember { mutableStateOf<Int?>(null) }
    var rejectedMessage by remember { mutableStateOf<String?>(null) }
    var showSchedule by rememberSaveable { mutableStateOf(false) }
    var showReport by rememberSaveable { mutableStateOf(false) }
    var reportMessage by remember { mutableStateOf<String?>(null) }
    var capture by rememberSaveable { mutableStateOf<CaptureFor?>(null) }
    var awaitingPunch by remember { mutableStateOf(false) }
    var confirmCancelLeave by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    val location = rememberLocationPermission(
        onGranted = viewModel::onLocationPermissionGranted,
        onMissing = viewModel::onLocationPermissionDenied
    )
    var pendingCapture by remember { mutableStateOf<CaptureFor?>(null) }
    val requestCamera = rememberCameraPermissionRequester(
        onPermissionGranted = { capture = pendingCapture },
        onPermanentlyDenied = viewModel::onCameraUnavailable
    )

    val refreshNeeded by navController.currentBackStackEntry
        ?.savedStateHandle
        ?.getStateFlow(AttendanceRoutes.REFRESH_KEY, false)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
    LaunchedEffect(refreshNeeded) {
        if (refreshNeeded) {
            viewModel.refresh()
            navController.currentBackStackEntry?.savedStateHandle?.set(AttendanceRoutes.REFRESH_KEY, false)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                AttendanceEffect.NavigateBack -> navController.popBackStack()
                is AttendanceEffect.ShowToast -> {
                    toastMessage = effect.message
                    toastType = effect.type
                }
                is AttendanceEffect.ShowLateWarningDialog -> lateWarningMinutes = effect.lateMinutes
                is AttendanceEffect.ShowRejected -> rejectedMessage = effect.message
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3000)
            toastMessage = null
        }
    }

    val busy = uiState.isSubmitting || uiState.isPeriodicSubmitting
    LaunchedEffect(awaitingPunch, busy, uiState.capturedPhotoUri) {
        if (awaitingPunch && !busy && uiState.capturedPhotoUri == null) {
            awaitingPunch = false
            capture = null
        }
    }

    fun punch(kind: CaptureFor) {
        when (kind) {
            CaptureFor.CHECK_IN -> viewModel.clockIn()
            CaptureFor.CHECK_OUT -> viewModel.clockOut()
            CaptureFor.PERIODIC_TAP -> viewModel.periodicTap()
        }
    }

    fun onAction(intent: ActionIntent) {
        val kind = when (intent) {
            ActionIntent.CHECK_IN -> CaptureFor.CHECK_IN
            ActionIntent.CHECK_OUT -> CaptureFor.CHECK_OUT
            ActionIntent.PERIODIC_TAP -> CaptureFor.PERIODIC_TAP
            ActionIntent.REPORT_ABSENCE -> {
                reportMessage = null
                showReport = true
                return
            }
            ActionIntent.RETRY_LOCATION -> return viewModel.retryLocation()
            ActionIntent.REQUEST_LOCATION -> return location.ask()
            ActionIntent.NONE -> return
        }
        if (uiState.isPhotoRequired) {
            pendingCapture = kind
            requestCamera()
        } else {
            punch(kind)
        }
    }

    Box(modifier = modifier) {
        AttendanceContent(
            model = model,
            memo = uiState.memo,
            isRefreshing = uiState.isRefreshing,
            isDark = isDark,
            onBack = { navController.popBackStack() },
            onOpenSchedule = { showSchedule = true },
            onOpenHistory = {
                navController.navigate(AttendanceRoutes.HISTORY) { launchSingleTop = true }
            },
            onMemoChanged = viewModel::onMemoChanged,
            onAction = ::onAction,
            onCancelLeave = { confirmCancelLeave = true },
            onOpenEvidence = { leave -> leave.photo?.let { openEvidence(context, it) } },
            onRefresh = viewModel::refresh
        )

        SuccessToast(
            visible = toastMessage != null && toastType == ToastType.SUCCESS,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
        ErrorToast(
            visible = toastMessage != null && toastType == ToastType.ERROR,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
        InfoToast(
            visible = toastMessage != null && (toastType == ToastType.INFO || toastType == ToastType.WARNING),
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }

    if (showSchedule) {
        ScheduleSheet(
            sheet = scheduleSheet(uiState.week, schoolDay(uiState), uiState.activeSlot),
            onDismiss = { showSchedule = false }
        )
    }

    capture?.let { kind ->
        PhotoCaptureSheet(
            title = kind.title,
            buttonLabel = kind.button,
            photo = uiState.capturedPhotoUri,
            isBusy = busy || uiState.isUploadingPhoto,
            onCaptured = { file ->
                viewModel.onPhotoCaptured(Uri.fromFile(file))
                scope.launch {
                    val bytes = withContext(Dispatchers.IO) { runCatching { file.readBytes() }.getOrNull() }
                    if (bytes != null) viewModel.onPhotoReadyForUpload(bytes, file.name)
                }
            },
            onCaptureFailed = {
                toastMessage = "Foto gagal diambil. Coba lagi."
                toastType = ToastType.ERROR
            },
            onRetake = viewModel::onRemovePhoto,
            onSubmit = {
                awaitingPunch = true
                punch(kind)
            },
            onDismiss = {
                awaitingPunch = false
                capture = null
            }
        )
    }

    val reportViewModel: AttendanceSubmissionViewModel = koinViewModel()
    val reportState by reportViewModel.uiState.collectAsStateWithLifecycle()
    if (showReport && !reportState.isLoading) {
        ReportSheetHost(
            viewModel = reportViewModel,
            message = reportMessage,
            onMessage = { reportMessage = it },
            onFiled = { message ->
                showReport = false
                viewModel.refresh()
                toastMessage = message
                toastType = ToastType.SUCCESS
            },
            onDismiss = { showReport = false }
        )
    }

    val configError = uiState.configError
    if (configError != null && uiState.config == null) {
        AttendanceDialog(
            title = "Gagal Memuat",
            body = "Jadwal presensi tidak dapat dimuat. Periksa koneksi internet, lalu coba lagi.",
            actions = listOf(
                DialogAction("Tutup") { navController.popBackStack() },
                DialogAction("Coba Lagi") { viewModel.refresh() }
            ),
            onDismiss = { navController.popBackStack() }
        )
    }

    val failed = uiState.failedPunches.firstOrNull()
    val rejected = rejectedMessage
    when {
        rejected != null -> AttendanceDialog(
            title = "Presensi Ditolak",
            body = rejected,
            actions = listOf(DialogAction("OK") { rejectedMessage = null }),
            onDismiss = { rejectedMessage = null }
        )
        failed != null -> {
            val notice = AttendancePresenter.refusedNotice(failed, uiState.config?.timeZone)
            AttendanceDialog(
                title = notice.title,
                body = notice.body,
                actions = listOf(DialogAction("OK") { viewModel.onDismissFailedPunch(failed.clientRequestId) }),
                onDismiss = { viewModel.onDismissFailedPunch(failed.clientRequestId) }
            )
        }
    }

    if (confirmCancelLeave) {
        AttendanceDialog(
            title = "Batalkan Laporan?",
            body = "Hari ini dan tanggal berikutnya kembali kosong, dan presensi bisa dilakukan lagi.",
            actions = listOf(
                DialogAction("Kembali") { confirmCancelLeave = false },
                DialogAction("Batalkan", isDestructive = true) {
                    confirmCancelLeave = false
                    viewModel.cancelLeave()
                }
            ),
            onDismiss = { confirmCancelLeave = false }
        )
    }

    lateWarningMinutes?.let { minutes ->
        AttendanceDialog(
            title = "Kamu terlambat",
            body = "Presensi masuk tercatat terlambat ${AttendancePresenter.durationLabel(minutes)}.",
            actions = listOf(DialogAction("OK") { lateWarningMinutes = null }),
            onDismiss = { lateWarningMinutes = null }
        )
    }

    if (uiState.showMockLocationDialog) {
        AttendanceDialog(
            title = "Lokasi palsu terdeteksi",
            body = uiState.locationErrorMessage
                ?: "Fake GPS terdeteksi. Nonaktifkan aplikasi lokasi palsu lalu coba lagi.",
            actions = listOf(
                DialogAction("Kembali") {
                    viewModel.dismissMockLocationDialog()
                    navController.popBackStack()
                },
                DialogAction("Coba Lagi") { viewModel.retryLocation() }
            ),
            onDismiss = viewModel::dismissMockLocationDialog
        )
    }
}

@Composable
private fun ReportSheetHost(
    viewModel: AttendanceSubmissionViewModel,
    message: String?,
    onMessage: (String?) -> Unit,
    onFiled: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var lastToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AttendanceSubmissionEffect.ShowToast ->
                    if (effect.type == ToastType.SUCCESS) lastToast = effect.message else onMessage(effect.message)
                AttendanceSubmissionEffect.StatusChanged -> onFiled(lastToast ?: "Laporan terkirim.")
            }
        }
    }

    ReportSheet(
        uiState = state,
        message = message,
        onSelectStatus = {
            onMessage(null)
            viewModel.selectStatus(it)
        },
        onFromDateChanged = viewModel::onFromDateChanged,
        onToDateChanged = viewModel::onToDateChanged,
        onNoteChanged = viewModel::onNoteChanged,
        onEvidenceSelected = viewModel::onEvidenceSelected,
        onRemoveEvidence = viewModel::removeEvidence,
        onSubmit = {
            onMessage(null)
            viewModel.submit()
        },
        onRetry = viewModel::retry,
        onDismiss = onDismiss
    )
}

internal fun openEvidence(context: Context, url: Any) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.toString()))) }
        .onFailure { Log.w("AttendanceScreen", "No app opened the attachment", it) }
}

private fun schoolDay(state: AttendanceUiState): DayOfWeek {
    val config = state.config
    return runCatching { Instant.parse(config!!.serverTime).atZone(ZoneId.of(config.timeZone)).dayOfWeek }
        .getOrElse { java.time.LocalDate.now().dayOfWeek }
}
