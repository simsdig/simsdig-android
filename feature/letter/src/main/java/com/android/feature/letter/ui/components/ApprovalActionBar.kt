package com.android.feature.letter.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BorderRadius

enum class ApprovalButtonStyle { PRIMARY, NEUTRAL, ERROR_OUTLINED, ERROR_FILLED }

/** One button of the bar; [id] lets the bar show the progress on the one that was pressed. */
data class ApprovalBarAction(
    val id: Any,
    val label: String,
    val icon: ImageVector,
    val style: ApprovalButtonStyle,
    val onClick: () -> Unit,
)

val ApprovalCheckIcon: ImageVector get() = Icons.Rounded.Check
val ApprovalSendIcon: ImageVector get() = Icons.AutoMirrored.Rounded.Send
val ApprovalUndoIcon: ImageVector get() = Icons.AutoMirrored.Rounded.Undo
val ApprovalCloseIcon: ImageVector get() = Icons.Rounded.Close

/**
 * The decision bar of a draft or a request: one full-width primary button, and under it the
 * secondary answers sharing the width equally. [submittingId] names the pressed action while a
 * submit is in flight; every button is disabled then.
 */
@Composable
fun ApprovalActionBar(
    primary: ApprovalBarAction?,
    secondary: List<ApprovalBarAction>,
    modifier: Modifier = Modifier,
    isSubmitting: Boolean = false,
    submittingId: Any? = null,
) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface, shadowElevation = 12.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                primary?.let {
                    ApprovalButton(
                        action = it,
                        enabled = !isSubmitting,
                        loading = isSubmitting && submittingId == it.id,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (secondary.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        secondary.forEach {
                            ApprovalButton(
                                action = it,
                                enabled = !isSubmitting,
                                loading = isSubmitting && submittingId == it.id,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ApprovalButton(
    action: ApprovalBarAction,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val shape = RoundedCornerShape(BorderRadius.md)
    val error = MaterialTheme.colorScheme.error
    val sized = modifier.height(48.dp)
    val content: @Composable () -> Unit = {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
        } else {
            Icon(action.icon, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Text(
            text = action.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
    when (action.style) {
        ApprovalButtonStyle.PRIMARY -> Button(
            onClick = action.onClick, enabled = enabled, shape = shape, modifier = sized,
        ) { content() }
        ApprovalButtonStyle.ERROR_FILLED -> Button(
            onClick = action.onClick,
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(containerColor = error, contentColor = MaterialTheme.colorScheme.onError),
            modifier = sized,
        ) { content() }
        ApprovalButtonStyle.NEUTRAL -> OutlinedButton(
            onClick = action.onClick,
            enabled = enabled,
            shape = shape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) 1f else 0.4f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            modifier = sized,
        ) { content() }
        ApprovalButtonStyle.ERROR_OUTLINED -> OutlinedButton(
            onClick = action.onClick,
            enabled = enabled,
            shape = shape,
            border = BorderStroke(1.dp, error.copy(alpha = if (enabled) 0.7f else 0.3f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = error),
            modifier = sized,
        ) { content() }
    }
}
