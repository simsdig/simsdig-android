package com.android.feature.calendar.ui.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.feature.calendar.navigation.CalendarRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun CalendarScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val resources = LocalResources.current

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is CalendarEffect.ShowMessage -> ToastManager.showToast(
                    when (val message = effect.message) {
                        is CalendarMessage.Text -> message.text
                        is CalendarMessage.Resource -> resources.getString(message.id)
                    },
                )
                is CalendarEffect.OpenForm -> navController.navigate(CalendarRoutes.entryForm(effect.entryId, effect.date)) {
                    launchSingleTop = true
                }
            }
        }
    }

    CalendarContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onSelectDate = viewModel::selectDate,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onToday = viewModel::goToToday,
        onRefresh = viewModel::refresh,
        onCloseDialog = viewModel::closeDialog,
        onAddEntry = viewModel::addEntry,
        onEditEntry = viewModel::editEntry,
        onDeleteEntry = viewModel::requestDelete,
        onCancelDelete = viewModel::cancelDelete,
        onConfirmDelete = viewModel::confirmDelete,
        modifier = modifier,
    )
}
