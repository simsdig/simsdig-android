package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Info
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.Warning
import com.android.coreapp.ui.theme.WhiteNeutral
import java.util.Calendar

@Composable
fun HomeHeader(
    userName: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Text(
                text = "${greetings()},",
                fontSize = 16.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight
            )
            Text(
                text = userName,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight,
                letterSpacing = (-0.5).sp
            )
        }

//        Spacer(modifier = Modifier.height(24.dp))
//
//        LazyRow(
//            contentPadding = PaddingValues(horizontal = 20.dp),
//            horizontalArrangement = Arrangement.spacedBy(16.dp)
//        ) {
//            item {
//                SummaryCard(
//                    title = "Surat Terkirim",
//                    value = "12",
//                    icon = R.drawable.ic_mail_24,
//                    containerColor = Warning.copy(alpha = 0.12f),
//                    contentColor = Warning
//                )
//            }
//            item {
//                SummaryCard(
//                    title = "Presensi",
//                    value = "98%",
//                    icon = R.drawable.ic_check_circle_24,
//                    containerColor = Success.copy(alpha = 0.12f),
//                    contentColor = Success
//                )
//            }
//            item {
//                SummaryCard(
//                    title = "Tugas Aktif",
//                    value = "5",
//                    icon = R.drawable.ic_task,
//                    containerColor = Info.copy(alpha = 0.12f),
//                    contentColor = Info
//                )
//            }
//        }
    }
}

fun greetings(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 0..11 -> "Selamat Pagi"
        in 12..17 -> "Selamat Siang"
        else -> "Selamat Malam"
    }
}

@Composable
fun SummaryCard(
    title: String,
    value: String,
    icon: Int,
    containerColor: Color,
    contentColor: Color
) {
    Card(
        modifier = Modifier
            .width(160.dp)
            .border(1.dp, Color.LightGray.copy(alpha = 0.2f), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = WhiteNeutral),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(containerColor, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = value,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight
            )
            
            Text(
                text = title,
                fontSize = 13.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
                fontWeight = FontWeight.Medium
            )
        }
    }
}