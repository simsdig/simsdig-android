package com.android.coreapp.ui.screen.letter.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Info
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.Warning

enum class LetterStatus {
    PROCESS, PENDING, APPROVED, REJECTED, REVISION
}

data class LetterItemData(
    val id: String,
    val title: String,
    val description: String,
    val date: String,
    val status: LetterStatus
)

@Composable
fun LetterCard(
    letter: LetterItemData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BackgroundPaperLight)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val (statusColor, statusIcon) = when (letter.status) {
            LetterStatus.PENDING -> Pair(TextSecondaryLight, R.drawable.ic_pending_24)
            LetterStatus.PROCESS -> Pair(Warning, R.drawable.ic_process_24)
            LetterStatus.APPROVED -> Pair(Success, R.drawable.ic_check_circle_24)
            LetterStatus.REJECTED -> Pair(Error, R.drawable.ic_cancel_24)
            LetterStatus.REVISION -> Pair(Info, R.drawable.ic_revision_24)
        }

        Icon(
            painter = painterResource(id = statusIcon),
            contentDescription = letter.status.name,
            tint = statusColor,
            modifier = Modifier.size(40.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        // Content
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = letter.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = letter.description,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Status badge
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusColor.copy(alpha = 0.1f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (letter.status) {
                            LetterStatus.PENDING -> "Menunggu"
                            LetterStatus.PROCESS -> "Proses"
                            LetterStatus.REVISION -> "Revisi"
                            LetterStatus.APPROVED -> "Disetujui"
                            LetterStatus.REJECTED -> "Ditolak"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = CustomFontFamily,
                        color = statusColor
                    )
                }

                // Date
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_calendar_24),
                        contentDescription = "Tanggal",
                        tint = TextSecondaryLight,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = letter.date,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        fontFamily = CustomFontFamily,
                        color = TextSecondaryLight
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Arrow icon
        Icon(
            painter = painterResource(id = R.drawable.ic_arrow_forward_24),
            contentDescription = "Lihat detail",
            tint = TextSecondaryLight,
            modifier = Modifier.size(20.dp)
        )
    }
}

