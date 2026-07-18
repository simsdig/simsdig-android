package com.android.feature.achievement.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.Warning
import com.android.feature.achievement.R

enum class ToastType { SUCCESS, ERROR, WARNING, INFO }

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
