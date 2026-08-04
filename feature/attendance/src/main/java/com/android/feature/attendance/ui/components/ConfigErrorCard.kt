package com.android.feature.attendance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error16
import com.android.core.designsystem.theme.Error8
import com.android.core.designsystem.theme.ErrorDark
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.attendance.R

// ============================================================================
// The punch flow could not be loaded.
//
// Everything on this screen — the window, the slot, the requirements, whether
// the button does anything at all — comes from the attendance config. When that
// call fails, the screen used to render its whole flow anyway over an empty
// state: an arc with no window and a button that was dead for a reason it never
// gave, announced once by a toast that was gone three seconds later. Someone
// standing in the right place at the right time was left to conclude the app
// had simply stopped letting them clock in.
//
// So the flow steps aside, the way it does on a holiday, and this says what
// happened and offers the retry — the pull-to-refresh was always there, but
// nothing on screen suggested it.
// ============================================================================

@Composable
fun ConfigErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    isRetrying: Boolean = false
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Error8)
            .border(1.dp, Error16, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                painter = painterResource(R.drawable.ic_error_24),
                contentDescription = null,
                tint = ErrorDark,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Data presensi belum bisa dimuat",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = ErrorDark
                )
                Text(
                    text = message,
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextPrimaryLight,
                    lineHeight = 17.sp
                )
                Text(
                    // Named plainly, because the reader's next question is whether their attendance
                    // is already broken: nothing has been sent, and nothing has been lost either.
                    text = "Jam masuk dan pulang hari ini belum diterima, jadi tombol presensi " +
                        "belum bisa dipakai. Belum ada presensi yang terkirim maupun hilang.",
                    fontFamily = CustomFontFamily,
                    fontSize = 11.5.sp,
                    color = TextSecondaryLight,
                    lineHeight = 16.sp
                )
            }
        }

        ButtonCustom(
            text = if (isRetrying) "Memuat..." else "Coba Lagi",
            onClick = onRetry,
            enabled = !isRetrying,
            isFullWidth = true
        )
    }
}
