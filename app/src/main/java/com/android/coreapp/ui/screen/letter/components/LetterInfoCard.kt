package com.android.coreapp.ui.screen.letter.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Secondary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight

@Composable
fun LetterInfoCard(
    subject: String,
    letterNumber: String,
    letterType: LetterType,
    status: LetterStatus,
    approvalDate: String?,
    letterResult: String?,
    formatDate: (String?) -> String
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
            LetterStatusBadge(status = status)
            
            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
            
            // Subject
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Subjek",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
                Text(
                    text = subject,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily,
                    lineHeight = 24.sp
                )
            }
            
            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
            
            // Letter Number & Type
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Letter Number
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_folder),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = Secondary
                        )
                        Text(
                            text = "Nomor Surat",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondaryLight,
                            fontFamily = CustomFontFamily
                        )
                    }
                    Text(
                        text = letterNumber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimaryLight,
                        fontFamily = CustomFontFamily,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_folder),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = Primary
                        )
                        Text(
                            text = "Jenis Surat",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondaryLight,
                            fontFamily = CustomFontFamily
                        )
                    }
                    Text(
                        text = getLetterTypeLabel(letterType),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Primary,
                        fontFamily = CustomFontFamily,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!approvalDate.isNullOrEmpty()) {
                HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_calendar_24),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Success
                    )
                    Text(
                        text = "Disetujui pada",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = formatDate(approvalDate),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimaryLight,
                        fontFamily = CustomFontFamily
                    )
                }
            }

            if (!letterResult.isNullOrEmpty()) {
                LetterReplyCard(result = letterResult)
            }
        }
    }
}

private fun getLetterTypeLabel(type: LetterType): String {
    return when (type) {
        LetterType.DUTY_ASSIGNMENT -> "Surat Tugas"
        LetterType.EXIT_PERMIT -> "Izin Keluar"
        LetterType.DISPENSATION -> "Dispensasi"
        LetterType.ACTIVE_STUDENT -> "Aktif Siswa"
        LetterType.RECOMMENDATION -> "Rekomendasi"
        LetterType.CUSTOM -> "Kustomisasi"
    }
}
