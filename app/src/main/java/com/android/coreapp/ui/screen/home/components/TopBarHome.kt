package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.android.coreapp.R
import com.android.coreapp.ui.components.CustomDropdownMenuItem
import com.android.coreapp.ui.components.ProfileAvatar
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.HomeViewModel
import com.android.coreapp.ui.theme.BlackNeutral
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.WhiteNeutral
import org.koin.androidx.compose.koinViewModel
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBarHome(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = koinViewModel(),
    navController: NavController
) {
    var showMenu by remember { mutableStateOf(false) }
    val uiState by viewModel.uiState.collectAsState()

    TopAppBar(
        title = {
            Text(
                text = "${greetings()}!",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CustomFontFamily,
                color = BlackNeutral
            )
        },
        actions = {
            IconButton(
                onClick = {
                    TODO("Buka sheet notifikasi")
                },
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_notification),
                    contentDescription = "Notifikasi",
                    tint = BlackNeutral,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(40.dp)
            ) {
                IconButton(
                    onClick = { showMenu = true },
                ) {
                    if (!uiState.userProfile.isNullOrEmpty()) {
                        AsyncImage(
                            model = uiState.userProfile,
                            contentDescription = "Profile Avatar",
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        ProfileAvatar(
                            name = uiState.userName,
                            photoUrl = null,
                            modifier = Modifier.size(60.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    shape =  RoundedCornerShape(24.dp),
                    containerColor = WhiteNeutral
                ) {
                    CustomDropdownMenuItem(
                        icon = painterResource(id = R.drawable.ic_settings_24),
                        title = "Settings",
                        onClick = {
                            showMenu = false
                            navController.navigate(Screen.Settings.route){
                                launchSingleTop = true
                            }
                        }
                    )
                    CustomDropdownMenuItem(
                        icon = painterResource(id = R.drawable.ic_logout),
                        title = "Logout",
                        onClick = {
                            showMenu = false

                        },
                        isDestructive = true
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent
        ),
        modifier = Modifier.padding(horizontal = 8.dp),
        windowInsets = TopAppBarDefaults.windowInsets,
    )
}

fun greetings(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 0..11 -> "Selamat Pagi"
        in 12..17 -> "Selamat Siang"
        else -> "Selamat Malam"
    }
}

