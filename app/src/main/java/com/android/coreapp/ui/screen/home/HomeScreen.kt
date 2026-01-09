package com.android.coreapp.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.android.coreapp.ui.components.CustomToast
import com.android.coreapp.ui.components.ProfileAvatar
import com.android.coreapp.ui.components.ToastType
import com.android.coreapp.ui.components.TopBar
import com.android.coreapp.ui.components.clearSessionCookies
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.NeutralBackground
import com.android.coreapp.ui.theme.NeutralTextPrimary
import com.android.coreapp.ui.theme.PrimaryBlue
import com.android.coreapp.ui.theme.PrimaryBlueGradientEnd
import com.android.coreapp.ui.theme.PrimaryBlueGradientStart
import com.android.coreapp.ui.theme.SecondaryGreen
import com.android.coreapp.ui.theme.SecondaryIndigo
import com.android.coreapp.ui.theme.SecondaryOrange
import com.android.coreapp.ui.theme.SecondaryPink
import com.android.coreapp.ui.theme.SecondaryPurple
import com.android.domain.common.Constant
import org.koin.androidx.compose.koinViewModel

data class MenuItem(
    val icon: ImageVector,
    val title: String,
    val backgroundColor: Color,
    val route: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    var showToast by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.checkSession()
    }
    
    LaunchedEffect(uiState.shouldNavigateToLogin) {
        if (uiState.shouldNavigateToLogin) {
            clearSessionCookies(Constant.BASE_URL)
            viewModel.onNavigatedToLogin()
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    LaunchedEffect(showToast) {
        if (showToast) {
            kotlinx.coroutines.delay(3000)
            showToast = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NeutralBackground)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(PrimaryBlueGradientStart, PrimaryBlueGradientEnd)
                    ),
                    shape = RoundedCornerShape(bottomStart = 48.dp, bottomEnd = 48.dp)
                )
        )

        Scaffold(
            topBar = {
                TopBar(
                    userName = uiState.userName ?: "User",
                    onProfileClick = {},
                    onNotificationClick = {},
                    onLogoutClick = {
                        clearSessionCookies(Constant.BASE_URL)
                        viewModel.logout()
                    }
                )
            },
            containerColor = Color.Transparent
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues = paddingValues)
                    .verticalScroll(scrollState)
            ) {
                WelcomeCard(
                    userName = uiState.userName ?: "User",
                    userEmail = uiState.userEmail,
                    userPhotoUrl = uiState.userProfile
                )

                Spacer(modifier = Modifier.height(24.dp))

                MenuGridSection(
                    modifier = Modifier,
                    onMenuClick = { menuItem ->
                        navController.navigate(menuItem.route)
                    },
                    onFeatureComingSoon = {
                        showToast = true
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            CustomToast(
                message = "Fitur Segera Hadir",
                type = ToastType.INFO,
                visible = showToast,
                padding = PaddingValues(horizontal = 16.dp, vertical = 48.dp)
            )
        }
    }
}

@Composable
fun WelcomeCard(
    userName: String,
    userEmail: String?,
    userPhotoUrl: String?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(20.dp),
                spotColor = PrimaryBlue.copy(alpha = 0.15f)
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            if (!userPhotoUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = userPhotoUrl,
                    contentDescription = "Profile Avatar",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                ProfileAvatar(
                    name = userName,
                    photoUrl = null,
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = userName,
                    fontFamily = CustomFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NeutralTextPrimary
                )
                if (!userEmail.isNullOrEmpty()) {
                    Text(
                        text = userEmail,
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        color = NeutralTextPrimary.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MenuGridSection(
    modifier: Modifier = Modifier,
    onMenuClick: (MenuItem) -> Unit,
    onFeatureComingSoon: () -> Unit
) {
    val menuItems = listOf(
        MenuItem(Icons.Outlined.Mail, "Surat", SecondaryOrange, Screen.LetterList.route),
        MenuItem(Icons.AutoMirrored.Outlined.Assignment, "Absen", SecondaryGreen, ""),
        MenuItem(Icons.Outlined.Grade, "Nilai", SecondaryPurple, ""),
        MenuItem(Icons.Filled.CalendarToday, "Jadwal", SecondaryPink, ""),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 8.dp,
                    shape = RoundedCornerShape(20.dp),
                    spotColor = PrimaryBlue.copy(alpha = 0.1f)
                ),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = White)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp, horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    menuItems.take(4).forEach { item ->
                        MenuItemCard(
                            menuItem = item,
                            onClick = {
                                if (item.route.isNotEmpty()) {
                                    onMenuClick(item)
                                } else {
                                    onFeatureComingSoon()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Spacer(modifier = Modifier.weight(0.5f))
                    menuItems.drop(4).forEach { item ->
                        MenuItemCard(
                            menuItem = item,
                            onClick = {
                                if (item.route.isNotEmpty()) {
                                    onMenuClick(item)
                                } else {
                                    onFeatureComingSoon()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.weight(2.5f))
                }
            }
        }
    }
}

@Composable
fun MenuItemCard(
    menuItem: MenuItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    color = menuItem.backgroundColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = menuItem.icon,
                contentDescription = menuItem.title,
                tint = menuItem.backgroundColor,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = menuItem.title,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = NeutralTextPrimary,
            maxLines = 1
        )
    }
}

