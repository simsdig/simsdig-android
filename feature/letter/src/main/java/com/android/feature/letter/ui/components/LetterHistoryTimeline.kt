package com.android.feature.letter.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.feature.letter.R
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.core.designsystem.components.preview.rememberDownloadFile
import com.android.feature.letter.util.downloadFile
import com.android.feature.letter.domain.model.History
import com.android.feature.letter.domain.model.request.ApprovalStatus
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.requestStageOf
import com.android.feature.letter.ui.detail.appointmentTimeRange
import com.android.feature.letter.ui.detail.formatAppointmentDate
import com.android.feature.letter.ui.detail.historyLabel
import com.android.feature.letter.ui.detail.historyNoteOf
import com.android.feature.letter.ui.disposition.components.chipColors

@Composable
fun LetterHistoryTimeline(
    history: List<History>,
    formatTimestamp: (String?) -> String,
    fulfillment: Fulfillment? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_time_24),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = Primary
                )
                Text(
                    text = "Riwayat Status",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
            }
            
            Column(modifier = Modifier.fillMaxWidth()) {
                history.forEachIndexed { index, item ->
                    TimelineItem(
                        historyItem = item,
                        isFirst = index == 0,
                        isLast = index == history.lastIndex,
                        formatTimestamp = formatTimestamp,
                        fulfillment = fulfillment,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineItem(
    historyItem: History,
    isFirst: Boolean,
    isLast: Boolean,
    formatTimestamp: (String?) -> String,
    fulfillment: Fulfillment?,
) {
    // A history entry names no approval, so the stage is read from its status and appointment alone.
    val stage = remember(historyItem.status, historyItem.appointment, fulfillment) {
        requestStageOf(historyItem.status, ApprovalStatus.NOT_REQUIRED, historyItem.appointment != null, fulfillment)
    }
    val statusColor = chipColors(stage.tone()).second
    val statusIcon = stage.iconRes()
    val statusLabel = historyLabel(historyItem) ?: stage.label
    var showPreview by remember { mutableStateOf(false) }
    var previewUrl by remember { mutableStateOf("") }
    var previewFileName by remember { mutableStateOf("") }
    val download = rememberDownloadFile(enqueue = ::downloadFile)

    val infiniteTransition = rememberInfiniteTransition(label = "breathe")
    val pulseScale by if (isLast) {
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulseScale"
        )
    } else {
        remember { mutableStateOf(1f) }
    }

    val pulseAlpha by if (isLast) {
        infiniteTransition.animateFloat(
            initialValue = 0.6f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulseAlpha"
        )
    } else {
        remember { mutableStateOf(0f) }
    }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (!isFirst) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(DividerLight)
                )
            }

            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .padding(top = 18.dp)
                        .background(DividerLight)
                )
            }

            if (isLast) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                            alpha = pulseAlpha
                        }
                        .background(statusColor.copy(alpha = 0.4f), CircleShape)
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        if (isLast) statusColor else BackgroundBodySolid,
                        CircleShape
                    )
                    .border(
                        width = 1.dp,
                        color = if (isLast) Color.Transparent else DividerLight,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = statusIcon),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = if (isLast) Color.White else statusColor
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusLabel,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLast) statusColor else TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
                
                Text(
                    text = formatTimestamp(historyItem.timestamp),
                    fontSize = 11.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (historyItem.actor != null) {
                    val actor = historyItem.actor
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AsyncImage(
                            model = actor?.image ?: "",
                            contentDescription = null,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(DividerLight),
                            contentScale = ContentScale.Crop
                        )
                        Text(
                            text = actor?.name ?: "Sistem",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimaryLight,
                            fontFamily = CustomFontFamily
                        )
                    }
                }

                val note = historyNoteOf(historyItem)
                if (note != null) {
                    Surface(
                        color = if (isLast) statusColor.withAlpha(0.05f) else BackgroundBodySolid.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(topStart = 0.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 12.dp),
                        border = BorderStroke(1.dp, if (isLast) statusColor.withAlpha(0.1f) else DividerLight.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_description_24),
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (isLast) statusColor else TextSecondaryLight
                                )
                                Text(
                                    text = "Catatan",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLast) statusColor else TextSecondaryLight,
                                    fontFamily = CustomFontFamily
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = note,
                                fontSize = 13.sp,
                                color = TextPrimaryLight.copy(alpha = 0.8f),
                                fontFamily = CustomFontFamily,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
            }

            if (historyItem.items.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    historyItem.items.forEach { revision ->
                        Column {
                            Text(
                                text = revision.item,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimaryLight,
                                fontFamily = CustomFontFamily
                            )
                            Text(
                                text = revision.note,
                                fontSize = 12.sp,
                                color = TextSecondaryLight,
                                fontFamily = CustomFontFamily
                            )
                        }
                    }
                }
            }

            historyItem.appointment?.let { appointment ->
                Text(
                    text = listOfNotNull(
                        formatAppointmentDate(appointment.date),
                        appointmentTimeRange(appointment),
                        appointment.bring.takeIf { it.isNotBlank() }?.let { "Bawa: $it" }
                    ).joinToString(" \u00b7 "),
                    fontSize = 12.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
            }

            val historyAttachments = historyItem.attachments
            if (!historyAttachments.isNullOrEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    historyAttachments.forEach { attachment ->
                        AttachmentItem(
                            fileName = attachment.key.substringAfterLast("/"),
                            url = attachment.key,
                            onPreview = {
                                previewUrl = attachment.key
                                previewFileName = attachment.key
                                showPreview = true
                            }
                        )
                    }
                }
            } else if (!historyItem.attachment.isNullOrEmpty()) {
                AttachmentItem(
                    fileName = historyItem.attachment.toString().substringAfterLast("/"),
                    url = historyItem.attachment!!,
                    onPreview = {
                        previewUrl = historyItem.attachment.toString()
                        previewFileName = getFileNameFromUrl(historyItem.attachment.toString())
                        showPreview = true
                    }
                )
            }
        }
    }
    
    if (showPreview) {
        AttachmentPreviewDialog(
            url = previewUrl,
            fileName = previewFileName,
            onDismiss = { showPreview = false },
            onDownload = { downloadUrl ->
                download(downloadUrl, previewFileName)
                showPreview = false
            }
        )
    }
}

private fun Color.withAlpha(alpha: Float): Color = this.copy(alpha = alpha)

private fun getFileNameFromUrl(url: String): String {
    return url.substringAfterLast('/')
}
