package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.coreapp.R
import com.android.coreapp.ui.components.CoreDropdownMenuItem
import com.android.coreapp.ui.components.ProfileAvatar
import com.android.coreapp.ui.screen.notification.NotificationMenuActions
import com.android.coreapp.ui.screen.notification.NotificationMenuContent
import com.android.coreapp.ui.screen.notification.NotificationUiState
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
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
 * Lonceng pada header Beranda. Tap membuka daftar notifikasi sebagai dropdown yang menempel di
 * ikonnya — bentuk yang sama dengan dropdown akun pada [HomeProfileButton] di sebelahnya, jadi dua
 * tombol header berperilaku serupa.
 *
 * `uiState.unreadCount` datang dari `meta.unreadCount` milik server — bukan dari baris yang termuat,
 * karena yang belum dibaca bisa saja ada di halaman berikutnya. Nol berarti tidak ada lencana sama
 * sekali: titik merah yang selalu menyala membuat lonceng berhenti bermakna.
 *
 * Status buka/tutup disimpan lokal di sini, seperti dropdown profil, supaya lonceng pada header
 * penuh dan pada sticky bar tidak saling membuka satu sama lain.
 */
@Composable
fun HomeNotificationButton(
    uiState: NotificationUiState,
    actions: NotificationMenuActions,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconTint: Color = Color.White,
    containerColor: Color = Color.White.copy(alpha = 0.15f)
) {
    var showMenu by remember { mutableStateOf(false) }
    val unreadCount = uiState.unreadCount

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .clickable {
                // Re-read on every open: the badge may have been painted minutes ago, and a push
                // that landed while the app was backgrounded never reached PushInboxEvent.
                actions.onOpen()
                showMenu = true
            },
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

        if (unreadCount > 0) {
            // Cincin sewarna latar tombol memisahkan lencana dari ikon di belakangnya; angkanya
            // berhenti di 99+ supaya lebar lencana tidak menggeser tata letak header.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-2).dp, y = 4.dp)
                    .clip(CircleShape)
                    .background(iconTint)
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                        .clip(CircleShape)
                        .background(Error)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CustomFontFamily,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = BackgroundPaperLight,
            // Lebih lebar dari dropdown akun: isinya judul + isi pesan + waktu, bukan satu baris
            // menu. Batas tinggi diurus DropdownMenu sendiri, yang menggulung isinya bila kepanjangan.
            modifier = Modifier.width(320.dp)
        ) {
            NotificationMenuContent(
                uiState = uiState,
                actions = actions,
                onDismiss = { showMenu = false }
            )
        }
    }
}
