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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.android.coreapp.ui.components.ProfileAvatar
import com.android.coreapp.ui.screen.notification.NotificationCountBadge
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight

/**
 * Avatar bulat pada header Beranda. Tap membuka dropdown "Akun Saya" + keluar aplikasi.
 * Dipakai ulang oleh header penuh [TopBarHome] dan [StickyBarHome] agar logika avatar &
 * dropdown tidak terduplikasi. Foreground dirancang untuk latar gradient (putih).
 */
@Composable
fun HomeProfileButton(
    userName: String,
    userProfile: String?,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    var showMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.2f))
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
            ProfileAvatar(
                name = userName,
                photoUrl = null,
                modifier = Modifier.fillMaxSize()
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
 * Lonceng pada header Beranda. Sekarang hanya sebuah tombol: tap membuka layar Notifikasi
 * (`Screen.NotificationList`) di atas bottom bar, bukan lagi dropdown yang menempel di ikonnya.
 * Daftar notifikasi butuh gulir, tarik-untuk-muat-ulang, dan dialog konfirmasi — tiga hal yang
 * tidak bisa hidup di dalam popup (AND-137).
 *
 * [unreadCount] datang dari `meta.unreadCount` milik server — bukan dari baris yang termuat, karena
 * yang belum dibaca bisa saja ada di halaman berikutnya. Nol berarti tidak ada lencana sama sekali:
 * titik merah yang selalu menyala membuat lonceng berhenti bermakna.
 */
@Composable
fun HomeNotificationButton(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconTint: Color = Color.White,
    containerColor: Color = Color.White.copy(alpha = 0.15f)
) {
    // Lencana diletakkan di luar kotak yang di-clip bundar: di dalamnya, cincinnya ikut terpotong
    // tepi tombol di sudut kanan atas. Tombolnya sendiri tetap bundar, termasuk ripple-nya.
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(containerColor)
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
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }

        if (unreadCount > 0) {
            // Cincin sewarna ikon memisahkan lencana dari lonceng di belakangnya. Bentuk dan
            // angkanya diurus NotificationCountBadge; cincin ini milik lonceng, bukan lencana.
            // Cincin 1,5dp: satu digit jadi ±17dp termasuk cincin, di samping ikon 22dp (SG-60).
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-2).dp, y = 4.dp)
                    .clip(CircleShape)
                    .background(iconTint)
                    .padding(1.5.dp),
                contentAlignment = Alignment.Center
            ) {
                NotificationCountBadge(count = unreadCount)
            }
        }
    }
}

// ============================================================================
// Previews for the bell, in the two shapes the header uses it: the 44dp paper button of the full
// header and the 40dp translucent one of the sticky bar. What to look at is the badge against the
// icon — a small marker on the corner, its ring clear of the bell's stroke — at the default font
// scale and with the system font enlarged.
// ============================================================================

@Composable
private fun BellRow() {
    Row(
        modifier = Modifier
            .background(Primary)
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (count in listOf(0, 1, 12, 128)) {
            HomeNotificationButton(
                unreadCount = count,
                onClick = {},
                iconTint = TextPrimaryLight,
                containerColor = BackgroundPaperLight,
            )
        }
        for (count in listOf(1, 128)) {
            HomeNotificationButton(unreadCount = count, onClick = {}, size = 40.dp)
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
