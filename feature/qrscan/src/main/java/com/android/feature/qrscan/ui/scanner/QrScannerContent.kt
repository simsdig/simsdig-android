package com.android.feature.qrscan.ui.scanner

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.feature.qrscan.ui.components.permission.PermissionRationaleDialog
import com.android.feature.qrscan.ui.components.permission.PermissionState
import com.android.feature.qrscan.ui.components.permission.getPermissionState
import com.android.feature.qrscan.ui.components.permission.hasPermission
import com.android.feature.qrscan.ui.components.permission.openAppSettings
import com.android.feature.qrscan.ui.result.QrResultSheet

/**
 * The scanner surface: a camera, a viewfinder and a result.
 *
 * There is deliberately nothing here about *what* is being scanned — no feature name, no wording
 * about attendance, no list of code types. It reads a code, hands the string to the ViewModel and
 * renders whatever came back, which is what lets Core add a QR feature without an app release.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScannerContent(
    uiState: QrScannerUiState,
    onQrCodeDetected: (String) -> Unit,
    onToggleTorch: () -> Unit,
    onDismissOutcome: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember { mutableStateOf(context.hasPermission(Manifest.permission.CAMERA)) }
    var permanentlyDenied by remember { mutableStateOf(false) }
    var showRationale by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    val zoom = rememberScannerZoomState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            val state = activity?.getPermissionState(Manifest.permission.CAMERA)
            permanentlyDenied = state == PermissionState.PERMANENTLY_DENIED
            showRationale = !permanentlyDenied
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // Granting the permission in system settings does not come back through the launcher, so the
    // screen re-checks on every resume — otherwise the trip to settings ends on a dead screen.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = context.hasPermission(Manifest.permission.CAMERA)
                hasCameraPermission = granted
                if (granted) permanentlyDenied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasCameraPermission) {
            QrCameraPreview(
                torchOn = uiState.torchOn,
                isPaused = uiState.isPaused,
                zoom = zoom,
                onQrCodeDetected = onQrCodeDetected,
                onFlashAvailable = { hasFlash = it },
                modifier = Modifier.fillMaxSize(),
            )

            ScannerViewfinder(
                isActive = !uiState.isPaused,
                modifier = Modifier.fillMaxSize(),
            )

            // Wrap-content and already centred by the Box, so a plain widthIn is enough (see
            // Modifier.contentWidth): it stops a refusal sentence running the whole width of a
            // tablet under a 300dp viewfinder, and does nothing on a phone.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp, vertical = 40.dp)
                    .widthIn(max = Dimens.MAX_CONTENT_WIDTH),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (zoom.canZoom) {
                    ScannerZoomChips(zoom = zoom)
                    Spacer(modifier = Modifier.height(18.dp))
                }

                ScannerCaption(uiState = uiState)
            }

            if (uiState.isSubmitting) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp),
                )
            }
        } else {
            CameraBlockedState(
                permanentlyDenied = permanentlyDenied,
                onGrant = {
                    if (permanentlyDenied) context.openAppSettings()
                    else permissionLauncher.launch(Manifest.permission.CAMERA)
                },
                onBack = onBack,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
                    // ButtonCustom(isFullWidth = true) caps itself but still reports the full width
                    // to this column, so without a cap here the explanation above the buttons would
                    // wrap at the window's width instead of at theirs.
                    .widthIn(max = Dimens.MAX_CONTENT_WIDTH),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScannerIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Kembali",
                onClick = onBack,
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pindai Kode QR",
                    color = Color.White,
                    fontFamily = CustomFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Arahkan kamera ke kode di layar",
                    color = Color.White.copy(alpha = 0.75f),
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                )
            }

            if (hasCameraPermission && hasFlash) {
                ScannerIconButton(
                    icon = if (uiState.torchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    contentDescription = if (uiState.torchOn) "Matikan senter" else "Nyalakan senter",
                    onClick = onToggleTorch,
                )
            }
        }
    }

    uiState.outcome?.let { outcome ->
        ModalBottomSheet(
            onDismissRequest = onDismissOutcome,
            containerColor = BackgroundBodySolid,
            sheetState = rememberModalBottomSheetState(),
        ) {
            QrResultSheet(
                outcome = outcome,
                onScanAgain = onDismissOutcome,
                onClose = onBack,
            )
        }
    }

    if (showRationale) {
        PermissionRationaleDialog(
            title = "Izin Kamera Diperlukan",
            message = "Kamera dipakai untuk membaca kode QR. Tidak ada foto yang disimpan atau dikirim.",
            onConfirm = {
                showRationale = false
                permissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onDismiss = { showRationale = false },
        )
    }
}

/**
 * The line under the viewfinder: the standing instruction, or the last refusal while it matters.
 * A recoverable refusal is said here rather than in a dialog, because the camera is still running
 * and the fix is usually to keep pointing.
 */
