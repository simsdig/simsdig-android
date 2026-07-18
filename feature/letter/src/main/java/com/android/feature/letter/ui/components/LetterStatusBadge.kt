package com.android.feature.letter.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.letter.R
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning

@Composable
fun LetterStatusBadge(status: LetterStatus) {
    val (color, icon, label) = getStatusAttributes(status)
    
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, color.copy(alpha = 0.15f), RoundedCornerShape(8.dp)),
        color = color.copy(alpha = 0.08f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = color
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = color,
                fontFamily = CustomFontFamily
            )
        }
    }
}

@Composable
private fun getStatusAttributes(status: LetterStatus): Triple<Color, Int, String> {
    return when (status) {
        LetterStatus.PENDING -> Triple(Secondary, R.drawable.ic_pending_24, "Menunggu")
        LetterStatus.PROCESS -> Triple(Warning, R.drawable.ic_process_24, "Diproses")
        LetterStatus.APPROVED -> Triple(Success, R.drawable.ic_check_circle_24, "Disetujui")
        LetterStatus.REJECTED -> Triple(Error, R.drawable.ic_cancel_24, "Ditolak")
        LetterStatus.REVISION -> Triple(Info, R.drawable.ic_revision_24, "Revisi")
        LetterStatus.CANCELLED -> Triple(TextSecondaryLight, R.drawable.ic_cancel_24, "Dibatalkan")
    }
}
