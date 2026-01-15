package com.android.coreapp.ui.screen.letter.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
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

enum class LetterType {
    PERMISSION, SICK_LEAVE, DISPENSATION, ASSIGNMENT, OTHER
}

data class LetterItemData(
    val id: String,
    val title: String,
    val description: String,
    val createdAt: Long, // timestamp for sorting
    val formattedDate: String,
    val status: LetterStatus,
    val letterType: LetterType,
    val reviewerName: String?
)

@Composable
fun LetterCard(
    letter: LetterItemData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (statusColor, _, statusText) = getStatusInfo(letter.status)
    val letterTypeText = getLetterTypeText(letter.letterType)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        color = BackgroundPaperLight,
        shadowElevation = 1.dp,
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            // Header: Title and Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = letter.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                // Status Badge
                Box(
                    modifier = Modifier
                        .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = statusText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        fontFamily = CustomFontFamily
                    )
                }
            }

//            Spacer(modifier = Modifier.height(6.dp))
//
//            // Description
//            Text(
//                text = letter.description,
//                fontSize = 13.sp,
//                fontWeight = FontWeight.Normal,
//                fontFamily = CustomFontFamily,
//                color = TextPrimaryLight.copy(alpha = 0.8f),
//                maxLines = 3,
//                overflow = TextOverflow.Ellipsis,
//                lineHeight = 18.sp
//            )

            Spacer(modifier = Modifier.height(10.dp))

            // Dense Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Type Badge
                Box(
                    modifier = Modifier
                        .background(Info.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = letterTypeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = Info,
                        fontFamily = CustomFontFamily
                    )
                }

                // Divider
                Box(
                    modifier = Modifier
                        .size(1.dp, 12.dp)
                        .background(TextSecondaryLight.copy(alpha = 0.3f))
                )

                // Date
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_calendar_24),
                        contentDescription = null,
                        tint = TextSecondaryLight,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = letter.formattedDate,
                        fontSize = 11.sp,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily
                    )
                }

                // Reviewer
                if (!letter.reviewerName.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .size(1.dp, 12.dp)
                            .background(TextSecondaryLight.copy(alpha = 0.3f))
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_person_24),
                            contentDescription = null,
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = letter.reviewerName,
                            fontSize = 11.sp,
                            color = TextSecondaryLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun getStatusInfo(status: LetterStatus): Triple<Color, Int, String> {
    return when (status) {
        LetterStatus.PENDING -> Triple(TextSecondaryLight, R.drawable.ic_pending_24, "Menunggu")
        LetterStatus.PROCESS -> Triple(Warning, R.drawable.ic_process_24, "Diproses")
        LetterStatus.APPROVED -> Triple(Success, R.drawable.ic_check_circle_24, "Disetujui")
        LetterStatus.REJECTED -> Triple(Error, R.drawable.ic_cancel_24, "Ditolak")
        LetterStatus.REVISION -> Triple(Info, R.drawable.ic_revision_24, "Revisi")
    }
}

private fun getLetterTypeText(type: LetterType): String {
    return when (type) {
        LetterType.PERMISSION -> "Izin"
        LetterType.SICK_LEAVE -> "Sakit"
        LetterType.DISPENSATION -> "Dispensasi"
        LetterType.ASSIGNMENT -> "Tugas"
        LetterType.OTHER -> "Lainnya"
    }
}

@Preview(showBackground = true)
@Composable
fun LetterCardPreview() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LetterCard(
            letter = LetterItemData(
                id = "1",
                title = "Surat Izin Tidak Masuk Sekolah",
                description = "Permohonan izin tidak masuk sekolah karena ada keperluan keluarga yang mendesak",
                createdAt = System.currentTimeMillis(),
                formattedDate = "15 Jan 2026",
                status = LetterStatus.APPROVED,
                letterType = LetterType.PERMISSION,
                reviewerName = "Pak Ahmad"
            ),
            onClick = {}
        )

        LetterCard(
            letter = LetterItemData(
                id = "2",
                title = "Surat Keterangan Sakit",
                description = "Permohonan izin sakit selama 3 hari",
                createdAt = System.currentTimeMillis() - 86400000,
                formattedDate = "14 Jan 2026",
                status = LetterStatus.PROCESS,
                letterType = LetterType.SICK_LEAVE,
                reviewerName = "Bu Siti"
            ),
            onClick = {}
        )

        LetterCard(
            letter = LetterItemData(
                id = "3",
                title = "Surat Dispensasi Lomba",
                description = "Permohonan dispensasi untuk mengikuti lomba olimpiade tingkat provinsi",
                createdAt = System.currentTimeMillis() - 172800000,
                formattedDate = "13 Jan 2026",
                status = LetterStatus.PENDING,
                letterType = LetterType.DISPENSATION,
                reviewerName = null
            ),
            onClick = {}
        )
    }
}

