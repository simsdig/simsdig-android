package com.android.coreapp.ui.screen.letter.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Info
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Secondary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.Warning
import com.android.domain.model.letter.History

@Composable
fun LetterHistoryTimeline(
    history: List<History>,
    mapStatus: (String?) -> LetterStatus,
    formatTimestamp: (String?) -> String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_pending_24),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Primary
                )
                Text(
                    text = "Riwayat Status Surat",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
            }
            
            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
            
            history.forEachIndexed { index, item ->
                TimelineItem(
                    historyItem = item,
                    isFirst = index == 0,
                    isLast = index == history.lastIndex,
                    mapStatus = mapStatus,
                    formatTimestamp = formatTimestamp
                )
            }
        }
    }
}

@Composable
private fun TimelineItem(
    historyItem: History,
    isFirst: Boolean,
    isLast: Boolean,
    mapStatus: (String?) -> LetterStatus,
    formatTimestamp: (String?) -> String
) {
    val status = remember(historyItem.status) { mapStatus(historyItem.status) }
    val (statusColor, statusIcon, _) = getStatusAttributes(status)
    var showPreview by remember { mutableStateOf(false) }
    var previewUrl by remember { mutableStateOf("") }
    var previewFileName by remember { mutableStateOf("") }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .width(32.dp)
                .height(IntrinsicSize.Min),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isFirst) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(12.dp)
                        .background(DividerLight)
                )
            }

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(statusColor.copy(alpha = 0.12f), CircleShape)
                    .border(2.dp, statusColor.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = statusIcon),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = statusColor
                )
            }

            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .padding(top = 4.dp)
                        .background(DividerLight)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = historyItem.status ?: "Status Update",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimaryLight,
                        fontFamily = CustomFontFamily
                    )
                    if (historyItem.actor != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "oleh ${historyItem.actor!!.name}",
                            fontSize = 11.sp,
                            color = TextSecondaryLight,
                            fontFamily = CustomFontFamily
                        )
                    }
                }
                
                Text(
                    text = formatTimestamp(historyItem.timestamp),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
            }
            
            // Note
            if (!historyItem.note.isNullOrEmpty()) {
                Surface(
                    color = BackgroundDefaultLight.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = historyItem.note!!,
                        fontSize = 12.sp,
                        color = TextPrimaryLight.copy(alpha = 0.9f),
                        fontFamily = CustomFontFamily,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            
            // Attachment
            if (!historyItem.attachment.isNullOrEmpty()) {
                AttachmentItem(
                    fileName = "Lampiran.pdf",
                    fileSize = "128 KB",
                    url = historyItem.attachment!!,
                    onPreview = {
                        previewUrl = historyItem.attachment.toString()
                        previewFileName = "Lampiran.pdf"
                        showPreview = true
                    }
                )
            }
        }
    }
    
    // Preview Dialog
    if (showPreview) {
        AttachmentPreviewDialog(
            url = previewUrl,
            fileName = previewFileName,
            onDismiss = { showPreview = false },
            onDownload = {
                // TODO: Implement download
                showPreview = false
            }
        )
    }
}

private fun getStatusAttributes(status: LetterStatus): Triple<Color, Int, String> {
    return when (status) {
        LetterStatus.PENDING -> Triple(Secondary, R.drawable.ic_pending_24, "Menunggu")
        LetterStatus.PROCESS -> Triple(Warning, R.drawable.ic_process_24, "Diproses")
        LetterStatus.APPROVED -> Triple(Success, R.drawable.ic_check_circle_24, "Disetujui")
        LetterStatus.REJECTED -> Triple(Error, R.drawable.ic_cancel_24, "Ditolak")
        LetterStatus.REVISION -> Triple(Info, R.drawable.ic_revision_24, "Revisi")
    }
}
