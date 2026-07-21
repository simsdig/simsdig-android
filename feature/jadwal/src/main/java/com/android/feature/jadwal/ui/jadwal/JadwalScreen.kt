package com.android.feature.jadwal.ui.jadwal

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
fun JadwalScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: JadwalViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is JadwalEffect.ShowToast ->
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    JadwalContent(
        uiState = uiState,
        onDaySelected = viewModel::onDaySelected,
        onClassSelected = viewModel::onClassSelected,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::refresh,
        onBack = { navController.popBackStack() },
        modifier = modifier,
    )
}
