package com.android.feature.attendance.ui.components

import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BlackNeutral
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.attendance.R
import java.io.File
import java.util.concurrent.Executor

/**
 * Figma "Camera sheet": the photo a schedule requires, taken inside the attendance screen.
 *
 * Live, the viewfinder carries a face guide, the shutter and the camera switch, and the button
 * below stays off — there is nothing to send. Once a shot is taken it shows in place with an
 * "Ulangi" pill, and the button sends the punch with it.
 *
 * @param photo the captured photo, or null while the viewfinder is live.
 * @param onCaptured the shot as a JPEG file, already upright and unmirrored in its EXIF.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhotoCaptureSheet(
    title: String,
    buttonLabel: String,
    photo: Any?,
    isBusy: Boolean,
    onCaptured: (File) -> Unit,
    onCaptureFailed: () -> Unit,
    onRetake: () -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val camera = rememberCameraCapture()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = BorderRadius.xxl, topEnd = BorderRadius.xxl),
        containerColor = BackgroundBodySolid,
        dragHandle = { SheetDragHandle() }
    ) {
        PhotoCaptureContent(
            title = title,
            buttonLabel = buttonLabel,
            photo = photo,
            isBusy = isBusy,
            viewfinder = { CameraViewfinder(camera) },
            onShutter = { camera.capture(onCaptured, onCaptureFailed) },
            onSwitchCamera = camera::switch,
            onRetake = onRetake,
            onSubmit = onSubmit
        )
    }
}

/** The sheet's body, stateless: the previews hand it a blank viewfinder. */
@Composable
internal fun PhotoCaptureContent(
    title: String,
    buttonLabel: String,
    photo: Any?,
    isBusy: Boolean,
    viewfinder: @Composable BoxScope.() -> Unit,
    onShutter: () -> Unit,
    onSwitchCamera: () -> Unit,
    onRetake: () -> Unit,
    onSubmit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = TextPrimaryLight)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(BorderRadius.xxl))
                .background(BlackNeutral)
        ) {
            if (photo != null) {
                AsyncImage(
                    model = photo,
                    contentDescription = "Foto yang akan dikirim",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                viewfinder()
                FaceGuide(Modifier.fillMaxSize())
            }
            CameraControls(
                isPreview = photo != null,
                enabled = !isBusy,
                onShutter = onShutter,
                onSwitchCamera = onSwitchCamera,
                onRetake = onRetake,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        ButtonCustom(
            text = buttonLabel,
            onClick = onSubmit,
            enabled = photo != null && !isBusy,
            isFullWidth = true
        )
    }
}

/** The gradient bar along the camera's bottom edge: shutter and switch live, "Ulangi" after a shot. */
@Composable
private fun CameraControls(
    isPreview: Boolean,
    enabled: Boolean,
    onShutter: () -> Unit,
    onSwitchCamera: () -> Unit,
    onRetake: () -> Unit,
    modifier: Modifier = Modifier
) {
    val controlFill = BlackNeutral.copy(alpha = 0.40f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(BlackNeutral.copy(alpha = 0f), BlackNeutral.copy(alpha = 0.45f))))
            .padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.xxl, bottom = Spacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isPreview) {
            Row(
                modifier = Modifier
                    .heightIn(min = CONTROL_SIZE)
                    .clip(RoundedCornerShape(BorderRadius.full))
                    .background(controlFill)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onRetake)
                    .padding(start = Spacing.sm, end = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_ph_arrow_counter_clockwise),
                    contentDescription = null,
                    tint = WhiteNeutral,
                    modifier = Modifier.size(CONTROL_ICON_SIZE)
                )
                Text(text = "Ulangi", style = MaterialTheme.typography.labelMedium, color = WhiteNeutral)
            }
        } else {
            Spacer(Modifier.size(CONTROL_SIZE))
            Box(
                modifier = Modifier
                    .size(SHUTTER_SIZE)
                    .clip(CircleShape)
                    .background(BlackNeutral.copy(alpha = 0.55f))
                    .border(1.5.dp, WhiteNeutral.copy(alpha = 0.45f), CircleShape)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onShutter)
                    .semantics { contentDescription = "Ambil foto" },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(SHUTTER_INNER_SIZE)
                        .clip(CircleShape)
                        .background(WhiteNeutral)
                )
            }
            Box(
                modifier = Modifier
                    .size(CONTROL_SIZE)
                    .clip(CircleShape)
                    .background(controlFill)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onSwitchCamera)
                    .semantics { contentDescription = "Ganti kamera" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_ph_camera_rotate),
                    contentDescription = null,
                    tint = WhiteNeutral,
                    modifier = Modifier.size(CONTROL_ICON_SIZE)
                )
            }
        }
    }
}

