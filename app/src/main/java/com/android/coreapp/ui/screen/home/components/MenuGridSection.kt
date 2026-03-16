package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.MenuItemCard
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.MenuItem
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Info
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.Warning
import com.android.domain.repository.SessionRepository
import org.koin.compose.koinInject

@Composable
fun MenuGridSection(
    modifier: Modifier = Modifier,
    onMenuClick: (MenuItem) -> Unit,
    onFeatureComingSoon: () -> Unit,
    sessionRepository: SessionRepository = koinInject()
) {
    val allMenuItems = listOf(
        MenuItem(R.drawable.ic_mail_24, "E-Surat", Warning, Screen.LetterList.route),
        MenuItem(R.drawable.ic_absence, "Presensi", Success, Screen.Attendance.route),
//        MenuItem(R.drawable.ic_task, "Nilai", Info, ""),
//        MenuItem(R.drawable.ic_pending_24, "Jadwal", Error, ""),
//        MenuItem(R.drawable.ic_school_24, "E-Learning", Primary, ""),
//        MenuItem(R.drawable.ic_settings_24, "Lainnya", Warning, ""),
    )

    val userPermissions by sessionRepository.getPermissionsFlow()
        .collectAsState(initial = emptyList())

    val menuItems = remember(userPermissions) {
        allMenuItems.filter { item ->
            val required = item.requiredPermission
            if (required == null) true
            else "manage:all" in userPermissions || required in userPermissions
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Text(
            text = "Layanan Utama",
            fontFamily = CustomFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryLight,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        val chunkedItems = menuItems.chunked(4)
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            chunkedItems.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    rowItems.forEach { item ->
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
                    val remainingSpace = 4 - rowItems.size
                    repeat(remainingSpace) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
