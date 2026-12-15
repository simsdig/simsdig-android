package com.android.feature.letter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.LocalAppColors

enum class StepState { DONE, CURRENT, UPCOMING, RETURNED, REJECTED }

/** A row of numbered dots joined by a line; [labels] and [states] line up by index, and no states draws nothing. */
@Composable
fun StepProgress(labels: List<String>, states: List<StepState>, modifier: Modifier = Modifier) {
    if (states.isEmpty()) return
    val colors = LocalAppColors.current
    val primary = MaterialTheme.colorScheme.primary
    val idle = MaterialTheme.colorScheme.outlineVariant

    @Composable
    fun fill(state: StepState): Color = when (state) {
        StepState.DONE -> colors.success
        StepState.CURRENT -> primary
        StepState.RETURNED -> colors.warning
        StepState.REJECTED -> MaterialTheme.colorScheme.error
        StepState.UPCOMING -> idle
    }

    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        states.forEachIndexed { index, state ->
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(2.dp)
                            .background(when {
                                index == 0 -> Color.Transparent
                                states[index - 1] == StepState.DONE -> colors.success
                                else -> idle
                            }),
                    )
                    StepDot(state, index + 1, fill(state))
                    Box(
                        Modifier
                            .weight(1f)
                            .height(2.dp)
                            .background(if (index == states.lastIndex) Color.Transparent else if (state == StepState.DONE) colors.success else idle),
                    )
                }
                Text(
                    text = labels[index],
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (state == StepState.UPCOMING || state == StepState.DONE) FontWeight.Normal else FontWeight.SemiBold,
                    color = when (state) {
                        StepState.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
                        StepState.RETURNED -> colors.warningText
                        StepState.REJECTED -> colors.errorText
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun StepDot(state: StepState, number: Int, fill: Color) {
    Box(
        modifier = Modifier.size(24.dp).background(fill, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (state == StepState.UPCOMING) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
        when (state) {
            StepState.DONE -> Icon(Icons.Rounded.Check, null, tint = tint, modifier = Modifier.size(14.dp))
            StepState.RETURNED -> Icon(Icons.Rounded.Replay, null, tint = tint, modifier = Modifier.size(14.dp))
            StepState.REJECTED -> Icon(Icons.Rounded.Close, null, tint = tint, modifier = Modifier.size(14.dp))
            else -> Text(number.toString(), style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
        }
    }
}
