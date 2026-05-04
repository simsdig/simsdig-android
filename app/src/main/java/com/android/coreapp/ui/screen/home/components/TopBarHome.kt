package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.coreapp.R
import com.android.coreapp.ui.components.CoreDropdownMenuItem
import com.android.coreapp.ui.components.ProfileAvatar
import com.android.coreapp.ui.theme.AvatarDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.WhiteNeutral

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBarHome(
    userName: String,
    userProfile: String?,
    appShortName: String = "SIMSDIG",
    schoolLogoUrl: String? = null,
    onLogoutClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onNotificationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!schoolLogoUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = schoolLogoUrl,
                            contentDescription = "Logo Sekolah",
                            modifier = Modifier.size(24.dp),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.simsdig_logo),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = appShortName,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = Color.White,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1
                )
            }
        },
        actions = {
            IconButton(
                onClick = onNotificationClick,
                modifier = Modifier.padding(end = 4.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_notification),
                    contentDescription = "Notifikasi",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                modifier = Modifier
                    .padding(end = 16.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(AvatarDefaultLight)
                    .clickable { showMenu = true },
                contentAlignment = Alignment.Center
            ) {
                if (!userProfile.isNullOrEmpty()) {
                    AsyncImage(
                        model = userProfile,
                        contentDescription = "Profile Avatar",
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
                    containerColor = WhiteNeutral,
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
                            .fillMaxSize()
                            .height(1.dp)
                            .background(Color.LightGray.copy(alpha = 0.3f))
                    )

                    CoreDropdownMenuItem(
                        icon = painterResource(id = R.drawable.ic_settings_24),
                        title = "Pengaturan",
                        onClick = {
                            showMenu = false
                        }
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
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = BackgroundPaperLight
        ),
        windowInsets = WindowInsets(0),
        modifier = modifier
    )
}