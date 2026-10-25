package com.android.feature.jadwal.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.jadwal.ui.jadwal.JadwalScreen

fun NavGraphBuilder.jadwalNavGraph(navController: NavController) {
    composable(route = JadwalRoutes.JADWAL) {
        JadwalScreen(navController = navController)
    }
}
