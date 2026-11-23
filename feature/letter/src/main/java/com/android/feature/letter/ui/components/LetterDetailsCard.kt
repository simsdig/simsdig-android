package com.android.feature.letter.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.letter.R
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.components.preview.rememberDownloadFile
import com.android.feature.letter.util.downloadFile
import com.android.feature.letter.domain.model.LetterAttachment

@Composable
fun LetterDetailsCard(
    reason: String?,
    attachments: List<LetterAttachment>,
    // Names the upload requirement a file answers; the caller knows the type, this card does not.
    attachmentLabel: (LetterAttachment) -> String = { "Lampiran" }
) {
    var showPreview by remember { mutableStateOf(false) }
    var previewUrl by remember { mutableStateOf("") }
    var previewFileName by remember { mutableStateOf("") }
    val download = rememberDownloadFile(enqueue = ::downloadFile)
    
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
                    painter = painterResource(id = R.drawable.ic_folder),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Primary
                )
                Text(
                    text = "Detail Surat",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
            }
            
            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
            
            if (!reason.isNullOrEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Alasan",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily
                    )
                    Text(
                        text = reason,
                        fontSize = 13.sp,
                        color = TextPrimaryLight,
                        fontFamily = CustomFontFamily,
                        lineHeight = 20.sp
                    )
                }
            }

            if (attachments.isNotEmpty()) {
                if (!reason.isNullOrEmpty()) {
                    HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Lampiran Pendukung",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        attachments.forEach { attachment ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = attachmentLabel(attachment),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimaryLight,
                                    fontFamily = CustomFontFamily
                                )
                                AttachmentItem(
                                    fileName = attachment.key,
                                    url = attachment.key,
                                    onPreview = {
                                        previewUrl = attachment.key
                                        previewFileName = attachment.key
                                        showPreview = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    
    if (showPreview) {
        AttachmentPreviewDialog(
            url = previewUrl,
            fileName = previewFileName,
            onDismiss = { showPreview = false },
            onDownload = { downloadUrl ->
                download(downloadUrl, previewFileName.substringAfterLast("/"))
                showPreview = false
            }
        )
    }
}
