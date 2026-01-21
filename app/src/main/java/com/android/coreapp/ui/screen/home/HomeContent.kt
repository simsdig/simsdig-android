package com.android.coreapp.ui.screen.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.coreapp.ui.screen.home.components.MenuGridSection
import com.android.coreapp.ui.screen.home.components.TopBarHome
import com.android.coreapp.ui.theme.BackgroundDefaultLight

@Composable
fun HomeContent(
    uiState: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopBarHome(
                userName = uiState.userName,
                userProfile = uiState.userProfile,
                onLogoutClick = { onEvent(HomeEvent.OnLogoutClick) },
                onSettingsClick = { onEvent(HomeEvent.OnSettingsClick) },
                onNotificationClick = { onEvent(HomeEvent.OnNotificationClick) }
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            MenuGridSection(
                modifier = Modifier,
                onMenuClick = { menuItem ->
                    onEvent(HomeEvent.OnMenuClick(menuItem.route))
                },
                onFeatureComingSoon = {
                    onEvent(HomeEvent.OnFeatureComingSoon)
                }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
