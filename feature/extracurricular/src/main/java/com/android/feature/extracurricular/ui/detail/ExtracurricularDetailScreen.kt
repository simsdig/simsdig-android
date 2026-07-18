package com.android.feature.extracurricular.ui.detail

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExtracurricularDetailScreen(
    navController: NavController,
    slug: String,
    modifier: Modifier = Modifier,
    viewModel: ExtracurricularDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(slug) {
        viewModel.load(slug)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ExtracurricularDetailEffect.ShowToast ->
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    ExtracurricularDetailContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onApplyClick = viewModel::onApplyClick,
        onConfirmApply = viewModel::confirmApply,
        onDismissConfirm = viewModel::dismissConfirm,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}
