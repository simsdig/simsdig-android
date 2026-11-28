package com.android.feature.cbt.navigation

import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder

/**
 * Leaving the runner drops every screen of the sitting. A notification opens the exam detail straight
 * over Beranda with no exam list beneath it, so popping up to the list alone would keep the runner.
 */
internal fun NavOptionsBuilder.popExamSitting(navController: NavController) {
    when {
        navController.hasEntry(CbtRoutes.EXAM_LIST) -> popUpTo(CbtRoutes.EXAM_LIST) { inclusive = false }
        navController.hasEntry(CbtRoutes.EXAM_DETAIL) -> popUpTo(CbtRoutes.EXAM_DETAIL) { inclusive = true }
        else -> popUpTo(CbtRoutes.EXAM_RUNNER) { inclusive = true }
    }
}

private fun NavController.hasEntry(route: String): Boolean = runCatching { getBackStackEntry(route) }.isSuccess
