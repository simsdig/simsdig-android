package com.android.core.designsystem.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary

@Composable
fun ButtonCustom(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isFullWidth: Boolean = false,
    backgroundColor: Color = Primary,
    textColor: Color = Color.White,
    borderColor: Color? = null,
    icon: @Composable (() -> Unit)? = null,
    animatedText: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            // Full width, but never wider than a form column: on a tablet a full-width button is
            // 640dp and centred, on a phone the cap does nothing (see Modifier.contentWidth).
            .then(if (isFullWidth) Modifier.fillMaxWidth().contentWidth() else Modifier)
            .height(48.dp),
        shape = RoundedCornerShape(10.dp),
        border = borderColor?.let {
            BorderStroke(1.dp, if (enabled) it else it.copy(alpha = 0.5f))
        },
        colors = ButtonDefaults.buttonColors(
            containerColor = backgroundColor,
            contentColor = textColor,
            disabledContainerColor = backgroundColor.copy(alpha = 0.5f),
            disabledContentColor = textColor.copy(alpha = 0.5f)
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                icon()
                Spacer(modifier = Modifier.width(8.dp))
            }
            if (animatedText) {
                AnimatedContent(
                    targetState = text,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(180)) + scaleIn(initialScale = 0.96f, animationSpec = tween(180)))
                            .togetherWith(fadeOut(animationSpec = tween(120)) + scaleOut(targetScale = 1.02f, animationSpec = tween(120)))
                    },
                    label = "button_text_transition"
                ) { targetText ->
                    Text(
                        text = targetText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CustomFontFamily
                    )
                }
            } else {
                Text(
                    text = text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CustomFontFamily
                )
            }
        }
    }
}

@AdaptivePreviews
@Composable
private fun ButtonCustomPreview() {
    CoreAppTheme(darkTheme = false) {
        Column(
            modifier = Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ButtonCustom(text = "Simpan", onClick = {}, isFullWidth = true)
            ButtonCustom(
                text = "Batal",
                onClick = {},
                isFullWidth = true,
                backgroundColor = Color.Transparent,
                textColor = Primary,
                borderColor = Primary
            )
        }
    }
}
