package com.android.feature.extracurricular.ui.list

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.extracurricular.navigation.ExtracurricularRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExtracurricularListScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: ExtracurricularListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ExtracurricularListEffect.NavigateToDetail ->
                    navController.navigate(ExtracurricularRoutes.detail(effect.slug))

                is ExtracurricularListEffect.ShowToast ->
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    ExtracurricularListContent(
        uiState = uiState,
        onQueryChange = viewModel::onQueryChange,
        onRefresh = viewModel::refresh,
        onBack = { navController.popBackStack() },
        onOpenDetail = viewModel::openDetail,
        onRetry = viewModel::refresh,
        modifier = modifier,
    )
}
