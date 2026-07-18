package com.android.feature.letter.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.letter.ui.create.LetterCreateScreen
import com.android.feature.letter.ui.detail.LetterDetailScreen
import com.android.feature.letter.ui.list.LetterListScreen
import com.android.feature.letter.ui.revise.LetterReviseScreen

/**
 * Registers the letter full-screen destinations on :app's OUTER NavHost: the list, create, detail
 * and revise screens. Letter is NOT a bottom tab — all four live on the outer graph. The list's FAB
 * pushes [LetterRoutes.CREATE]; list rows open [LetterRoutes.detail]; the detail's "Perbaiki Surat"
 * button opens [LetterRoutes.revise]; create/revise pop back on success.
 *
 * Transitions are inherited from the outer NavHost (see :app NavigationGraph).
 */
fun NavGraphBuilder.letterNavGraph(navController: NavController) {
    composable(route = LetterRoutes.LIST) {
        LetterListScreen(navController = navController)
    }

    composable(route = LetterRoutes.CREATE) {
        LetterCreateScreen(navController = navController)
    }

    composable(route = LetterRoutes.DETAIL) {
        LetterDetailScreen(navController = navController)
    }

    composable(route = LetterRoutes.REVISE) {
        LetterReviseScreen(navController = navController)
    }
}
