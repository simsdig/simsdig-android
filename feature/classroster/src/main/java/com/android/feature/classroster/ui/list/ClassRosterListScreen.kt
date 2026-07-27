package com.android.feature.classroster.ui.list

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.classroster.navigation.ClassRosterRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ClassRosterListScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: ClassRosterListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ClassRosterListEffect.NavigateToDetail ->
                    navController.navigate(ClassRosterRoutes.detail(effect.classId))

                is ClassRosterListEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    ClassRosterListContent(
        uiState = uiState,
        onQueryChange = viewModel::onQueryChange,
        onAcademicYearChange = viewModel::onAcademicYearChange,
        onClassClick = viewModel::openClass,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onBack = { navController.popBackStack() },
        modifier = modifier,
    )
}
