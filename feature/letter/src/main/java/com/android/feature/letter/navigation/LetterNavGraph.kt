package com.android.feature.letter.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.letter.ui.create.LetterCreateScreen
import com.android.feature.letter.ui.detail.LetterDetailScreen
import com.android.feature.letter.ui.list.LetterListScreen
import com.android.feature.letter.ui.outgoing.detail.OutgoingLetterDetailScreen
import com.android.feature.letter.ui.revise.LetterReviseScreen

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

    composable(route = LetterRoutes.OUTGOING_DETAIL) {
        OutgoingLetterDetailScreen(navController = navController)
    }
}
