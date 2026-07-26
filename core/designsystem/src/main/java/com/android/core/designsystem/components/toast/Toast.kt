package com.android.core.designsystem.components.toast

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.R
import com.android.core.designsystem.components.Dimens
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
    val type: ToastType
)

/**
 * App-wide toast bus. Feed it from ViewModels/Screens with [showToast] (suspend, preferred
 * from a coroutine you already own) or [showToastGlobal] (fire-and-forget from non-suspend code).
 * [GlobalToast] is mounted once at the root of the app and renders whatever is emitted here.
 */
object ToastManager {
    private val _toastEvents = MutableSharedFlow<ToastData>()
    val toastEvents = _toastEvents.asSharedFlow()

    suspend fun showToast(message: String, type: ToastType = ToastType.INFO) {
        _toastEvents.emit(ToastData(message, type))
    }

    fun showToastGlobal(message: String, type: ToastType = ToastType.INFO) {
        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.Main) {
            _toastEvents.emit(ToastData(message, type))
        }
    }
}

@Composable
fun GlobalToast() {
    var visible by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ToastType.INFO) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        ToastManager.toastEvents.collectLatest { data ->
            message = data.message
            type = data.type
            visible = true
            delay(3000)
            visible = false
        }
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
