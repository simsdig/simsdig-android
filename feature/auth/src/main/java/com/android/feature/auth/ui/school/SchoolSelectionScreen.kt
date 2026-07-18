package com.android.feature.auth.ui.school

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.android.feature.auth.navigation.AuthRoutes
import com.android.feature.auth.ui.components.CustomToast
import com.android.feature.auth.ui.components.ToastType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun SchoolSelectionScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: SchoolSelectionViewModel = koinViewModel(),
    message: String? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var toastMessage by remember { mutableStateOf(message) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is SchoolSelectionEffect.NavigateToHome -> {
                    navController.navigate(AuthRoutes.HOME) {
                        popUpTo(AuthRoutes.SCHOOL_SELECTION) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                is SchoolSelectionEffect.ShowError -> {
                    toastMessage = effect.message
                }
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3000)
            toastMessage = null
        }
    }

    LaunchedEffect(uiState.isLoggedIn) {
        if (uiState.isLoggedIn) {
            navController.navigate(AuthRoutes.HOME) {
                popUpTo(AuthRoutes.SCHOOL_SELECTION) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        SchoolSelectionContent(
            uiState = uiState,
            onOpenSchoolList = viewModel::openSchoolList,
            onCloseSchoolList = viewModel::closeSchoolList,
            onSchoolSelected = viewModel::selectSchool,
            onSearchQueryChanged = viewModel::updateSearchQuery,
            onContinueClicked = viewModel::onContinueClicked,
            onLoginDismissed = viewModel::dismissLogin,
            onTokenReceived = viewModel::onTokenReceived,
            modifier = Modifier.fillMaxSize()
        )

        CustomToast(
            visible = toastMessage != null,
            message = toastMessage ?: "",
            type = ToastType.WARNING,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}
