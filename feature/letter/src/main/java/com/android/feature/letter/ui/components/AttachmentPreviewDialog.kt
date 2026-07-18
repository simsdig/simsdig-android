package com.android.feature.letter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.android.feature.letter.R
import com.android.feature.letter.ui.components.PdfViewer
import com.android.core.common.Constant
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

@Composable
fun AttachmentPreviewDialog(
    url: String,
    fileName: String,
    onDismiss: () -> Unit,
    onDownload: () -> Unit
) {
    val fullUrl = Constant.getAssetUrl(url)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .wrapContentHeight(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pratinjau Lampiran",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryLight,
                            fontFamily = CustomFontFamily
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = getFileNameFromUrl(fileName),
                            fontSize = 12.sp,
                            color = TextSecondaryLight,
                            fontFamily = CustomFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close_24),
                            contentDescription = "Close",
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                
                HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp)
                        .background(BackgroundBodySolid),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        fullUrl.endsWith(".pdf", ignoreCase = true) -> {
                            PdfViewer(
                                url = fullUrl,
                                modifier = Modifier.fillMaxWidth().height(400.dp)
                            )
                        }
                        fullUrl.endsWith(".jpg", ignoreCase = true) ||
                        fullUrl.endsWith(".jpeg", ignoreCase = true) ||
                        fullUrl.endsWith(".png", ignoreCase = true) -> {
                            AsyncImage(
                                model = fullUrl,
                                contentDescription = fileName,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Fit
                            )
                        }
                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_folder),
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = Secondary
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "File Lampiran",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimaryLight,
                                    fontFamily = CustomFontFamily
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Preview tidak tersedia untuk tipe file ini",
                                    fontSize = 12.sp,
                                    color = TextSecondaryLight,
                                    fontFamily = CustomFontFamily,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                
                HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TextPrimaryLight
                        )
                    ) {
                        Text(
                            text = "Tutup",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    
                    Button(
                        onClick = onDownload,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Primary
                        )
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_download),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Download",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun getFileNameFromUrl(url: String): String {
    return url.substringAfterLast('/')
}
