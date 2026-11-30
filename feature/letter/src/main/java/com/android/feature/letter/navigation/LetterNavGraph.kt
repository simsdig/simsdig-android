package com.android.feature.letter.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.letter.ui.create.LetterCreateScreen
import com.android.feature.letter.ui.detail.LetterDetailScreen
import com.android.feature.letter.ui.disposition.close.DispositionCloseScreen
import com.android.feature.letter.ui.disposition.detail.DispositionDetailScreen
import com.android.feature.letter.ui.disposition.dispose.DispositionDisposeScreen
import com.android.feature.letter.ui.disposition.forward.DispositionForwardScreen
import com.android.feature.letter.ui.disposition.inbox.DispositionInboxScreen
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

    composable(route = LetterRoutes.DISPOSITION_INBOX) { entry ->
        DispositionInboxScreen(navController = navController, backStackEntry = entry)
    }

    composable(route = LetterRoutes.DISPOSITION_DETAIL) { entry ->
        DispositionDetailScreen(navController = navController, backStackEntry = entry)
    }

    composable(route = LetterRoutes.OUTGOING_DETAIL) {
        OutgoingLetterDetailScreen(navController = navController)
    }

    composable(route = LetterRoutes.DISPOSITION_DISPOSE) {
        DispositionDisposeScreen(navController = navController)
    }

    composable(route = LetterRoutes.DISPOSITION_FORWARD) {
        DispositionForwardScreen(navController = navController)
    }

    composable(route = LetterRoutes.DISPOSITION_CLOSE) {
        DispositionCloseScreen(navController = navController)
    }
}
