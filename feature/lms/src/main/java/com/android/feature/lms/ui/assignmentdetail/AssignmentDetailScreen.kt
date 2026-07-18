package com.android.feature.lms.ui.assignmentdetail

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.lms.ui.components.SuccessAnimationOverlay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AssignmentDetailScreen(
    navController: NavController,
    assignmentId: String,
    modifier: Modifier = Modifier,
    viewModel: AssignmentDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var celebrating by remember { mutableStateOf(false) }

    LaunchedEffect(assignmentId) {
        viewModel.load(assignmentId)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AssignmentDetailEffect.ShowToast ->
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()

                AssignmentDetailEffect.Celebrate -> celebrating = true

                AssignmentDetailEffect.NavigateBack -> navController.popBackStack()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AssignmentDetailContent(
            uiState = uiState,
            onBack = viewModel::back,
            onRefresh = viewModel::refresh,
            onPickFile = viewModel::pickFile,
            onSubmit = viewModel::submit,
        )
        SuccessAnimationOverlay(
            visible = celebrating,
            onFinished = { celebrating = false },
            message = "Tugas terkirim!",
        )
    }
}
