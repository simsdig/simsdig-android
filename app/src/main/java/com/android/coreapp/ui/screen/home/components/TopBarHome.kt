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
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

/**
 * Beranda header (Figma): avatar (with account/logout dropdown) + greeting + name
 * on the left, a notification bell with an unread dot on the right. Sits on the
 * sky gradient, which is near-white in light mode and dark in dark mode, so
 * foreground content uses theme-aware text colors (not a fixed white). Tombol avatar
 * & lonceng diambil dari [HomeProfileButton] / [HomeNotificationButton] yang juga
 * dipakai [StickyBarHome].
 */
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
            // The sky behind the header stays full-bleed; the row on top of it does not, or the
            // greeting and the bell end up a window apart on a tablet. A no-op on a phone.
            .contentWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar — tap opens the account/logout dropdown
        HomeProfileButton(
            userName = userName,
            userProfile = userProfile,
            onLogoutClick = onLogoutClick,
            size = 48.dp
        )

        Spacer(modifier = Modifier.width(12.dp))

        // Greeting + name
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

        // Notification bell + unread dot
        HomeNotificationButton(
            unreadCount = unreadCount,
            onClick = onNotificationClick,
            iconTint = TextPrimaryLight,
            containerColor = BackgroundPaperLight,
            size = 44.dp
        )
    }
}

/**
 * The header at each window width. The row is bounded, so on a tablet the bell stays beside the
 * greeting instead of being pushed to the far edge of the window.
 */
@AdaptivePreviews
@Composable
private fun TopBarHomePreview() {
    CoreAppTheme {
        TopBarHome(
            userName = "Fauzan Gifari",
            userProfile = null,
            onLogoutClick = {},
            unreadCount = 3,
            onNotificationClick = {}
        )
    }
}
