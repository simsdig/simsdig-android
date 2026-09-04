package com.android.core.designsystem.components.toast

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.android.core.designsystem.R
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.Warning
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

enum class ToastType { SUCCESS, ERROR, WARNING, INFO }

data class ToastData(
    val message: String,
    val type: ToastType,
    val durationMs: Long = 3000L,
    /** Buzzes the device once when the toast appears — for alerts easy to miss on-screen
     *  (e.g. a fullscreen exam runner) rather than routine confirmations. */
    val vibrate: Boolean = false,
)

/**
 * App-wide toast bus. Feed it from ViewModels/Screens with [showToast] (suspend, preferred
 * from a coroutine you already own) or [showToastGlobal] (fire-and-forget from non-suspend code).
 * [GlobalToast] is mounted once at the root of the app and renders whatever is emitted here.
 */
object ToastManager {
    private val _toastEvents = MutableSharedFlow<ToastData>()
    val toastEvents = _toastEvents.asSharedFlow()

    suspend fun showToast(
        message: String,
        type: ToastType = ToastType.INFO,
        durationMs: Long = 3000L,
        vibrate: Boolean = false,
    ) {
        _toastEvents.emit(ToastData(message, type, durationMs, vibrate))
    }

    fun showToastGlobal(
        message: String,
        type: ToastType = ToastType.INFO,
        durationMs: Long = 3000L,
        vibrate: Boolean = false,
    ) {
        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.Main) {
            _toastEvents.emit(ToastData(message, type, durationMs, vibrate))
        }
    }
}

private fun vibrateOnce(context: Context) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        manager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }
    vibrator.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
}

@Composable
fun GlobalToast() {
    var visible by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ToastType.INFO) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // A vibrate-worthy toast can arrive while the app is backgrounded (e.g. the exam-runner
    // report resolves within ~150ms of ON_STOP, well before the student switches back) — Android
    // silently drops Vibrator calls from apps not in the foreground, with no exception raised.
    // The toast itself doesn't need this: its `visible` state just gets painted once the window
    // regains focus, but a vibration has no such replay, so queue it for the next ON_RESUME instead.
    var pendingVibrate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ToastManager.toastEvents.collectLatest { data ->
            message = data.message
            type = data.type
            visible = true
            if (data.vibrate) {
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    vibrateOnce(context)
                } else {
                    pendingVibrate = true
                }
            }
            delay(data.durationMs)
            visible = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && pendingVibrate) {
                pendingVibrate = false
                vibrateOnce(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 16.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        CustomToast(
            visible = visible,
            message = message,
            type = type
        )
    }
}

@Composable
fun CustomToast(
    visible: Boolean,
    message: String,
    type: ToastType,
    modifier: Modifier = Modifier
) {
    val backgroundColor = when (type) {
        ToastType.SUCCESS -> Success
        ToastType.ERROR -> Error
        ToastType.WARNING -> Warning
        ToastType.INFO -> Info
    }

    val iconRes = when (type) {
        ToastType.SUCCESS -> R.drawable.ic_check_circle_24
        ToastType.ERROR -> R.drawable.ic_error_24
        ToastType.WARNING -> R.drawable.ic_warning_24
        ToastType.INFO -> R.drawable.ic_error_24 // Using error icon for info as per original code
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        ),
        exit = fadeOut() + scaleOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                // Wrap-content and already centred by GlobalToast, so a plain cap is enough: a long
                // message wraps at a readable width on a tablet instead of spanning the screen.
                .widthIn(max = Dimens.MAX_CONTENT_WIDTH)
                .clip(RoundedCornerShape(12.dp))
                .background(backgroundColor)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(Dimens.ICON_SIZE)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = message,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = CustomFontFamily,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun SuccessToast(
    visible: Boolean,
    message: String,
    modifier: Modifier = Modifier
) {
    CustomToast(visible, message, ToastType.SUCCESS, modifier)
}

@Composable
fun ErrorToast(
    visible: Boolean,
    message: String,
    modifier: Modifier = Modifier
) {
    CustomToast(visible, message, ToastType.ERROR, modifier)
}

@Composable
fun InfoToast(
    visible: Boolean,
    message: String,
    modifier: Modifier = Modifier
) {
    CustomToast(visible, message, ToastType.INFO, modifier)
}

@AdaptivePreviews
@Composable
private fun CustomToastPreview() {
    CoreAppTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            CustomToast(
                visible = true,
                message = "Gagal menyimpan perubahan. Periksa koneksi internet lalu coba lagi, atau " +
                    "hubungi admin sekolah jika masalah berlanjut (E-100003)",
                type = ToastType.ERROR
            )
        }
    }
}
