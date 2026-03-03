package com.android.coreapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.android.coreapp.R
import com.android.coreapp.ui.navigation.NavigationItem
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Secondary
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.WhiteNeutral
import com.android.domain.repository.SessionRepository
import org.koin.compose.koinInject

@Composable
fun BottomBar(
    modifier: Modifier = Modifier,
    navController: NavController,
    sessionRepository: SessionRepository = koinInject()
) {

    val allNavigationItems = listOf(
        NavigationItem("Beranda", R.drawable.ic_home_24, Screen.Home),
        NavigationItem("Pengumuman", R.drawable.ic_announcement_modern, Screen.AnnouncementList),
        NavigationItem("Profil", R.drawable.ic_person_24, Screen.Profile)
    )

    val userPermissions by sessionRepository.getPermissionsFlow()
        .collectAsState(initial = emptyList())

    val navigationItems = remember(userPermissions) {
        allNavigationItems.filter { item ->
            val required = item.requiredPermissions
            if (required == null) true
            else "manage:all" in userPermissions || required.any { it in userPermissions }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Box(
        modifier = modifier
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(),
            color = WhiteNeutral,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                navigationItems.forEach { item ->
                    val isSelected = currentRoute == item.screen.route

                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.05f else 1f,
                        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                        label = "scale"
                    )

                    val iconSize by animateDpAsState(
                        targetValue = if (isSelected) 26.dp else 24.dp,
                        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                        label = "iconSize"
                    )

                    val iconColor by animateColorAsState(
                        targetValue = if (isSelected) Primary else Secondary,
                        animationSpec = tween(durationMillis = 300),
                        label = "iconColor"
                    )

                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) Primary else TextSecondaryLight,
                        animationSpec = tween(durationMillis = 300),
                        label = "textColor"
                    )

                    val indicatorWidth by animateDpAsState(
                        targetValue = if (isSelected) 40.dp else 0.dp,
                        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                        label = "indicatorWidth"
                    )

                    Box(
                        modifier = Modifier
                            .scale(scale)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                onClick = {
                                    if (!isSelected) {
                                        navController.navigate(item.screen.route) {
                                            popUpTo(navController.graph.startDestinationId) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(id = item.icon),
                                contentDescription = item.title,
                                modifier = Modifier.size(iconSize),
                                tint = iconColor
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = item.title,
                                color = textColor,
                                fontSize = if (isSelected) 12.sp else 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Box(
                                modifier = Modifier
                                    .width(indicatorWidth)
                                    .height(3.dp)
                                    .background(
                                        color = Primary,
                                        shape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun BottomBarPreview(modifier: Modifier = Modifier) {
    BottomBar(
        modifier = modifier,
        navController = NavController(LocalContext.current)
    )
}