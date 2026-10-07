package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.coreapp.R
import com.android.coreapp.ui.components.CoreDropdownMenuItem
import com.android.coreapp.ui.screen.notification.NotificationCountBadge
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Primary16
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight

/** Figma "Avatar" and "Icon button" on the Beranda header: both 40dp. */
internal val HeaderButtonSize = 40.dp

/** Figma "Badge" with a count: a 16dp pill. */
private val BadgeSize = 16.dp

/**
 * The avatar on the Beranda header (Figma "Avatar", Light · Circle): the photo when there is one,
 * otherwise the initials in brand on a 16 % brand tint. Tap opens the "Akun Saya" dropdown with the
 * sign-out. It stays on the left whether the header is expanded or collapsed.
 */
@Composable
fun HomeProfileButton(
    userName: String,
    userProfile: String?,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = HeaderButtonSize
) {
    var showMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Primary16)
            .clickable { showMenu = true },
        contentAlignment = Alignment.Center
    ) {
        if (!userProfile.isNullOrEmpty()) {
            AsyncImage(
                model = userProfile,
                contentDescription = "Profil",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = initialsOf(userName),
                style = MaterialTheme.typography.labelLarge,
                color = Primary,
                maxLines = 1
            )
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = BackgroundPaperLight,
            modifier = Modifier.width(200.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "Akun Saya",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary,
                    fontFamily = CustomFontFamily
                )
                Text(
                    text = userName,
                    fontSize = 14.sp,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(DividerLight)
            )
            CoreDropdownMenuItem(
                icon = painterResource(id = R.drawable.ic_logout),
                title = "Keluar Aplikasi",
                onClick = {
                    showMenu = false
                    onLogoutClick()
                },
                isDestructive = true
            )
        }
    }
}

/**
 * Up to two initials for the avatar: the first letter of the first two words ("Developer Account"
 * reads "DA"), or "?" when there is no name yet.
 */
internal fun initialsOf(name: String): String =
    name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

/**
 * Lonceng pada header Beranda (Figma "Btn / Notifikasi"): tombol ikon standar 40dp, lonceng
 * Phosphor 24dp berwarna text/primary tanpa wadah, sehingga terbaca sama baiknya di atas bg/body
 * maupun surface. Tap membuka layar Notifikasi (`Screen.NotificationList`) di atas bottom bar
 * (AND-137).
 *
 * [unreadCount] datang dari `meta.unreadCount` milik server — bukan dari baris yang termuat, karena
 * yang belum dibaca bisa saja ada di halaman berikutnya. Nol berarti tidak ada lencana sama sekali:
 * titik merah yang selalu menyala membuat lonceng berhenti bermakna.
 */
@Composable
fun HomeNotificationButton(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // The badge sits outside the clipped circle, so the circle's edge cannot cut it off.
    Box(modifier = modifier.size(HeaderButtonSize)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_notification),
                contentDescription = if (unreadCount > 0) {
                    "Notifikasi, $unreadCount belum dibaca"
                } else {
                    "Notifikasi"
                },
                tint = TextPrimaryLight,
                modifier = Modifier.size(24.dp)
            )
        }

        // Figma "Badge": 16dp, error red, white Label/Small, 2dp in from the top-right corner.
        // NotificationCountBadge keeps a single digit round at any font scale (SG-60).
        NotificationCountBadge(
            count = unreadCount,
            minSize = BadgeSize,
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-2).dp, y = 2.dp)
        )
    }
}

// ============================================================================
// Previews for the bell and the avatar: the badge must read as a small marker on the bell's
// corner, at the default font scale and with the system font enlarged.
// ============================================================================

@Composable
private fun BellRow() {
    Row(
        modifier = Modifier
            .background(BackgroundBodySolid)
            .padding(Spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeProfileButton(userName = "Developer Account", userProfile = null, onLogoutClick = {})
        for (count in listOf(0, 1, 12, 128)) {
            HomeNotificationButton(unreadCount = count, onClick = {})
        }
    }
}

@Preview(name = "Lonceng notifikasi", showBackground = true)
@Composable
private fun HomeNotificationButtonPreview() {
    CoreAppTheme {
        BellRow()
    }
}

@Preview(name = "Lonceng notifikasi — font terbesar", showBackground = true, fontScale = 2f)
@Composable
private fun HomeNotificationButtonLargeFontPreview() {
    CoreAppTheme {
        BellRow()
    }
}
