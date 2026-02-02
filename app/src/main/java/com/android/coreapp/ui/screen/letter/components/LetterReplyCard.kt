package com.android.coreapp.ui.screen.letter.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.android.coreapp.R
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight

@Composable
fun LetterReplyCard(result: String) {
    var showPreview by remember { mutableStateOf(false) }
    var previewUrl by remember { mutableStateOf("") }
    var previewFileName by remember { mutableStateOf("") }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Success.copy(alpha = 0.06f)
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_check_circle_24),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Success
                )
                Text(
                    text = "Surat Balasan",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
            }
            
            Text(
                text = result,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Success,
                fontFamily = CustomFontFamily
            )
            
            AttachmentItem(
                fileName = "Surat_Balasan.pdf",
                fileSize = "182 KB",
                url = "https://example.com/reply.pdf",
                onPreview = {
                    previewUrl = "https://example.com/reply.pdf"
                    previewFileName = "Surat_Balasan.pdf"
                    showPreview = true
                }
            )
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
