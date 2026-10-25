package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

@Composable
fun TopBarHome(
    userName: String,
    userProfile: String?,
    onLogoutClick: () -> Unit,
    unreadCount: Int,
    onNotificationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeProfileButton(
            userName = userName,
            userProfile = userProfile,
            onLogoutClick = onLogoutClick,
            size = 48.dp
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${greetings()},",
                fontSize = 13.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight
            )
            Text(
                text = userName.ifEmpty { "Pengguna" },
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        HomeNotificationButton(
            unreadCount = unreadCount,
            onClick = onNotificationClick,
            iconTint = TextPrimaryLight,
            containerColor = BackgroundPaperLight,
            size = 44.dp
        )
    }
}
