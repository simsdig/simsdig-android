package com.android.feature.studentcard.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.studentcard.ui.card.StudentCardScreen

/**
 * One destination: the Kartu Pelajar screen.
 *
 * Registering it on the graph rather than as a composable of the caller's own is what lets the
 * Beranda grid open it by route string alone, with nothing outside this module knowing how the card
 * is put together. Transitions are inherited from the outer NavHost (see :app NavigationGraph).
 */
fun NavGraphBuilder.studentCardNavGraph(navController: NavController) {
    composable(route = StudentCardRoutes.CARD) {
        StudentCardScreen(navController = navController)
    }
}
