package com.android.feature.attendance.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.LocationFetchState
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning

@Composable
fun LocationStatusBar(
    locationState: LocationFetchState,
    latitude: Double?,
    longitude: Double?,
    accuracy: Float?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = when (locationState) {
                LocationFetchState.Success -> Success.copy(alpha = 0.1f)
                LocationFetchState.Error -> Error.copy(alpha = 0.1f)
                LocationFetchState.Fetching -> Warning.copy(alpha = 0.1f)
                LocationFetchState.Idle -> BackgroundPaperLight
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (locationState) {
                LocationFetchState.Idle -> {
                    Text(
                        text = "Menunggu lokasi...",
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
                        color = TextSecondaryLight
                    )
                }
                LocationFetchState.Fetching -> {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(16.dp)
                            .padding(end = 0.dp),
                        strokeWidth = 2.dp,
                        color = Warning
                    )
                    Text(
                        text = "  Mengambil lokasi...",
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
                        color = TextPrimaryLight
                    )
                }
                LocationFetchState.Success -> {
                    val latStr = String.format("%.6f", latitude ?: 0.0)
                    val lngStr = String.format("%.6f", longitude ?: 0.0)
                    val accStr = accuracy?.toInt()?.toString() ?: "-"
                    Text(
                        text = "$latStr, $lngStr",
                        fontFamily = CustomFontFamily,
                        fontSize = 13.sp,
                        color = TextPrimaryLight,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_check_circle_24),
                        contentDescription = null,
                        tint = Success,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${accStr}m",
                        fontFamily = CustomFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Success
                    )
                }
                LocationFetchState.Error -> {
                    Icon(
                        painter = painterResource(R.drawable.ic_error_24),
                        contentDescription = null,
                        tint = Error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Gagal mengambil lokasi. Tap untuk coba lagi.",
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
                        color = Error
                    )
                }
            }
        }
    }
}
