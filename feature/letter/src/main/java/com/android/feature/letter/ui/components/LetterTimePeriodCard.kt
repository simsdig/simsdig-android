package com.android.feature.letter.ui.components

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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.android.core.designsystem.theme.Primary8
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

@Composable
fun LetterTimePeriodCard(
    startDate: String?,
    endDate: String?,
    formatDate: (String?) -> String,
    startTime: String? = null,
    endTime: String? = null,
    isSingleDate: Boolean = false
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
                    painter = painterResource(id = R.drawable.ic_calendar_24),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Primary
                )
                Text(
                    text = "Periode Waktu",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
            }
            
            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
            
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isSingleDate) {
                    // Single Date Display (e.g. for Exit Permit)
                    TimeItem(
                        label = "Tanggal Izin",
                        value = formatDate(startDate),
                        icon = R.drawable.ic_calendar_24,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Start Date
                        TimeItem(
                            label = "Tanggal Mulai",
                            value = formatDate(startDate),
                            icon = R.drawable.ic_calendar_24,
                            modifier = Modifier.weight(1f)
                        )
                        
                        // End Date
                        TimeItem(
                            label = "Tanggal Akhir",
                            value = formatDate(endDate),
                            icon = R.drawable.ic_calendar_24,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!startTime.isNullOrEmpty() || !endTime.isNullOrEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Start Time
                        TimeItem(
                            label = "Waktu Mulai",
                            value = startTime ?: "-",
                            icon = R.drawable.ic_time_24,
                            modifier = Modifier.weight(1f)
                        )
                        
                        // End Time
                        TimeItem(
                            label = "Waktu Akhir",
                            value = endTime ?: "-",
                            icon = R.drawable.ic_time_24,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeItem(
    label: String,
    value: String,
    icon: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Primary8,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = Primary
                )
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
            }
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily
            )
        }
    }
}
