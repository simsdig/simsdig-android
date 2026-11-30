package com.android.feature.letter.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.letter.domain.model.request.Appointment
import com.android.feature.letter.ui.components.ButtonCustom
import com.android.feature.letter.ui.outgoing.components.StepProgress

@Composable
private fun CardSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        shadowElevation = 1.dp,
        content = content,
    )
}

@Composable
fun RequestStepperCard(steps: List<RequestStep>, modifier: Modifier = Modifier) {
    if (steps.isEmpty()) return
    CardSurface(modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            StepProgress(steps.map { it.label }, steps.map { it.state })
        }
    }
}

/** The "Dikembalikan" card: what TU wrote, item by item, and the way to fix it. */
@Composable
fun ReturnedCard(
    notice: ReturnedNotice,
    /** Null for anyone but the applicant: only they may resubmit, so the button is not offered. */
    onFix: (() -> Unit)?,
    modifier: Modifier = Modifier,
    title: String = "Dikembalikan",
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.warning.copy(alpha = 0.15f), RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.warningText, modifier = Modifier.size(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.warningText,
                )
                notice.note?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        notice.items.forEach { item ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.item,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(text = item.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        if (onFix != null) {
            ButtonCustom(text = "Perbaiki dan Kirim Ulang", onClick = onFix, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** The "Dijadwalkan" card: when to come and what to bring. */
@Composable
fun AppointmentCard(appointment: Appointment, modifier: Modifier = Modifier) {
    CardSurface(modifier) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Dijadwalkan",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            DetailLine("Tanggal", formatAppointmentDate(appointment.date))
            DetailLine("Jam", appointmentTimeRange(appointment))
            if (appointment.bring.isNotBlank()) DetailLine("Yang perlu dibawa", appointment.bring)
            appointment.deadline?.takeIf { it.isNotBlank() }?.let {
                DetailLine("Datang paling lambat", formatAppointmentDate(it))
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
