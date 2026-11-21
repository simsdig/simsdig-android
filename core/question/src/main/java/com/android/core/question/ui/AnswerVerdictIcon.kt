package com.android.core.question.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Success500
import com.android.core.designsystem.theme.Warning700
import com.android.core.question.model.AnswerVerdict

/** The mark beside a graded answer: a check, a partial mark for partial credit, or a cross, as web shows them. */
@Composable
fun AnswerVerdictIcon(verdict: AnswerVerdict, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Icon(
        imageVector = when (verdict) {
            AnswerVerdict.CORRECT -> Icons.Filled.CheckCircle
            AnswerVerdict.PARTIAL -> Icons.Filled.RemoveCircle
            AnswerVerdict.WRONG -> Icons.Filled.Cancel
        },
        contentDescription = verdict.label,
        tint = verdict.color,
        modifier = modifier.size(size),
    )
}

val AnswerVerdict.color: Color
    @Composable @ReadOnlyComposable
    get() = when (this) {
        AnswerVerdict.CORRECT -> Success500
        AnswerVerdict.PARTIAL -> Warning700
        AnswerVerdict.WRONG -> Error
    }