/**
 * The dashed face-and-shoulders outline, scaled from the design's 380dp box so it keeps its place
 * on any width.
 */
@Composable
private fun FaceGuide(modifier: Modifier) {
    val stroke = WhiteNeutral
    Box(
        modifier = modifier.drawWithContent {
            val unit = size.width / GUIDE_BOX
            val dash = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))
            )
            drawOval(
                color = stroke,
                topLeft = Offset(115f * unit, 40f * unit),
                size = Size(150f * unit, 190f * unit),
                style = dash
            )
            val shoulders = Path().apply {
                moveTo(41f * unit, 380f * unit)
                cubicTo(41f * unit, 302f * unit, 109f * unit, 262f * unit, 190f * unit, 262f * unit)
                cubicTo(271f * unit, 262f * unit, 339f * unit, 302f * unit, 339f * unit, 380f * unit)
            }
            drawPath(shoulders, color = stroke, style = dash)
        }
    )
}

/** The live CameraX session behind the viewfinder, and the shutter that writes a frame to disk. */
internal class CameraCapture {
    var lensFacing by mutableIntStateOf(CameraSelector.LENS_FACING_FRONT)
        private set
    internal var imageCapture: ImageCapture? = null
    internal var cacheDir: File? = null
    internal var executor: Executor? = null

    fun switch() {
        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
            CameraSelector.LENS_FACING_BACK
        } else {
            CameraSelector.LENS_FACING_FRONT
        }
    }

    fun capture(onCaptured: (File) -> Unit, onFailed: () -> Unit) {
        val capture = imageCapture ?: return onFailed()
        val dir = cacheDir ?: return onFailed()
        val file = File.createTempFile("attendance_", ".jpg", dir)
        val metadata = ImageCapture.Metadata().apply {
            // A selfie is saved as the viewfinder showed it, not as the sensor sees it.
            isReversedHorizontal = lensFacing == CameraSelector.LENS_FACING_FRONT
        }
        val options = ImageCapture.OutputFileOptions.Builder(file).setMetadata(metadata).build()
        val executor = executor ?: return onFailed()
        capture.takePicture(
            options,
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) = onCaptured(file)

                override fun onError(exception: ImageCaptureException) {
                    Log.w("PhotoCaptureSheet", "Capture failed", exception)
                    file.delete()
                    onFailed()
                }
            }
        )
    }
}

@Composable
internal fun rememberCameraCapture(): CameraCapture = remember { CameraCapture() }

@Composable
private fun BoxScope.CameraViewfinder(camera: CameraCapture) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // A TextureView rather than the default SurfaceView: a SurfaceView draws in its own
            // window and ignores the box's rounded clip, leaving square corners on the viewfinder.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val lensFacing = camera.lensFacing

    DisposableEffect(lensFacing, lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        camera.cacheDir = context.cacheDir
        camera.executor = mainExecutor
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                camera.imageCapture = capture
            }.onFailure { e -> Log.w("PhotoCaptureSheet", "Camera bind failed for lens $lensFacing", e) }
        }, mainExecutor)
        onDispose {
            camera.imageCapture = null
            runCatching { providerFuture.get().unbindAll() }
        }
    }

    AndroidView(factory = { previewView }, modifier = Modifier.matchParentSize())
}

private const val GUIDE_BOX = 380f
private val CONTROL_SIZE = 44.dp
private val CONTROL_ICON_SIZE = 22.dp
private val SHUTTER_SIZE = 68.dp
private val SHUTTER_INNER_SIZE = 56.dp
