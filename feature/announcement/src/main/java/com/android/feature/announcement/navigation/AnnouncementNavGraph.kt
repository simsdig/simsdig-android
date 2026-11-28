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
import com.android.feature.announcement.ui.detail.AnnouncementRef
import com.android.feature.announcement.ui.list.AnnouncementListContent
import com.android.feature.announcement.ui.list.AnnouncementListEffect
import com.android.feature.announcement.ui.list.AnnouncementListViewModel
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

// Takes the OUTER root NavController so taps push the detail route from the tab NavHost.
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

fun NavGraphBuilder.announcementNavGraph(navController: NavController) {
    composable(
        route = AnnouncementRoutes.DETAIL,
        arguments = listOf(navArgument(AnnouncementRoutes.ARG_SLUG) { type = NavType.StringType }),
    ) { backStackEntry ->
        val slug = backStackEntry.arguments?.getString(AnnouncementRoutes.ARG_SLUG).orEmpty()
        AnnouncementDetailScreen(navController = navController, ref = AnnouncementRef.Slug(slug))
    }

    composable(
        route = AnnouncementRoutes.DETAIL_BY_ID,
        arguments = listOf(navArgument(AnnouncementRoutes.ARG_POST_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val postId = backStackEntry.arguments?.getString(AnnouncementRoutes.ARG_POST_ID).orEmpty()
        AnnouncementDetailScreen(navController = navController, ref = AnnouncementRef.Id(postId))
    }
}
