package com.android.feature.announcement.navigation

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.announcement.ui.detail.AnnouncementDetailScreen
import com.android.feature.announcement.ui.list.AnnouncementListContent
import com.android.feature.announcement.ui.list.AnnouncementListEffect
import com.android.feature.announcement.ui.list.AnnouncementListViewModel
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

/**
 * Bottom-tab root for the "Info" tab. Hosted by :app inside the nested tab NavHost and handed the
 * OUTER rootNavController so taps push the full-screen detail route registered by
 * [announcementNavGraph].
 */
@Composable
fun AnnouncementListTabRoute(
    navController: NavController,
    modifier: Modifier = Modifier,
) {
    val viewModel: AnnouncementListViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AnnouncementListEffect.NavigateToDetail ->
                    navController.navigate(AnnouncementRoutes.detail(effect.slug))

                is AnnouncementListEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    AnnouncementListContent(
        uiState = uiState,
        onRefresh = viewModel::refresh,
        onLoadMore = viewModel::loadMore,
        onSelect = viewModel::selectAnnouncement,
        onSearchChange = viewModel::updateSearchQuery,
        modifier = modifier,
    )
}

/**
 * Registers the announcement full-screen destination on :app's OUTER NavHost: the detail view.
 */
fun NavGraphBuilder.announcementNavGraph(navController: NavController) {
    composable(
        route = AnnouncementRoutes.DETAIL,
        arguments = listOf(navArgument(AnnouncementRoutes.ARG_SLUG) { type = NavType.StringType }),
    ) { backStackEntry ->
        val slug = backStackEntry.arguments?.getString(AnnouncementRoutes.ARG_SLUG).orEmpty()
        AnnouncementDetailScreen(navController = navController, slug = slug)
    }
}
