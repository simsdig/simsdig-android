package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.GradientEnd
import com.android.core.designsystem.theme.GradientStart
import com.android.core.designsystem.theme.Primary500

/**
 * Sticky bar Beranda yang muncul saat konten di-scroll (setelah header gradient tergulung ke
 * atas). Latar gradient biru senada header; nama pengguna di kiri, ikon notifikasi & profil
 * berkumpul di kanan dengan profil di ujung paling kanan. Bar menempel di atas dan menutup
 * area status bar.
 */
@Composable
fun StickyBarHome(
    userName: String,
    userProfile: String?,
    onLogoutClick: () -> Unit,
    unreadCount: Int,
    onNotificationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Sudut bawah membulat + bayangan halus agar terkesan app bar yang disengaja
    val barShape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = barShape, clip = false)
            .background(
                color = Primary500,
                shape = barShape
            )
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                // The bar itself spans the window like any app bar; its contents line up with the
                // bounded header underneath instead of drifting to the two far edges on a tablet.
                .contentWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Nama pengguna di kiri; weight mendorong ikon ke sisi kanan
            Text(
                text = userName.ifEmpty { "Pengguna" },
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = CustomFontFamily,
                color = Color.White,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(12.dp))

            HomeNotificationButton(
                unreadCount = unreadCount,
                onClick = onNotificationClick,
                size = 40.dp
            )

            Spacer(modifier = Modifier.width(10.dp))

            // Profil di ujung paling kanan (tadinya di kiri pada header penuh)
            HomeProfileButton(
                userName = userName,
                userProfile = userProfile,
                onLogoutClick = onLogoutClick,
                size = 40.dp
            )
        }
    }
}

/**
 * The scrolled-state bar at each window width: the blue bar still spans the window, its contents
 * stop at the same measure as the header they replace.
 */
@AdaptivePreviews
@Composable
private fun StickyBarHomePreview() {
    CoreAppTheme {
        StickyBarHome(
            userName = "Fauzan Gifari",
            userProfile = null,
            onLogoutClick = {},
            unreadCount = 3,
            onNotificationClick = {}
        )
    }
}
