package com.android.feature.studentcard.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.studentcard.ui.card.StudentCardScreen

fun NavGraphBuilder.studentCardNavGraph(navController: NavController) {
    composable(route = StudentCardRoutes.CARD) {
        StudentCardScreen(navController = navController)
    }
}
