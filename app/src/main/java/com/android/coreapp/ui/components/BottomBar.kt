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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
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
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.common.access.Ability
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import org.koin.compose.koinInject

/** Diameter of the raised centre scan button. */
private val ScanButtonSize = 64.dp

@Composable
fun BottomBar(
    modifier: Modifier = Modifier,
    navController: NavController,
    onScanClick: () -> Unit,
    sessionRepository: SessionRepository = koinInject()
) {

    val allNavigationItems = listOf(
        NavigationItem("Beranda", R.drawable.ic_home_24, Screen.Home, selectedIcon = R.drawable.ic_home_fill),
        NavigationItem("Kelas", R.drawable.ic_chalkboard_teacher_24, Screen.Kelas, selectedIcon = R.drawable.ic_chalkboard_teacher_fill_24),
        NavigationItem("Info", R.drawable.ic_megaphone_regular, Screen.AnnouncementList, selectedIcon = R.drawable.ic_megaphone_fill),
        NavigationItem("Profil", R.drawable.ic_person_24, Screen.Profile, selectedIcon = R.drawable.ic_person_fill)
    )

    val userPermissions by sessionRepository.getPermissionsFlow()
        .collectAsState(initial = emptyList())

    val ability by sessionRepository.getAbilityFlow()
        .collectAsState(initial = Ability.EMPTY)

    val navigationItems = remember(userPermissions, ability) {
        allNavigationItems.filter { item ->
            // LMS "Kelas" tab: visible to whoever holds access:course (students/teachers via
            // own:course/submit:coursework, admins via manage:course) — see AND-56.
            if (item.screen == Screen.Kelas && !ability.can(AccessCatalog.accessCourse)) return@filter false
            val required = item.requiredPermissions
            if (required == null) true
            else "manage:all" in userPermissions || required.any { it in userPermissions }
        }
    }

    // Scan button gate. `submit:coursework` is the ability the server checks for the only QR type
    // that exists today (`ca`, course attendance), and it is matched literally: an admin holding
    // `manage:all` clears the server's CASL check but is then refused by the roster check, so the
    // wildcard must not surface the button for them — same reasoning as the Ujian tile.
    //
    // Note the trade-off this accepts: when Core ships a QR type aimed at someone who does not hold
    // `submit:coursework`, they will not see the button until this line is widened and the app is
    // released. The scanner itself stays type-agnostic; only its door is narrowed.
    val showScanButton = ability.canExactly(AccessCatalog.submitCoursework)

    // Tabs split around the raised scan button in the middle. The split is by position, not by
    // count, so a user without the "Kelas" tab still gets a sensible bar.
    val leftItems = if (showScanButton) navigationItems.take((navigationItems.size + 1) / 2) else navigationItems
    val rightItems = navigationItems.drop(leftItems.size)

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = BackgroundPaperLight,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            shadowElevation = 12.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 4.dp)
                    .padding(top = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val openTab: (NavigationItem) -> Unit = { item ->
                    if (currentRoute != item.screen.route) {
                        navController.navigate(item.screen.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }

                leftItems.forEach { item ->
                    BottomBarTabItem(
                        item = item,
                        isSelected = currentRoute == item.screen.route,
                        modifier = Modifier.weight(1f),
                        onClick = { openTab(item) }
                    )
                }

                // Centre scan button — the entry to the Core QR scanner (AND-93), shown only to
                // holders of `submit:coursework` (see showScanButton).
                if (showScanButton) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(y = (-10).dp)
                                .size(ScanButtonSize)
                                .shadow(elevation = 8.dp, shape = CircleShape)
                                .clip(CircleShape)
                                .background(Primary)
                                .clickable(onClick = onScanClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_scan_fill_24),
                                contentDescription = "Pindai kode QR",
                                modifier = Modifier.size(30.dp),
                                tint = Color.White
                            )
                        }
                    }
                }

                rightItems.forEach { item ->
                    BottomBarTabItem(
                        item = item,
                        isSelected = currentRoute == item.screen.route,
                        modifier = Modifier.weight(1f),
                        onClick = { openTab(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomBarTabItem(
    item: NavigationItem,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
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

    val iconRes = if (isSelected && item.selectedIcon != null) item.selectedIcon else item.icon

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .scale(scale)
                .clip(RoundedCornerShape(16.dp))
                .clickable(
                    onClick = onClick,
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = item.title,
                    modifier = Modifier.size(iconSize),
                    tint = iconColor
                )

//                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = item.title,
                    color = textColor,
                    fontSize = if (isSelected) 12.sp else 11.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )

//                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun BottomBarPreview(modifier: Modifier = Modifier) {
    BottomBar(
        modifier = modifier,
        navController = NavController(LocalContext.current),
        onScanClick = {}
    )
}