@Composable
private fun ScannerCaption(
    uiState: QrScannerUiState,
    modifier: Modifier = Modifier,
) {
    val hint = uiState.hint
    val countdown = uiState.cooldownSeconds

    // Held past the point the hint clears, so the text does not blank out mid-fade.
    var lastHint by remember { mutableStateOf("") }
    LaunchedEffect(hint) { if (hint != null) lastHint = hint }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(visible = hint != null, enter = fadeIn(), exit = fadeOut()) {
            Text(
                text = lastHint,
                color = Color.White,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }

        if (countdown > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Bisa memindai lagi dalam $countdown detik",
                color = Color.White.copy(alpha = 0.8f),
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }

        if (hint == null) {
            Text(
                text = "Kode akan terbaca sendiri begitu masuk bingkai",
                color = Color.White.copy(alpha = 0.8f),
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Shown instead of the camera when the permission is missing — never a blank screen. */
@Composable
private fun CameraBlockedState(
    permanentlyDenied: Boolean,
    onGrant: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(color = Color.White.copy(alpha = 0.12f), shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.NoPhotography,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(34.dp),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Kamera belum diizinkan",
            color = Color.White,
            fontFamily = CustomFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (permanentlyDenied) {
                "Izin kamera diblokir. Buka pengaturan aplikasi, aktifkan Kamera, lalu kembali " +
                    "ke sini — pemindaian langsung jalan."
            } else {
                "Aplikasi butuh kamera untuk membaca kode QR. Tidak ada foto yang disimpan."
            },
            color = Color.White.copy(alpha = 0.75f),
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(24.dp))

        ButtonCustom(
            text = if (permanentlyDenied) "Buka Pengaturan" else "Izinkan Kamera",
            onClick = onGrant,
            isFullWidth = true,
            backgroundColor = Primary,
        )

        Spacer(modifier = Modifier.height(8.dp))

        ButtonCustom(
            text = "Kembali",
            onClick = onBack,
            isFullWidth = true,
            backgroundColor = Color.Transparent,
            textColor = Color.White,
            borderColor = Color.White.copy(alpha = 0.5f),
        )
    }
}

// === Previews ===

/**
 * The permission-refused state at all three window widths (see [AdaptivePreviews]). The scanner
 * itself cannot be previewed — it needs a camera and a permission launcher — so this is the one
 * branch of the screen a preview can stand behind; the live camera has to be checked on a device.
 */
@AdaptivePreviews
@Composable
private fun CameraBlockedStatePreview() {
    CoreAppTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            CameraBlockedState(
                permanentlyDenied = true,
                onGrant = {},
                onBack = {},
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
                    .widthIn(max = Dimens.MAX_CONTENT_WIDTH),
            )
        }
    }
}

@Composable
private fun ScannerIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(42.dp)
            .background(color = Color.Black.copy(alpha = 0.35f), shape = CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
    }
}
