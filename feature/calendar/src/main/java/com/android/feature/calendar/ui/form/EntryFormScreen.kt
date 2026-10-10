package com.android.feature.calendar.ui.form

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.feature.calendar.navigation.CalendarRoutes
import com.android.feature.calendar.ui.calendar.CalendarMessage
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun EntryFormScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: EntryFormViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val resources = LocalResources.current

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is EntryFormEffect.Saved -> {
                    // The last date goes first: the calendar acts on the first date's arrival.
                    navController.previousBackStackEntry?.savedStateHandle?.run {
                        set(CalendarRoutes.SAVED_END_DATE_KEY, effect.endDate.toString())
                        set(CalendarRoutes.SAVED_DATE_KEY, effect.startDate.toString())
                    }
                    navController.popBackStack()
                }
                EntryFormEffect.Close -> navController.popBackStack()
                is EntryFormEffect.ShowMessage -> ToastManager.showToast(
                    when (val message = effect.message) {
                        is CalendarMessage.Text -> message.text
                        is CalendarMessage.Resource -> resources.getString(message.id)
                    },
                )
            }
        }
    }

    // A save in flight, or one already done and closing, keeps the form: leaving would drop its
    // answer, or pop twice. The close button waits the same way.
    BackHandler(enabled = uiState.isSaving) {}

    EntryFormContent(
        uiState = uiState,
        onClose = { if (!uiState.isSaving) navController.popBackStack() },
        onSave = viewModel::save,
        onKindChange = viewModel::setKind,
        onTitleChange = viewModel::setTitle,
        onStartDateChange = viewModel::setStartDate,
        onEndDateChange = viewModel::setEndDate,
        onAllGroupsChange = viewModel::setAllGroups,
        onGroupChange = viewModel::setGroup,
        onRetryLoad = viewModel::retryLoad,
        onRetryGroups = viewModel::retryGroups,
        onConfirmSave = viewModel::confirmSave,
        onCancelConfirmation = viewModel::cancelConfirmation,
        modifier = modifier,
    )
}
